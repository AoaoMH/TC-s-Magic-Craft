package tc.magiccraft.core.item;

/**
 * Per-wand-wood innate basic cast parameters used when left-click has no custom spell bound.
 */
public record WandBasicAttack(
        int color,
        double range,
        float damage,
        double knockback,
        int cooldownTicks,
        int slownessTicks,
        float pitch) {
    public static final WandBasicAttack DEFAULT = new WandBasicAttack(0x7CE8FF, 24.0, 3.0F, 0.25, 8, 0, 1.35F);
}
