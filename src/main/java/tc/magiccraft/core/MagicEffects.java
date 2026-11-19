package tc.magiccraft.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;

public final class MagicEffects {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, TcMagic.MODID);

    /**
     * The entity cannot walk, fly or jump; {@code StunHandler} also stops it from attacking and
     * from picking a target.
     */
    public static final DeferredHolder<MobEffect, MobEffect> STUNNED = EFFECTS.register("stunned", () -> new MagicEffect(MobEffectCategory.HARMFUL, 0xC0392B)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, TcMagic.id("effect.stunned.movement_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.FLYING_SPEED, TcMagic.id("effect.stunned.flying_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, TcMagic.id("effect.stunned.jump_strength"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Projectiles that would hit the entity bounce off instead; see {@code ShieldHandler}. */
    public static final DeferredHolder<MobEffect, MobEffect> SHIELDED = EFFECTS.register("shielded", () -> new MagicEffect(MobEffectCategory.BENEFICIAL, 0x8FD3FF));

    /** Post-stun lingering stiffness preventing jumping. */
    public static final DeferredHolder<MobEffect, MobEffect> STIFFNESS = EFFECTS.register("stiffness", () -> new MagicEffect(MobEffectCategory.HARMFUL, 0x5A6A7A)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, TcMagic.id("effect.stiffness.jump_strength"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Locks horizontal movement, flying, and jumping while keeping upper-body actions intact. */
    public static final DeferredHolder<MobEffect, MobEffect> FROZEN = EFFECTS.register("frozen", () -> new MagicEffect(MobEffectCategory.HARMFUL, 0x78E6FF)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, TcMagic.id("effect.frozen.movement_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.FLYING_SPEED, TcMagic.id("effect.frozen.flying_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, TcMagic.id("effect.frozen.jump_strength"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Prevents movement, flying, and jumping without applying ice-chill semantics. */
    public static final DeferredHolder<MobEffect, MobEffect> ROOTED = EFFECTS.register("rooted", () -> new MagicEffect(MobEffectCategory.HARMFUL, 0x3D9970)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, TcMagic.id("effect.rooted.movement_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.FLYING_SPEED, TcMagic.id("effect.rooted.flying_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, TcMagic.id("effect.rooted.jump_strength"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    private MagicEffects() {
    }

    public static void register(IEventBus modEventBus) {
        EFFECTS.register(modEventBus);
    }

    /** The base class only has protected constructors. */
    private static final class MagicEffect extends MobEffect {
        private MagicEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
