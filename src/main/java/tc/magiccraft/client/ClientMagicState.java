package tc.magiccraft.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.item.WandAffix;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.network.OreSensePayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.AttributeFactors;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellConfig;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.StatModifier;

/**
 * Client-side view of the local player's synced magic data, plus pure formatting helpers shared
 * across the HUD, spell wheel and spell book.
 */
public final class ClientMagicState {
    public record OreSenseState(
            long expiresAtMillis,
            List<OreSensePayload.BlockHighlight> blocks,
            List<Integer> entityIds) {
    }

    private static Set<Identifier> activeSpells = Set.of();
    private static Map<Identifier, SpellTalents> spellTalents = Map.of();
    private static int maxBonusTalentPoints = SpellConfig.DEFAULT_MAX_BONUS_TALENT_POINTS;
    @Nullable
    private static OreSenseState oreSense;

    private ClientMagicState() {
    }

    public static MagicData data() {
        Player player = Minecraft.getInstance().player;
        return player != null ? MagicData.of(player) : MagicData.EMPTY;
    }

    public static long gameTime() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null ? mc.level.getGameTime() : 0L;
    }

    public static Set<Identifier> activeSpells() {
        return activeSpells;
    }

    public static void setActiveSpells(List<Identifier> spells) {
        activeSpells = Set.copyOf(new HashSet<>(spells));
    }

    public static boolean isSpellActive(Identifier spell) {
        return activeSpells.contains(spell);
    }

    public static void reset() {
        activeSpells = Set.of();
        spellTalents = Map.of();
        maxBonusTalentPoints = SpellConfig.DEFAULT_MAX_BONUS_TALENT_POINTS;
        oreSense = null;
        SpellTalentsManager.setClientAll(Map.of());
    }

    public static int maxBonusTalentPoints() {
        return maxBonusTalentPoints;
    }

    public static void setMaxBonusTalentPoints(int max) {
        maxBonusTalentPoints = Math.max(0, max);
    }

    public static void setOreSense(OreSensePayload payload) {
        long durationMs = Math.max(1L, payload.durationTicks()) * 50L;
        oreSense = new OreSenseState(Util.getMillis() + durationMs, payload.blocks(), payload.entityIds());
    }

    public static Optional<OreSenseState> activeOreSense(long nowMillis) {
        OreSenseState current = oreSense;
        if (current == null || nowMillis >= current.expiresAtMillis()) {
            oreSense = null;
            return Optional.empty();
        }
        return Optional.of(current);
    }

    public static Map<Identifier, SpellTalents> spellTalents() {
        return spellTalents;
    }

    public static Optional<SpellTalents> spellTalents(Identifier spellId) {
        return Optional.ofNullable(spellTalents.get(spellId));
    }

    public static void setSpellTalents(Map<Identifier, SpellTalents> definitions) {
        spellTalents = definitions != null ? Map.copyOf(new LinkedHashMap<>(definitions)) : Map.of();
        SpellTalentsManager.setClientAll(spellTalents);
    }

    public static Identifier spellIcon(Identifier spellId) {
        return Identifier.fromNamespaceAndPath(spellId.getNamespace(), "textures/gui/spell/" + spellId.getPath() + ".png");
    }

    public static Identifier attributeIcon(Identifier attributeId) {
        return Identifier.fromNamespaceAndPath(attributeId.getNamespace(), "textures/gui/attribute/" + attributeId.getPath() + ".png");
    }

    public static List<Identifier> allSpells() {
        return MagicRegistries.SPELLS.keySet().stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .toList();
    }

    public static SpellBookEntry spellEntry(Identifier spellId, MagicData data) {
        return spellEntry(spellId, data, null);
    }

    public static SpellBookEntry spellEntry(Identifier spellId, MagicData data, @Nullable LivingEntity caster) {
        Spell spell = MagicRegistries.SPELLS.get(spellId).map(holder -> holder.value()).orElse(null);
        if (spell == null) {
            return new SpellBookEntry(spellId, false, Optional.empty(), Optional.empty(), List.of());
        }
        AttributeFactors factors = caster != null ? MagicAttributes.factorsOf(caster) : AttributeFactors.NEUTRAL;
        Optional<WandAffix> affix = caster != null ? WandItem.affix(caster.getMainHandItem()) : Optional.empty();
        return spellEntry(spellId, spell, data, factors, spellTalents, affix);
    }

    /** Pure calculation entry point shared by the UI and unit tests. */
    public static SpellBookEntry spellEntry(
            Identifier spellId,
            Spell spell,
            MagicData data,
            AttributeFactors factors,
            Map<Identifier, SpellTalents> definitions) {
        return spellEntry(spellId, spell, data, factors, definitions, Optional.empty());
    }

    /** Pure calculation entry point including an optional main-hand wand affix. */
    public static SpellBookEntry spellEntry(
            Identifier spellId,
            Spell spell,
            MagicData data,
            AttributeFactors factors,
            Map<Identifier, SpellTalents> definitions,
            Optional<WandAffix> affix) {
        if (!data.hasLearned(spellId)) {
            return new SpellBookEntry(spellId, false, Optional.empty(), Optional.empty(), List.of());
        }
        SpellValues base = MagicCore.SPELL_CONFIG.values(spellId, spell);
        List<StatModifier> modifiers = TalentProgress.statModifiers(data, spellId, spell, definitions, affix);
        SpellValues values = base.resolve(modifiers, factors);
        List<Identifier> tags = SpellTags.ordered(TalentProgress.effectiveTags(data, spellId, spell, definitions));
        return new SpellBookEntry(spellId, true, Optional.of(spell.form()), Optional.of(values), tags);
    }

    /** Returns only the stats declared by {@code values}, formatted for display. */
    public static List<StatDisplay> displayedStats(SpellValues values) {
        List<StatDisplay> result = new ArrayList<>(values.stats().size());
        for (Map.Entry<SpellStat, Double> entry : values.stats().entrySet()) {
            result.add(new StatDisplay(entry.getKey(), entry.getValue()));
        }
        return List.copyOf(result);
    }

    public static String formatStatValue(SpellStat stat, double rawValue) {
        return switch (stat.format()) {
            case COUNT -> String.valueOf((int) Math.round(rawValue));
            case PERCENT -> {
                double pct = stat.id().equals(SpellStat.POWER.id()) ? rawValue : rawValue * 100.0;
                yield formatNumber(pct);
            }
            case SECONDS, BLOCKS, NUMBER -> formatNumber(rawValue);
        };
    }

    public static String formatNumber(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        if (Math.abs(rounded - Math.rint(rounded)) < 1e-6) {
            return String.valueOf((long) Math.rint(rounded));
        }
        String text = String.format(Locale.ROOT, "%.2f", rounded);
        return text.endsWith("0") ? text.substring(0, text.length() - 1) : text;
    }

    /** Formats remaining cooldown ticks into a compact label for skill slots. */
    public static String formatCooldown(long remainingTicks) {
        if (remainingTicks <= 0) {
            return "";
        }
        double seconds = remainingTicks / (double) SpellValues.TICKS_PER_SECOND;
        if (seconds < 9.95) {
            return String.format(Locale.ROOT, "%.1f", seconds);
        }
        return String.valueOf((int) Math.ceil(seconds));
    }

    /** Compresses long key names like "Left Shift" or "Button 4" so they fit cleanly in a 20px slot. */
    public static String compactKeyLabel(String label) {
        if (label == null || label.isBlank()) {
            return "";
        }
        String trimmed = label.trim();
        if (trimmed.length() <= 3) {
            return trimmed.toUpperCase(Locale.ROOT);
        }
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (upper.startsWith("MOUSE ") || upper.startsWith("BUTTON ")) {
            return "M" + upper.replaceAll("[^0-9]", "");
        }
        return upper.substring(0, 3);
    }

    public record SpellBookEntry(
            Identifier spellId,
            boolean learned,
            Optional<CastForm> form,
            Optional<SpellValues> values,
            List<Identifier> tags) {
        public List<StatDisplay> displayedStats() {
            return values.map(ClientMagicState::displayedStats).orElse(List.of());
        }
    }

    public record StatDisplay(SpellStat stat, double value) {
    }
}
