package tc.magiccraft.core;

import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.PercentageAttribute;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.spell.AttributeFactors;
import tc.magiccraft.core.spell.SpellValues;

/**
 * Player-attached entity attributes governing spell scaling. All six are syncable vanilla entity
 * attributes so commands and other mods can inspect and modify them directly.
 */
public final class MagicAttributes {
    public static final double DEFAULT_SPELL_POWER = 1.0;
    public static final double DEFAULT_COOLDOWN_REDUCTION = 0.0;
    public static final double MAX_COOLDOWN_REDUCTION = AttributeFactors.MAX_COOLDOWN_REDUCTION;
    public static final double DEFAULT_CAST_RANGE = 1.0;
    public static final double DEFAULT_EFFECT_DURATION = 1.0;
    public static final double DEFAULT_EFFECT_AREA = 1.0;
    public static final double DEFAULT_CRIT_CHANCE = 0.05;

    private static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, TcMagic.MODID);

    /** Multiplies damage and healing dealt by spells and basic attacks. */
    public static final DeferredHolder<Attribute, Attribute> SPELL_POWER = ATTRIBUTES.register(
            "spell_power",
            () -> new RangedAttribute("attribute.name.tcmagic.spell_power", DEFAULT_SPELL_POWER, 0.0, 100.0).setSyncable(true));

    public static final DeferredHolder<Attribute, Attribute> COOLDOWN_REDUCTION = ATTRIBUTES.register(
            "cooldown_reduction",
            () -> new PercentageAttribute("attribute.name.tcmagic.cooldown_reduction", DEFAULT_COOLDOWN_REDUCTION, 0.0, 1.0).setSyncable(true));

    public static final DeferredHolder<Attribute, Attribute> CAST_RANGE = ATTRIBUTES.register(
            "cast_range",
            () -> new RangedAttribute("attribute.name.tcmagic.cast_range", DEFAULT_CAST_RANGE, 0.0, 100.0).setSyncable(true));

    public static final DeferredHolder<Attribute, Attribute> EFFECT_DURATION = ATTRIBUTES.register(
            "effect_duration",
            () -> new RangedAttribute("attribute.name.tcmagic.effect_duration", DEFAULT_EFFECT_DURATION, 0.0, 100.0).setSyncable(true));

    public static final DeferredHolder<Attribute, Attribute> EFFECT_AREA = ATTRIBUTES.register(
            "effect_area",
            () -> new RangedAttribute("attribute.name.tcmagic.effect_area", DEFAULT_EFFECT_AREA, 0.0, 100.0).setSyncable(true));

    public static final DeferredHolder<Attribute, Attribute> CRIT_CHANCE = ATTRIBUTES.register(
            "crit_chance",
            () -> new PercentageAttribute("attribute.name.tcmagic.crit_chance", DEFAULT_CRIT_CHANCE, 0.0, 1.0).setSyncable(true));

    /** Every magic attribute, in the order the attribute page lists them. */
    public static final List<DeferredHolder<Attribute, Attribute>> ALL = List.of(
            SPELL_POWER, COOLDOWN_REDUCTION, CAST_RANGE, EFFECT_DURATION, EFFECT_AREA, CRIT_CHANCE);

    private MagicAttributes() {
    }

    public static void register(IEventBus modEventBus) {
        ATTRIBUTES.register(modEventBus);
        modEventBus.addListener(MagicAttributes::attachToPlayers);
    }

    private static void attachToPlayers(EntityAttributeModificationEvent event) {
        ALL.forEach(attribute -> event.add(EntityType.PLAYER, attribute));
    }

    public static double spellPower(LivingEntity entity) {
        return Math.max(0.0, valueOf(entity, SPELL_POWER, DEFAULT_SPELL_POWER));
    }

    public static double effectiveCooldownReduction(LivingEntity entity) {
        return Mth.clamp(rawCooldownReduction(entity), 0.0, MAX_COOLDOWN_REDUCTION);
    }

    public static double rawCooldownReduction(LivingEntity entity) {
        return Math.max(0.0, valueOf(entity, COOLDOWN_REDUCTION, DEFAULT_COOLDOWN_REDUCTION));
    }

    public static double castRangeMultiplier(LivingEntity entity) {
        return Math.max(0.0, valueOf(entity, CAST_RANGE, DEFAULT_CAST_RANGE));
    }

    public static double effectDuration(LivingEntity entity) {
        return Math.max(0.0, valueOf(entity, EFFECT_DURATION, DEFAULT_EFFECT_DURATION));
    }

    public static double effectArea(LivingEntity entity) {
        return Math.max(0.0, valueOf(entity, EFFECT_AREA, DEFAULT_EFFECT_AREA));
    }

    public static double critChance(LivingEntity entity) {
        return Mth.clamp(valueOf(entity, CRIT_CHANCE, DEFAULT_CRIT_CHANCE), 0.0, 1.0);
    }

    /** A snapshot of the attributes that scale spell stats. */
    public static AttributeFactors factorsOf(LivingEntity entity) {
        return new AttributeFactors(
                spellPower(entity),
                rawCooldownReduction(entity),
                castRangeMultiplier(entity),
                effectDuration(entity),
                effectArea(entity));
    }

    /** Applies the caster's magic attributes to base spell values, without any talents. */
    public static SpellValues applyToValues(LivingEntity caster, SpellValues base) {
        return base.resolve(List.of(), factorsOf(caster));
    }

    private static double valueOf(LivingEntity entity, Holder<Attribute> attribute, double fallback) {
        AttributeInstance instance = entity.getAttribute(attribute);
        return instance != null ? instance.getValue() : fallback;
    }
}
