package tc.magiccraft.core;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.spell.SpellValues;

/**
 * Player-attached entity attributes governing spell scaling. All four are syncable vanilla entity
 * attributes so commands and other mods can inspect and modify them directly.
 */
public final class MagicAttributes {
    public static final double DEFAULT_SPELL_POWER = 1.0;
    public static final double DEFAULT_COOLDOWN_REDUCTION = 0.0;
    public static final double MAX_COOLDOWN_REDUCTION = 0.5;
    public static final double DEFAULT_CAST_RANGE = 1.0;
    public static final double DEFAULT_PROFICIENCY_GAIN = 1.0;

    private static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, TcMagic.MODID);

    public static final DeferredHolder<Attribute, Attribute> SPELL_POWER = ATTRIBUTES.register(
            "spell_power",
            () -> new RangedAttribute("attribute.name.tcmagic.spell_power", DEFAULT_SPELL_POWER, 0.0, 100.0).setSyncable(true));

    public static final DeferredHolder<Attribute, Attribute> COOLDOWN_REDUCTION = ATTRIBUTES.register(
            "cooldown_reduction",
            () -> new RangedAttribute("attribute.name.tcmagic.cooldown_reduction", DEFAULT_COOLDOWN_REDUCTION, 0.0, 1.0).setSyncable(true));

    public static final DeferredHolder<Attribute, Attribute> CAST_RANGE = ATTRIBUTES.register(
            "cast_range",
            () -> new RangedAttribute("attribute.name.tcmagic.cast_range", DEFAULT_CAST_RANGE, 0.0, 100.0).setSyncable(true));

    public static final DeferredHolder<Attribute, Attribute> PROFICIENCY_GAIN = ATTRIBUTES.register(
            "proficiency_gain",
            () -> new RangedAttribute("attribute.name.tcmagic.proficiency_gain", DEFAULT_PROFICIENCY_GAIN, 0.0, 100.0).setSyncable(true));

    private MagicAttributes() {
    }

    public static void register(IEventBus modEventBus) {
        ATTRIBUTES.register(modEventBus);
        modEventBus.addListener(MagicAttributes::attachToPlayers);
    }

    private static void attachToPlayers(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, SPELL_POWER);
        event.add(EntityType.PLAYER, COOLDOWN_REDUCTION);
        event.add(EntityType.PLAYER, CAST_RANGE);
        event.add(EntityType.PLAYER, PROFICIENCY_GAIN);
    }

    public static double spellPower(LivingEntity entity) {
        return Math.max(0.0, valueOf(entity, SPELL_POWER, DEFAULT_SPELL_POWER));
    }

    public static double effectiveCooldownReduction(LivingEntity entity) {
        return Mth.clamp(valueOf(entity, COOLDOWN_REDUCTION, DEFAULT_COOLDOWN_REDUCTION), 0.0, MAX_COOLDOWN_REDUCTION);
    }

    public static double rawCooldownReduction(LivingEntity entity) {
        return Math.max(0.0, valueOf(entity, COOLDOWN_REDUCTION, DEFAULT_COOLDOWN_REDUCTION));
    }

    public static double castRangeMultiplier(LivingEntity entity) {
        return Math.max(0.0, valueOf(entity, CAST_RANGE, DEFAULT_CAST_RANGE));
    }

    public static double proficiencyGain(LivingEntity entity) {
        return Math.max(0.0, valueOf(entity, PROFICIENCY_GAIN, DEFAULT_PROFICIENCY_GAIN));
    }

    /** Applies all four magic attributes to raw spell values, capping cooldown reduction at 50%. */
    public static SpellValues applyToValues(LivingEntity caster, SpellValues base) {
        return applyFactors(
                base,
                spellPower(caster),
                rawCooldownReduction(caster),
                castRangeMultiplier(caster),
                proficiencyGain(caster));
    }

    /** Pure calculation helper shared by server execution, UI display, and unit tests. */
    public static SpellValues applyFactors(
            SpellValues base,
            double spellPower,
            double cooldownReduction,
            double castRangeMultiplier,
            double proficiencyGain) {
        double effectiveCdr = Mth.clamp(cooldownReduction, 0.0, MAX_COOLDOWN_REDUCTION);
        int cooldownTicks = base.cooldownTicks() > 0
                ? Math.max(0, (int) Math.round(base.cooldownTicks() * (1.0 - effectiveCdr)))
                : 0;
        double range = base.range() > 0.0
                ? Math.max(0.0, base.range() * Math.max(0.0, castRangeMultiplier))
                : 0.0;
        int durationTicks = base.durationTicks() > 0
                ? Math.max(1, (int) Math.round(base.durationTicks() * Math.max(0.0, spellPower)))
                : 0;
        int proficiency = base.proficiency() > 0
                ? Math.max(0, (int) Math.round(base.proficiency() * Math.max(0.0, proficiencyGain)))
                : 0;
        return new SpellValues(cooldownTicks, range, durationTicks, proficiency);
    }

    private static double valueOf(LivingEntity entity, Holder<Attribute> attribute, double fallback) {
        AttributeInstance instance = entity.getAttribute(attribute);
        return instance != null ? instance.getValue() : fallback;
    }
}
