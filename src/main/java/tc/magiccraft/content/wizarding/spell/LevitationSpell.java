package tc.magiccraft.content.wizarding.spell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.RayTargeting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellReactive;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * Wingardium Leviosa: suspends the target creature off the ground and moves it freely in 3D space
 * following the caster's aim and movement while the cast key is held.
 */
public final class LevitationSpell implements SustainedSpell {
    public static final Identifier PERK_HEAVY_FALL = TcMagic.id("wingardium_leviosa/heavy_fall");
    public static final Identifier PERK_SOFT_LANDING = TcMagic.id("wingardium_leviosa/soft_landing");
    public static final Identifier PERK_FLING = TcMagic.id("wingardium_leviosa/fling");
    public static final Identifier PERK_TETHER = TcMagic.id("wingardium_leviosa/tether");
    public static final Identifier PERK_METEOR_SLAM = TcMagic.id("wingardium_leviosa/meteor_slam");
    public static final Identifier PERK_SELF_FLIGHT = TcMagic.id("wingardium_leviosa/self_flight");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_HEAVY_FALL, PERK_SOFT_LANDING, PERK_FLING, PERK_TETHER, PERK_METEOR_SLAM, PERK_SELF_FLIGHT);

    private static final double AIM_RADIUS = 0.75;
    private static final double MIN_HOLD_DISTANCE = 3.0;
    private static final double INITIAL_HOVER_LIFT = 1.35;
    private static final double FOLLOW_GAIN = 0.38;
    private static final double MAX_FOLLOW_SPEED = 1.25;
    private static final double WALL_BACKOFF = 0.65;
    private static final int PARTICLE_INTERVAL_TICKS = 3;
    private static final int POST_LEVITATION_FALL_TICKS = 60;
    private static final int METEOR_SLAM_WINDOW_TICKS = 100;
    private static final double TETHER_RADIUS = 3.0;
    private static final int MAX_TETHER_EXTRA = 2;
    private static final double FLING_SPEED = 1.65;
    private static final double METEOR_SLAM_RADIUS = 3.0;
    private static final double METEOR_SLAM_MAX_DAMAGE = 20.0;
    private static final float SELF_FLIGHT_SPEED = 0.025F;
    private static final int PURPLE_COLOR = 0xB44CFF;
    private static final DustParticleOptions PURPLE_DUST = new DustParticleOptions(0xC97BFF, 0.75F);

    private static final Identifier MARK_HEAVY_FALL = TcMagic.id("levitation_heavy_fall");
    private static final Identifier MARK_SOFT_LANDING = TcMagic.id("levitation_soft_landing");
    private static final Identifier MARK_METEOR_SLAM = TcMagic.id("levitation_meteor_slam");

    static {
        SpellMarks.registerFallHandler(MARK_HEAVY_FALL, (event, entry) ->
                event.setDamageMultiplier((float) (event.getDamageMultiplier() * 2.0)));
        SpellMarks.registerFallHandler(MARK_SOFT_LANDING, (event, entry) -> {
            event.setDamageMultiplier(0.0F);
            event.setCanceled(true);
        });
        SpellMarks.registerFallHandler(MARK_METEOR_SLAM, (event, entry) -> {
            LivingEntity slammed = event.getEntity();
            SpellMarks.clear(slammed, MARK_METEOR_SLAM);
            double fallHeight = Math.max(event.getDistance(), Math.max(0.0, entry.value() - slammed.getY()));
            double rawDamage = Math.min(METEOR_SLAM_MAX_DAMAGE, fallHeight);
            if (rawDamage <= 0.0 || slammed.level().isClientSide()) {
                return;
            }
            UUID casterId = entry.casterId();
            ServerPlayer caster = casterId != null
                    ? slammed.level().getServer().getPlayerList().getPlayer(casterId)
                    : null;
            if (caster == null) {
                return;
            }
            double scaled = MagicAttributes.factorsOf(caster).scaleDamage(rawDamage);
            Vec3 impactPos = slammed.position();
            double radiusSqr = METEOR_SLAM_RADIUS * METEOR_SLAM_RADIUS;
            for (LivingEntity victim : slammed.level().getEntitiesOfClass(
                    LivingEntity.class,
                    new AABB(impactPos, impactPos).inflate(METEOR_SLAM_RADIUS),
                    candidate -> candidate != caster && candidate.isAlive()
                            && candidate.distanceToSqr(impactPos) <= radiusSqr)) {
                SpellDamage.hurt(caster, slammed, victim, scaled, MagicDamageTypes.SPELL, PURPLE_COLOR);
            }
        });
    }

    @Override
    public CastForm form() {
        return CastForm.CHANNEL;
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(6.0)
                .range(16.0)
                .duration(8.0)
                .stat(SpellStat.DRAG_SPEED, MAX_FOLLOW_SPEED)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.CONTROL, SpellTags.UTILITY);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xB9A7FF;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public Optional<Effect> begin(CastContext context) {
        ServerPlayer caster = context.caster();
        double range = context.values().range();
        List<LivingEntity> candidates = RayTargeting.find(caster, range, AIM_RADIUS, entity -> entity instanceof LivingEntity).stream()
                .map(LivingEntity.class::cast)
                .toList();
        LivingEntity primary = null;
        for (LivingEntity candidate : candidates) {
            if (candidate instanceof SpellReactive reactive && reactive.interceptSpell(context)) {
                return Optional.of(new InterceptedEffect());
            }
            if (context.canControl(candidate)) {
                primary = candidate;
                break;
            }
        }
        if (primary == null) {
            if (context.has(PERK_SELF_FLIGHT)) {
                return Optional.of(new SelfFlightEffect(caster));
            }
            return Optional.empty();
        }
        LivingEntity chosen = primary;
        double holdDistance = Mth.clamp(
                caster.getEyePosition().distanceTo(chosen.getBoundingBox().getCenter()),
                MIN_HOLD_DISTANCE,
                Math.max(MIN_HOLD_DISTANCE, range));
        List<LiftedTarget> targets = new ArrayList<>();
        targets.add(LiftedTarget.capture(chosen, Vec3.ZERO));
        if (context.has(PERK_TETHER)) {
            Vec3 center = chosen.getBoundingBox().getCenter();
            double tetherSqr = TETHER_RADIUS * TETHER_RADIUS;
            chosen.level().getEntitiesOfClass(
                            LivingEntity.class,
                            chosen.getBoundingBox().inflate(TETHER_RADIUS),
                            candidate -> candidate != caster && candidate != chosen
                                    && candidate.isAlive()
                                    && context.canControl(candidate)
                                    && candidate.getBoundingBox().getCenter().distanceToSqr(center) <= tetherSqr)
                    .stream()
                    .sorted(Comparator.comparingDouble(candidate -> candidate.getBoundingBox().getCenter().distanceToSqr(center)))
                    .limit(MAX_TETHER_EXTRA)
                    .forEach(extra -> targets.add(LiftedTarget.capture(
                            extra, extra.getBoundingBox().getCenter().subtract(center))));
        }
        return Optional.of(new Levitation(context, targets, holdDistance));
    }

    private static final class InterceptedEffect implements Effect {
        @Override
        public boolean onStarted() {
            return false;
        }

        @Override
        public boolean tick() {
            return false;
        }

        @Override
        public void end() {
        }
    }

    private static final class LiftedTarget {
        private final LivingEntity entity;
        private final boolean hadNoGravity;
        private final Vec3 anchorOffset;
        private double peakY;

        private LiftedTarget(LivingEntity entity, boolean hadNoGravity, Vec3 anchorOffset, double peakY) {
            this.entity = entity;
            this.hadNoGravity = hadNoGravity;
            this.anchorOffset = anchorOffset;
            this.peakY = peakY;
        }

        private static LiftedTarget capture(LivingEntity entity, Vec3 anchorOffset) {
            boolean wasNoGravity = entity.isNoGravity();
            entity.setNoGravity(true);
            entity.resetFallDistance();
            return new LiftedTarget(entity, wasNoGravity, anchorOffset, entity.getY());
        }
    }

    private static final class Levitation implements Effect {
        private final CastContext context;
        private final List<LiftedTarget> targets;
        private final double holdDistance;
        private int age;

        private Levitation(CastContext context, List<LiftedTarget> targets, double holdDistance) {
            this.context = context;
            this.targets = targets;
            this.holdDistance = holdDistance;
            for (LiftedTarget entry : targets) {
                SpellVisualPayload.broadcast(context.caster(), SpellVisualPayload.Kind.LEVITATE_START,
                        entry.entity.getId(), entry.entity.getBoundingBox().getCenter(), PURPLE_COLOR);
            }
        }

        @Override
        public boolean tick() {
            ServerPlayer caster = context.caster();
            double range = context.values().range();
            Vec3 eye = caster.getEyePosition();
            Vec3 desired = eye.add(caster.getLookAngle().scale(holdDistance)).add(0.0, INITIAL_HOVER_LIFT, 0.0);
            HitResult blockHit = context.level().clip(new ClipContext(eye, desired, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            Vec3 anchor = desired;
            if (blockHit.getType() != HitResult.Type.MISS) {
                Vec3 dir = desired.subtract(eye);
                double len = dir.length();
                anchor = len > 1.0E-4 ? blockHit.getLocation().subtract(dir.scale(WALL_BACKOFF / len)) : blockHit.getLocation();
            }

            double maxSpeed = Math.max(0.1, context.values().get(SpellStat.DRAG_SPEED));
            boolean emitParticles = age++ % PARTICLE_INTERVAL_TICKS == 0;
            boolean anyAlive = false;
            for (LiftedTarget entry : targets) {
                LivingEntity target = entry.entity;
                if (!target.isAlive() || target.level() != context.level()
                        || target.distanceToSqr(caster) > (range + 4.0) * (range + 4.0)) {
                    target.setNoGravity(entry.hadNoGravity);
                    continue;
                }
                anyAlive = true;
                entry.peakY = Math.max(entry.peakY, target.getY());
                Vec3 targetAnchor = anchor.add(entry.anchorOffset);
                Vec3 delta = targetAnchor.subtract(target.getBoundingBox().getCenter()).scale(FOLLOW_GAIN);
                if (delta.lengthSqr() > maxSpeed * maxSpeed) {
                    delta = delta.normalize().scale(maxSpeed);
                }
                target.setDeltaMovement(delta);
                target.resetFallDistance();
                if (target instanceof ServerPlayer) {
                    // Players move themselves on their client, so the new velocity has to be sent to them.
                    target.hurtMarked = true;
                }
                if (emitParticles) {
                    context.level().sendParticles(PURPLE_DUST, target.getX(), target.getY(0.5), target.getZ(), 3,
                            target.getBbWidth() * 0.55, target.getBbHeight() * 0.35, target.getBbWidth() * 0.55, 0.01);
                }
            }
            return anyAlive;
        }

        @Override
        public void end() {
            end(EndReason.INTERRUPTED);
        }

        @Override
        public void end(EndReason reason) {
            ServerPlayer caster = context.caster();
            for (LiftedTarget entry : targets) {
                LivingEntity target = entry.entity;
                target.setNoGravity(entry.hadNoGravity);
                if (target.isAlive() && target.level() == context.level()) {
                    if (context.has(PERK_HEAVY_FALL)) {
                        SpellMarks.apply(target, MARK_HEAVY_FALL, POST_LEVITATION_FALL_TICKS, 2.0, caster);
                    } else if (context.has(PERK_SOFT_LANDING)) {
                        SpellMarks.apply(target, MARK_SOFT_LANDING, POST_LEVITATION_FALL_TICKS, 0.0, caster);
                    }
                    if (reason == EndReason.MANUAL && context.has(PERK_FLING)) {
                        target.setDeltaMovement(caster.getLookAngle().scale(FLING_SPEED));
                        target.hurtMarked = true;
                    } else if (reason != EndReason.INTERRUPTED && context.has(PERK_METEOR_SLAM)) {
                        double peak = Math.max(entry.peakY, target.getY());
                        Vec3 motion = target.getDeltaMovement();
                        target.setDeltaMovement(motion.x, -1.8, motion.z);
                        target.hurtMarked = true;
                        SpellMarks.apply(target, MARK_METEOR_SLAM, METEOR_SLAM_WINDOW_TICKS, peak, caster);
                    }
                }
                SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LEVITATE_END, target.getId(),
                        target.getBoundingBox().getCenter(), PURPLE_COLOR);
            }
        }
    }

    private static final class SelfFlightEffect implements Effect {
        private final ServerPlayer caster;
        private final boolean hadMayfly;
        private final boolean wasFlying;
        private final float previousFlyingSpeed;

        private SelfFlightEffect(ServerPlayer caster) {
            this.caster = caster;
            Abilities abilities = caster.getAbilities();
            this.hadMayfly = abilities.mayfly;
            this.wasFlying = abilities.flying;
            this.previousFlyingSpeed = abilities.getFlyingSpeed();
            abilities.mayfly = true;
            abilities.flying = true;
            abilities.setFlyingSpeed(SELF_FLIGHT_SPEED);
            caster.onUpdateAbilities();
            caster.resetFallDistance();
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LEVITATE_START, caster.getId(),
                    caster.getBoundingBox().getCenter(), PURPLE_COLOR);
        }

        @Override
        public boolean tick() {
            Abilities abilities = caster.getAbilities();
            if (!abilities.mayfly || abilities.getFlyingSpeed() != SELF_FLIGHT_SPEED) {
                abilities.mayfly = true;
                abilities.setFlyingSpeed(SELF_FLIGHT_SPEED);
                caster.onUpdateAbilities();
            }
            caster.resetFallDistance();
            return true;
        }

        @Override
        public void end() {
            Abilities abilities = caster.getAbilities();
            abilities.mayfly = hadMayfly;
            if (!hadMayfly) {
                abilities.flying = false;
            } else {
                abilities.flying = wasFlying;
            }
            abilities.setFlyingSpeed(previousFlyingSpeed);
            caster.onUpdateAbilities();
            caster.resetFallDistance();
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LEVITATE_END, caster.getId(),
                    caster.getBoundingBox().getCenter(), PURPLE_COLOR);
        }
    }
}
