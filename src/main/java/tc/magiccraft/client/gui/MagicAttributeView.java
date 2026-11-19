package tc.magiccraft.client.gui;

import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.neoforged.neoforge.registries.DeferredHolder;
import tc.magiccraft.core.MagicAttributes;

/**
 * How one magic attribute is presented on the attribute page.
 *
 * @param multiplier true for attributes whose value is a factor around 1.0, shown as a bonus over
 *                   100%; false for attributes that already are a fraction, shown as is
 * @param cap        the highest value that has any effect; anything above is shown as this
 */
public record MagicAttributeView(DeferredHolder<Attribute, Attribute> attribute, boolean multiplier, double cap, int color) {
    private static final double NO_CAP = Double.MAX_VALUE;
    private static final List<MagicAttributeView> ALL = List.of(
            new MagicAttributeView(MagicAttributes.SPELL_POWER, true, NO_CAP, 0xFFFFB86B),
            new MagicAttributeView(MagicAttributes.COOLDOWN_REDUCTION, false, MagicAttributes.MAX_COOLDOWN_REDUCTION, 0xFF66D9FF),
            new MagicAttributeView(MagicAttributes.CAST_RANGE, true, NO_CAP, 0xFFC58BFF),
            new MagicAttributeView(MagicAttributes.EFFECT_DURATION, true, NO_CAP, 0xFF8BE2FF),
            new MagicAttributeView(MagicAttributes.EFFECT_AREA, true, NO_CAP, 0xFF9BE58A),
            new MagicAttributeView(MagicAttributes.CRIT_CHANCE, false, NO_CAP, 0xFFFF8A8A));

    public static List<MagicAttributeView> all() {
        return ALL;
    }

    public String nameKey() {
        return "attribute.name.tcmagic." + attribute.getId().getPath();
    }

    public String descriptionKey() {
        return "screen.tcmagic.attributes." + attribute.getId().getPath() + ".desc";
    }

    /** The value in effect for the entity, or the attribute's default without an entity. */
    public double valueOf(@Nullable LivingEntity entity) {
        Holder<Attribute> holder = attribute;
        AttributeInstance instance = entity != null ? entity.getAttribute(holder) : null;
        return Math.min(cap, instance != null ? instance.getValue() : attribute.get().getDefaultValue());
    }

    /** Formats 1.25 as "+25%" for multipliers and 0.15 as "15%" for fractions. */
    public String format(double value) {
        double percent = (multiplier ? value - 1.0 : value) * 100.0;
        String number = String.format(Locale.ROOT, "%.1f", percent);
        if (number.endsWith(".0")) {
            number = number.substring(0, number.length() - 2);
        }
        if (number.equals("-0")) {
            number = "0";
        }
        return (multiplier && percent > -0.05 ? "+" : "") + number + "%";
    }
}
