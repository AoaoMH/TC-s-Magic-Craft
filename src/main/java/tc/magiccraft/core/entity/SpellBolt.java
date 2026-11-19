package tc.magiccraft.core.entity;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import tc.magiccraft.core.MagicEntities;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.ProjectileSpell;
import tc.magiccraft.core.spell.SpellStat;

/**
 * The flying bolt of a projectile spell. It has no model; it flies straight, ignores gravity and
 * vanishes on the first thing it touches or once it has covered the spell's range.
 */
public class SpellBolt extends Projectile {
    private static final double BLOCKS_PER_TICK = 1.5;
    private static final double HIT_MARGIN = 0.3;
    private static final int TRAIL_PARTICLES_PER_TICK = 1;
    private static final EntityDataAccessor<Integer> TRAIL_COLOR = SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.INT);

    private @Nullable CastContext context;
    private double remainingDistance;
    private int hitsRemaining = 1;
    private final Set<Integer> hitEntityIds = new HashSet<>();
    private boolean reflectedThisTick;

    public SpellBolt(EntityType<? extends SpellBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public int trailColor() {
        return getEntityData().get(TRAIL_COLOR);
    }

    /** Redirects a live bolt back toward its previous caster when reflected by a ward. */
    public void reflectFromWard(LivingEntity defender) {
        Entity previousOwner = getOwner();
        double speed = getDeltaMovement().length();
        if (speed <= 1.0E-4) {
            speed = BLOCKS_PER_TICK;
        }
        Vec3 returnDir = previousOwner != null
                ? previousOwner.getBoundingBox().getCenter().subtract(position()).normalize()
                : getDeltaMovement().normalize().scale(-1.0);
        setOwner(defender);
        if (defender instanceof ServerPlayer defenderPlayer && context != null) {
            context = new CastContext(defenderPlayer, context.spellId(), context.spell(), context.values(), context.perks(), context.tags());
        }
        hitEntityIds.clear();
        hitEntityIds.add(defender.getId());
        setDeltaMovement(returnDir.scale(speed));
        remainingDistance = Math.max(remainingDistance, 24.0);
        reflectedThisTick = true;
        hurtMarked = true;
    }

    public static void launch(CastContext context) {
        launch(context, context.caster().getLookAngle());
    }

    /** Launches a bolt along an explicit direction vector (used by fan/multi-bolt talents). */
    public static void launch(CastContext context, Vec3 direction) {
        ServerPlayer caster = context.caster();
        SpellBolt bolt = new SpellBolt(MagicEntities.SPELL_BOLT.get(), context.level());
        bolt.context = context;
        bolt.remainingDistance = context.values().range();
        double configuredSpeed = context.values().get(SpellStat.PROJECTILE_SPEED);
        double speed = configuredSpeed > 0.0
                ? configuredSpeed
                : (context.spell() instanceof ProjectileSpell spell ? spell.speed() : BLOCKS_PER_TICK);
        if (context.spell() instanceof ProjectileSpell spell) {
            bolt.getEntityData().set(TRAIL_COLOR, spell.trailColor());
            bolt.hitsRemaining = Math.max(1, spell.maxHits(context));
        }
        bolt.setOwner(caster);
        bolt.setPos(caster.getEyePosition());
        Vec3 normalized = direction.lengthSqr() > 1.0E-8 ? direction.normalize() : caster.getLookAngle();
        bolt.setDeltaMovement(normalized.scale(speed));
        context.level().addFreshEntity(bolt);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            Vec3 from = position();
            Vec3 step = getDeltaMovement();
            setPos(from.add(step));
            // Spawned from the logic tick, not from a renderer, so the trail survives entity culling.
            DustParticleOptions dust = new DustParticleOptions(getEntityData().get(TRAIL_COLOR), 0.5F);
            for (int i = 0; i < TRAIL_PARTICLES_PER_TICK; i++) {
                Vec3 point = from.add(step.scale((double) i / TRAIL_PARTICLES_PER_TICK));
                level().addParticle(dust, point.x, point.y, point.z, 0.0, 0.0, 0.0);
            }
            return;
        }
        if (context == null) {
            discard();
            return;
        }

        Vec3 movement = getDeltaMovement();
        if (movement.length() > remainingDistance) {
            movement = movement.normalize().scale(remainingDistance);
            setDeltaMovement(movement);
        }
        Vec3 segmentStart = position();
        Vec3 segmentEnd = segmentStart.add(movement);
        Vec3 cursor = segmentStart;
        Vec3 flightEnd = segmentEnd;
        while (cursor.distanceToSqr(segmentEnd) > 1.0E-8) {
            HitResult hit = findHit(cursor, segmentEnd);
            if (hit.getType() == HitResult.Type.MISS) {
                break;
            }
            flightEnd = hit.getLocation();
            reflectedThisTick = false;
            if (EventHooks.onProjectileImpact(this, hit)) {
                if (context.spell() instanceof ProjectileSpell spell) {
                    spell.onFlightTick(context, segmentStart, flightEnd);
                }
                if (reflectedThisTick) {
                    reflectedThisTick = false;
                } else {
                    discard();
                }
                return;
            }
            onHit(hit);
            if (hit.getType() == HitResult.Type.BLOCK || hitsRemaining <= 0) {
                if (context.spell() instanceof ProjectileSpell spell) {
                    spell.onFlightTick(context, segmentStart, flightEnd);
                }
                discard();
                return;
            }
            if (hit instanceof EntityHitResult entityHit) {
                hitEntityIds.add(entityHit.getEntity().getId());
            }
            cursor = hit.getLocation();
        }
        if (context.spell() instanceof ProjectileSpell spell) {
            spell.onFlightTick(context, segmentStart, segmentEnd);
        }
        setPos(segmentEnd);
        remainingDistance -= movement.length();
        if (remainingDistance <= 1.0E-4) {
            discard();
        }
    }

    /**
     * The first block or entity between the two points. Unlike the vanilla projectile search, the
     * margin around entities is constant and an entity already overlapping the start counts as hit;
     * otherwise a bolt that stops just short of a target passes through it on the next tick.
     */
    private HitResult findHit(Vec3 from, Vec3 to) {
        HitResult blockHit = level().clipIncludingBorder(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = blockHit.getType() == HitResult.Type.MISS ? to : blockHit.getLocation();

        HitResult nearest = blockHit;
        double nearestDistance = Double.MAX_VALUE;
        for (Entity entity : level().getEntities(this, new AABB(from, end).inflate(1.0), this::canHitEntity)) {
            AABB box = entity.getBoundingBox().inflate(HIT_MARGIN);
            Optional<Vec3> point = box.contains(from) ? Optional.of(from) : box.clip(from, end);
            if (point.isPresent() && from.distanceToSqr(point.get()) < nearestDistance) {
                nearestDistance = from.distanceToSqr(point.get());
                nearest = new EntityHitResult(entity, point.get());
            }
        }
        return nearest;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !ownedBy(entity) && !hitEntityIds.contains(entity.getId());
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        super.onHitEntity(hitResult);
        Entity target = hitResult.getEntity();
        hitEntityIds.add(target.getId());
        hitsRemaining--;
        if (context != null && context.spell() instanceof ProjectileSpell spell && (!spell.disruptive() || context.canDamage(target))) {
            spell.onHit(context, target);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hitResult) {
        super.onHitBlock(hitResult);
        if (context != null && context.spell() instanceof ProjectileSpell spell) {
            spell.onHitBlock(context, hitResult);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        entityData.define(TRAIL_COLOR, 0xFFFFFF);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }
}
