package tc.magiccraft.core.entity;

import java.util.Optional;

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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import tc.magiccraft.core.MagicEntities;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.ProjectileSpell;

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

    public SpellBolt(EntityType<? extends SpellBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public int trailColor() {
        return getEntityData().get(TRAIL_COLOR);
    }

    public static void launch(CastContext context) {
        ServerPlayer caster = context.caster();
        SpellBolt bolt = new SpellBolt(MagicEntities.SPELL_BOLT.get(), context.level());
        bolt.context = context;
        bolt.remainingDistance = context.values().range();
        if (context.spell() instanceof ProjectileSpell spell) {
            bolt.getEntityData().set(TRAIL_COLOR, spell.trailColor());
        }
        double speed = context.spell() instanceof ProjectileSpell spell ? spell.speed() : BLOCKS_PER_TICK;
        bolt.setOwner(caster);
        bolt.setPos(caster.getEyePosition());
        bolt.setDeltaMovement(caster.getLookAngle().scale(speed));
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
        HitResult hit = findHit(position(), position().add(movement));
        if (hit.getType() != HitResult.Type.MISS) {
            if (!EventHooks.onProjectileImpact(this, hit)) {
                onHit(hit);
            }
            discard();
            return;
        }
        setPos(position().add(movement));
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
        return super.canHitEntity(entity) && !ownedBy(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        super.onHitEntity(hitResult);
        Entity target = hitResult.getEntity();
        if (context != null && context.spell() instanceof ProjectileSpell spell && context.canAffect(target)) {
            spell.onHit(context, target);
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
