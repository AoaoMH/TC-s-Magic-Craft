package tc.magiccraft.content.wizarding.spell;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.ProjectileSpell;
import tc.magiccraft.core.spell.SpellValues;

/** Stupefy: the target can neither move nor attack for a few seconds. */
public final class StupefySpell implements ProjectileSpell {
    private static final DustParticleOptions STUN_SPARK = new DustParticleOptions(0xFF4B5C, 0.9F);

    @Override
    public SpellValues defaults() {
        return SpellValues.ofSeconds(10.0, 24.0, 3.0, 10);
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public int trailColor() {
        return 0xFF2B3A;
    }

    @Override
    public double speed() {
        return 3.4;
    }

    @Override
    public void onHit(CastContext context, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            return;
        }
        Vec3 velocity = living.getDeltaMovement();
        living.setDeltaMovement(0.0, Math.min(0.0, velocity.y), 0.0);
        living.hurtMarked = true;
        living.addEffect(new MobEffectInstance(MagicEffects.STUNNED, context.values().durationTicks(), 0, false, true), context.caster());
        context.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.75F, 0.75F);
        context.level().sendParticles(STUN_SPARK, target.getX(), target.getY(0.7), target.getZ(), 14, 0.32, 0.38, 0.32, 0.08);
    }
}
