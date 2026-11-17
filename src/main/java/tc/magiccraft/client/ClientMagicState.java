package tc.magiccraft.client;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.TalentTree;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellValues;

/**
 * Client-side view of the local player's synced magic data, plus pure formatting helpers shared
 * across the HUD, spell wheel and spell book.
 */
public final class ClientMagicState {
    private static Set<Identifier> activeSpells = Set.of();
    private static TalentTree talentTree = TalentTree.EMPTY;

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
        talentTree = TalentTree.EMPTY;
    }

    public static TalentTree talentTree() {
        return talentTree;
    }

    public static void setTalentTree(TalentTree tree) {
        talentTree = tree != null ? tree : TalentTree.EMPTY;
    }

    public static Identifier spellIcon(Identifier spellId) {
        return Identifier.fromNamespaceAndPath(spellId.getNamespace(), "textures/gui/spell/" + spellId.getPath() + ".png");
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
        boolean learned = data.hasLearned(spellId);
        Spell spell = MagicRegistries.SPELLS.get(spellId).map(holder -> holder.value()).orElse(null);
        if (!learned || spell == null) {
            return new SpellBookEntry(spellId, false, Optional.empty(), Optional.empty());
        }
        SpellValues base = MagicCore.SPELL_CONFIG.values(spellId, spell);
        SpellValues values = caster != null ? MagicAttributes.applyToValues(caster, base) : base;
        return new SpellBookEntry(spellId, true, Optional.of(spell.form()), Optional.of(values));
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
            Optional<SpellValues> values) {
    }
}
