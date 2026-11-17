package tc.magiccraft.content.wizarding.spell;

import java.util.Optional;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.cast.RayTargeting;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * Wingardium Leviosa: suspends the target creature off the ground and moves it freely in 3D space
 * following the caster's aim and movement while the cast key is held.
 */
public final class LevitationSpell implements SustainedSpell {
    private static final double AIM_RADIUS = 0.75;
    private static final double MIN_HOLD_DISTANCE = 3.0;
    private static final double INITIAL_HOVER_LIFT = 1.35;
    private static final double FOLLOW_GAIN = 0.38;
    private static final double MAX_FOLLOW_SPEED = 1.25;
    private static final double WALL_BACKOFF = 0.65;
    private static final int PARTICLE_INTERVAL_TICKS = 3;
    private static final int PURPLE_COLOR = 0xB44CFF;
    private static final DustParticleOptions PURPLE_DUST = new DustParticleOptions(0xC97BFF, 0.75F);

    @Override
    public CastForm form() {
        return CastForm.CHANNEL;
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.ofSeconds(6.0, 16.0, 8.0, 10);
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public Optional<Effect> begin(CastContext context) {
        return RayTargeting.find(context.caster(), context.values().range(), AIM_RADIUS, entity -> entity instanceof LivingEntity).stream()
                .filter(context::canAffect)
                .findFirst()
                .map(target -> new Levitation(context, (LivingEntity) target));
    }

    private static final class Levitation implements Effect {
        private final CastContext context;
        private final LivingEntity target;
        private final boolean hadNoGravity;
        private final double holdDistance;
        private int age;

        private Levitation(CastContext context, LivingEntity target) {
            this.context = context;
            this.target = target;
            this.hadNoGravity = target.isNoGravity();
            double dist = context.caster().getEyePosition().distanceTo(target.getBoundingBox().getCenter());
            this.holdDistance = Mth.clamp(dist, MIN_HOLD_DISTANCE, Math.max(MIN_HOLD_DISTANCE, context.values().range()));
            target.setNoGravity(true);
            SpellVisualPayload.broadcast(context.caster(), SpellVisualPayload.Kind.LEVITATE_START, target.getId(),
                    target.getBoundingBox().getCenter(), PURPLE_COLOR);
        }

        @Override
        public boolean tick() {
            ServerPlayer caster = context.caster();
            double range = context.values().range();
            if (!target.isAlive() || target.level() != context.level() || target.distanceToSqr(caster) > (range + 4.0) * (range + 4.0)) {
                return false;
            }
            Vec3 eye = caster.getEyePosition();
            Vec3 desired = eye.add(caster.getLookAngle().scale(holdDistance)).add(0.0, INITIAL_HOVER_LIFT, 0.0);
            HitResult blockHit = context.level().clip(new ClipContext(eye, desired, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            Vec3 anchor = desired;
            if (blockHit.getType() != HitResult.Type.MISS) {
                Vec3 dir = desired.subtract(eye);
                double len = dir.length();
                anchor = len > 1.0E-4 ? blockHit.getLocation().subtract(dir.scale(WALL_BACKOFF / len)) : blockHit.getLocation();
            }

            Vec3 delta = anchor.subtract(target.getBoundingBox().getCenter()).scale(FOLLOW_GAIN);
            if (delta.lengthSqr() > MAX_FOLLOW_SPEED * MAX_FOLLOW_SPEED) {
                delta = delta.normalize().scale(MAX_FOLLOW_SPEED);
            }
            target.setDeltaMovement(delta);
            target.resetFallDistance();
            if (target instanceof ServerPlayer) {
                // Players move themselves on their client, so the new velocity has to be sent to them.
                target.hurtMarked = true;
            }
            if (age++ % PARTICLE_INTERVAL_TICKS == 0) {
                context.level().sendParticles(PURPLE_DUST, target.getX(), target.getY(0.5), target.getZ(), 3,
                        target.getBbWidth() * 0.55, target.getBbHeight() * 0.35, target.getBbWidth() * 0.55, 0.01);
            }
            return true;
        }

        @Override
        public void end() {
            target.setNoGravity(hadNoGravity);
            SpellVisualPayload.broadcast(context.caster(), SpellVisualPayload.Kind.LEVITATE_END, target.getId(),
                    target.getBoundingBox().getCenter(), PURPLE_COLOR);
        }
    }
}
