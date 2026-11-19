package tc.magiccraft.core.item;

import java.util.Locale;

import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;

/**
 * Innate basic-attack parameters resolved from a wand's core when left-click has no custom spell
 * bound.
 */
public record WandBasicAttack(
        int color,
        double range,
        float damage,
        double knockback,
        int cooldownTicks,
        BasicAttackEffect effect,
        int effectDurationTicks,
        int maxTargets,
        double chainRange,
        double chainDamageRatio,
        float pitch) {
    /** Synthetic wheel/slot identifier representing the held wand's innate attack. */
    public static final Identifier ID = TcMagic.id("basic_attack");
    /** Config section id used for wands without a registered core. */
    public static final Identifier DEFAULT_ID = TcMagic.id("none");

    public static final WandBasicAttack DEFAULT = new WandBasicAttack(
            0x7CE8FF, 24.0, 3.0F, 0.15, 10, BasicAttackEffect.NONE, 0, 1, 0.0, 0.0, 1.35F);

    /** Secondary effect triggered when a basic attack hits. */
    public enum BasicAttackEffect {
        NONE,
        IGNITE,
        SLOWNESS,
        KNOCKBACK,
        PIERCE,
        CHAIN,
        SPLASH;

        public String translationKey() {
            return "tooltip.tcmagic.basic_attack.effect." + name().toLowerCase(Locale.ROOT);
        }
    }

    public WandBasicAttack withNumbers(
            double newRange,
            float newDamage,
            double newKnockback,
            int newCooldownTicks,
            int newEffectDurationTicks,
            int newMaxTargets,
            double newChainRange,
            double newChainDamageRatio) {
        return new WandBasicAttack(
                color,
                newRange,
                newDamage,
                newKnockback,
                newCooldownTicks,
                effect,
                newEffectDurationTicks,
                newMaxTargets,
                newChainRange,
                newChainDamageRatio,
                pitch);
    }
}
