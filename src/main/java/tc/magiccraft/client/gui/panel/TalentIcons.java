package tc.magiccraft.client.gui.panel;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.spell.SpellStat;

/** Resolves 16x16 icon textures for spell talent options and spell tags. */
public final class TalentIcons {
    public static final Identifier GENERIC_ICON = TcMagic.id("stat_special");
    public static final List<String> ALL_ICON_NAMES = List.of(
            "combat", "control", "utility", "defense", "mobility", "healing", "gathering", "environment",
            "fire", "ice", "lightning", "water", "earth", "nature", "arcane", "light", "shadow",
            "area_spread", "chain_bounce", "pierce", "split_multi", "knockback", "root", "stun", "bleed_dot",
            "drain", "vulnerable_mark", "shield_absorb", "auto_trigger", "ally_share", "direct_pickup", "drop_bonus",
            "stat_cooldown", "stat_range", "stat_duration", "stat_power", "stat_radius", "stat_special");

    private static final Map<Identifier, Identifier> STAT_ICONS = Map.of(
            SpellStat.COOLDOWN.id(), TcMagic.id("stat_cooldown"),
            SpellStat.RANGE.id(), TcMagic.id("stat_range"),
            SpellStat.DURATION.id(), TcMagic.id("stat_duration"),
            SpellStat.POWER.id(), TcMagic.id("stat_power"),
            SpellStat.RADIUS.id(), TcMagic.id("stat_radius"));

    private TalentIcons() {
    }

    public static Identifier textureLocation(Identifier iconId) {
        return Identifier.fromNamespaceAndPath(
                iconId.getNamespace(),
                "textures/gui/talent/" + iconId.getPath() + ".png");
    }

    public static Identifier tagTexture(Identifier tagId) {
        return textureLocation(tagId);
    }

    public static Identifier resolveOptionIcon(SpellTalents.Option option, Predicate<Identifier> textureExists) {
        if (option.icon().isPresent()) {
            Identifier declared = option.icon().get();
            return textureExists.test(textureLocation(declared)) ? declared : GENERIC_ICON;
        }
        if (option.perk().isEmpty() && !option.stats().isEmpty()) {
            Identifier statIcon = STAT_ICONS.getOrDefault(option.stats().get(0).stat(), GENERIC_ICON);
            if (textureExists.test(textureLocation(statIcon))) {
                return statIcon;
            }
        }
        return GENERIC_ICON;
    }

    public static Identifier resolveOptionTexture(SpellTalents.Option option, Predicate<Identifier> textureExists) {
        return textureLocation(resolveOptionIcon(option, textureExists));
    }

    public static Identifier resolveOptionTexture(SpellTalents.Option option) {
        var resourceManager = Minecraft.getInstance().getResourceManager();
        return resolveOptionTexture(option, loc -> resourceManager.getResource(loc).isPresent());
    }
}
