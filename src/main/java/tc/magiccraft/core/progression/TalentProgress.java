package tc.magiccraft.core.progression;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.item.WandAffix;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.network.SyncConfigPayload;
import tc.magiccraft.core.network.SyncSpellTalentsPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.StatModifier;

/**
 * Server-authoritative per-spell talent unlocking, reset, datapack reconciliation, and cast-time
 * resolution of modifiers, perks, and tags.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class TalentProgress {
    public enum OptionState {
        SELECTED,
        AVAILABLE,
        UNAVAILABLE,
        EXCLUDED
    }

    public enum ResetResult {
        SUCCESS,
        NOTHING_TO_RESET,
        NOT_ENOUGH_XP
    }

    private TalentProgress() {
    }

    public static int spentPoints(MagicData data) {
        int spent = 0;
        for (List<String> selections : data.spellTalents().values()) {
            spent += selections.size();
        }
        return spent;
    }

    public static int totalPoints(MagicData data) {
        return MagicProgress.totalTalentPoints(data);
    }

    public static int remainingPoints(MagicData data) {
        return Math.max(0, totalPoints(data) - spentPoints(data));
    }

    public static OptionState stateOf(
            Identifier spellId,
            int oneBasedLevel,
            String optionId,
            MagicData data,
            Map<Identifier, SpellTalents> definitions) {
        SpellTalents definition = definitions.get(spellId);
        if (definition == null || oneBasedLevel < 1 || oneBasedLevel > definition.levels().size()
                || definition.option(oneBasedLevel, optionId).isEmpty()) {
            return OptionState.UNAVAILABLE;
        }
        List<String> chosen = data.talentsFor(spellId);
        if (oneBasedLevel <= chosen.size()) {
            return chosen.get(oneBasedLevel - 1).equals(optionId) ? OptionState.SELECTED : OptionState.EXCLUDED;
        }
        if (!data.hasLearned(spellId) || oneBasedLevel != chosen.size() + 1 || remainingPoints(data) < 1) {
            return OptionState.UNAVAILABLE;
        }
        return OptionState.AVAILABLE;
    }

    public static boolean unlock(ServerPlayer player, Identifier spellId, int oneBasedLevel, String optionId) {
        return unlock(player, spellId, oneBasedLevel, optionId, SpellTalentsManager.all());
    }

    public static boolean unlock(
            ServerPlayer player,
            Identifier spellId,
            int oneBasedLevel,
            String optionId,
            Map<Identifier, SpellTalents> definitions) {
        MagicData data = MagicData.of(player);
        if (stateOf(spellId, oneBasedLevel, optionId, data, definitions) != OptionState.AVAILABLE) {
            return false;
        }
        List<String> updatedSelections = new ArrayList<>(data.talentsFor(spellId));
        updatedSelections.add(optionId);
        MagicData.update(player, current -> current.withSpellTalents(spellId, updatedSelections));
        return true;
    }

    public static ResetResult resetSpell(ServerPlayer player, Identifier spellId) {
        MagicData data = MagicData.of(player);
        if (data.talentsFor(spellId).isEmpty()) {
            return ResetResult.NOTHING_TO_RESET;
        }
        int xpCost = Math.max(0, MagicCore.SPELL_CONFIG.resetXpLevels());
        if (!player.isCreative() && xpCost > 0) {
            if (player.experienceLevel < xpCost) {
                player.sendOverlayMessage(Component.translatable("message.tcmagic.talent.reset_need_xp", xpCost));
                return ResetResult.NOT_ENOUGH_XP;
            }
            player.giveExperienceLevels(-xpCost);
        }
        MagicData.update(player, current -> current.withSpellTalents(spellId, List.of()));
        return ResetResult.SUCCESS;
    }

    public static int resetAll(ServerPlayer player) {
        MagicData current = MagicData.of(player);
        int spent = spentPoints(current);
        if (spent > 0) {
            MagicData.update(player, data -> data.withSpellTalents(Map.of()));
        }
        return spent;
    }

    /**
     * Truncates each spell's talent selections starting at the first invalid level (or removes the
     * spell entirely when unlearned or without a definition), and clears all selections if total
     * spent points exceed the player's level budget.
     */
    public static MagicData reconcileData(MagicData data, Map<Identifier, SpellTalents> definitions) {
        Map<Identifier, List<String>> reconciled = new LinkedHashMap<>();
        int totalSpent = 0;
        for (Map.Entry<Identifier, List<String>> entry : data.spellTalents().entrySet()) {
            Identifier spellId = entry.getKey();
            if (!data.hasLearned(spellId)) {
                continue;
            }
            SpellTalents definition = definitions.get(spellId);
            if (definition == null) {
                continue;
            }
            List<String> validPrefix = new ArrayList<>();
            List<String> chosen = entry.getValue();
            int limit = Math.min(chosen.size(), definition.levels().size());
            for (int index = 0; index < limit; index++) {
                String optionId = chosen.get(index);
                if (definition.option(index + 1, optionId).isEmpty()) {
                    break;
                }
                validPrefix.add(optionId);
            }
            if (!validPrefix.isEmpty()) {
                reconciled.put(spellId, List.copyOf(validPrefix));
                totalSpent += validPrefix.size();
            }
        }
        if (totalSpent > totalPoints(data)) {
            reconciled = Map.of();
        }
        return reconciled.equals(data.spellTalents()) ? data : data.withSpellTalents(reconciled);
    }

    public static MagicData reconcile(ServerPlayer player, Map<Identifier, SpellTalents> definitions) {
        MagicData data = MagicData.of(player);
        MagicData updated = reconcileData(data, definitions);
        if (!updated.equals(data)) {
            MagicData.update(player, ignored -> updated);
        }
        return updated;
    }

    public static MagicData setLevel(ServerPlayer player, int newLevel) {
        return setLevel(player, newLevel, SpellTalentsManager.all());
    }

    public static MagicData setLevel(ServerPlayer player, int newLevel, Map<Identifier, SpellTalents> definitions) {
        int clamped = Math.clamp(newLevel, MagicProgress.MIN_LEVEL, MagicProgress.MAX_LEVEL);
        MagicData.update(player, data -> data.withProgress(clamped, 0));
        return reconcile(player, definitions);
    }

    public static MagicData setBonusPoints(ServerPlayer player, int requestedBonusPoints) {
        return setBonusPoints(player, requestedBonusPoints, SpellTalentsManager.all());
    }

    public static MagicData setBonusPoints(
            ServerPlayer player,
            int requestedBonusPoints,
            Map<Identifier, SpellTalents> definitions) {
        int max = Math.max(0, MagicCore.SPELL_CONFIG.maxBonusTalentPoints());
        int clamped = Math.clamp(requestedBonusPoints, 0, max);
        MagicData.update(player, data -> data.withBonusTalentPoints(clamped));
        return reconcile(player, definitions);
    }

    public static boolean grantBonusPoint(ServerPlayer player) {
        int max = Math.max(0, MagicCore.SPELL_CONFIG.maxBonusTalentPoints());
        int current = MagicData.of(player).bonusTalentPoints();
        if (current >= max) {
            return false;
        }
        MagicData.update(player, data -> data.withBonusTalentPoints(current + 1));
        return true;
    }

    public static List<SpellTalents.Option> selectedOptions(
            MagicData data,
            Identifier spellId,
            Map<Identifier, SpellTalents> definitions) {
        SpellTalents definition = definitions.get(spellId);
        if (definition == null) {
            return List.of();
        }
        List<String> chosen = data.talentsFor(spellId);
        List<SpellTalents.Option> selected = new ArrayList<>();
        int limit = Math.min(chosen.size(), definition.levels().size());
        for (int index = 0; index < limit; index++) {
            Optional<SpellTalents.Option> option = definition.option(index + 1, chosen.get(index));
            if (option.isEmpty()) {
                break;
            }
            selected.add(option.get());
        }
        return List.copyOf(selected);
    }

    public static List<StatModifier> statModifiers(
            MagicData data,
            Identifier spellId,
            Map<Identifier, SpellTalents> definitions) {
        List<StatModifier> modifiers = new ArrayList<>();
        for (SpellTalents.Option option : selectedOptions(data, spellId, definitions)) {
            modifiers.addAll(option.stats());
        }
        return List.copyOf(modifiers);
    }

    public static List<StatModifier> statModifiers(
            MagicData data,
            Identifier spellId,
            Spell spell,
            Map<Identifier, SpellTalents> definitions,
            Optional<WandAffix> affix) {
        List<StatModifier> baseModifiers = statModifiers(data, spellId, definitions);
        if (affix.isEmpty()) {
            return baseModifiers;
        }
        Set<Identifier> tags = effectiveTags(data, spellId, spell, definitions);
        if (!affix.get().appliesTo(tags)) {
            return baseModifiers;
        }
        List<StatModifier> combined = new ArrayList<>(baseModifiers.size() + affix.get().modifiers().size());
        combined.addAll(baseModifiers);
        combined.addAll(affix.get().modifiers());
        return List.copyOf(combined);
    }

    public static Set<Identifier> activePerks(
            MagicData data,
            Identifier spellId,
            Map<Identifier, SpellTalents> definitions) {
        Set<Identifier> perks = new LinkedHashSet<>();
        for (SpellTalents.Option option : selectedOptions(data, spellId, definitions)) {
            option.perk().ifPresent(perks::add);
        }
        return Set.copyOf(perks);
    }

    public static boolean hasPerk(Player player, Identifier spellId, Identifier perkId) {
        MagicData data = MagicData.of(player);
        if (!data.hasLearned(spellId)) {
            return false;
        }
        return activePerks(data, spellId, SpellTalentsManager.forLevel(player.level())).contains(perkId);
    }

    public static Set<Identifier> effectiveTags(
            MagicData data,
            Identifier spellId,
            Spell spell,
            Map<Identifier, SpellTalents> definitions) {
        Set<Identifier> tags = new LinkedHashSet<>(spell.tags());
        for (SpellTalents.Option option : selectedOptions(data, spellId, definitions)) {
            tags.addAll(option.tags());
        }
        return Set.copyOf(tags);
    }

    /** Effective classification tags currently active for one player on one spell. */
    public static Set<Identifier> effectiveTags(Player player, Identifier spellId) {
        Holder<Spell> holder = MagicRegistries.SPELLS.get(spellId).orElse(null);
        if (holder == null) {
            return Set.of();
        }
        return effectiveTags(MagicData.of(player), spellId, holder.value(), SpellTalentsManager.forLevel(player.level()));
    }

    public static SpellValues resolveValues(Player player, Identifier spellId, Spell spell) {
        return resolveValues(player, spellId, spell, SpellTalentsManager.forLevel(player.level()));
    }

    public static SpellValues resolveValues(
            Player player,
            Identifier spellId,
            Spell spell,
            Map<Identifier, SpellTalents> definitions) {
        SpellValues base = MagicCore.SPELL_CONFIG.values(spellId, spell);
        List<StatModifier> modifiers = statModifiers(
                MagicData.of(player), spellId, spell, definitions, WandItem.affix(player.getMainHandItem()));
        return base.resolve(modifiers, MagicAttributes.factorsOf(player));
    }

    public static void syncDefinitions(ServerPlayer player, Map<Identifier, SpellTalents> definitions) {
        if (player.connection != null && player.connection.isAcceptingMessages()
                && player.connection.hasChannel(SyncSpellTalentsPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new SyncSpellTalentsPayload(definitions));
        }
        syncConfig(player);
    }

    public static void syncConfig(ServerPlayer player) {
        if (player.connection != null && player.connection.isAcceptingMessages()
                && player.connection.hasChannel(SyncConfigPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new SyncConfigPayload(MagicCore.SPELL_CONFIG.maxBonusTalentPoints()));
        }
    }

    @SubscribeEvent
    static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Map<Identifier, SpellTalents> definitions = SpellTalentsManager.all();
            reconcile(player, definitions);
            syncDefinitions(player, definitions);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reconcile(player, SpellTalentsManager.all());
        }
    }

    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reconcile(player, SpellTalentsManager.all());
        }
    }

    @SubscribeEvent
    static void onDatapackSync(OnDatapackSyncEvent event) {
        Map<Identifier, SpellTalents> definitions = SpellTalentsManager.all();
        event.getRelevantPlayers().forEach(player -> {
            reconcile(player, definitions);
            syncDefinitions(player, definitions);
        });
    }
}
