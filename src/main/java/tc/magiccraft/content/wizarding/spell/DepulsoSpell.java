package tc.magiccraft.content.wizarding.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.RayTargeting;
import tc.magiccraft.core.cast.ServerTickTasks;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

public final class DepulsoSpell implements RaySpell {
    public static final Identifier PERK_SLAM_IMPACT = TcMagic.id("depulso/slam_impact");
    public static final Identifier PERK_DISPERSE = TcMagic.id("depulso/disperse");
    public static final Identifier PERK_LAUNCH_UP = TcMagic.id("depulso/launch_up");
    public static final Identifier PERK_RECOIL = TcMagic.id("depulso/recoil");
    public static final Identifier PERK_SHOCKWAVE_RING = TcMagic.id("depulso/shockwave_ring");
    public static final Identifier PERK_BATTERING_RAM = TcMagic.id("depulso/battering_ram");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_SLAM_IMPACT,
            PERK_DISPERSE,
            PERK_LAUNCH_UP,
            PERK_RECOIL,
            PERK_SHOCKWAVE_RING,
            PERK_BATTERING_RAM);

    private static final double SLAM_DAMAGE = 6.0;
    private static final int SLAM_STUN_TICKS = 20;
    private static final int SLAM_MONITOR_TICKS = 15;
    private static final double BATTERING_RAM_DAMAGE = 8.0;

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(5.0)
                .range(8.0)
                .power(1.5, SpellStat.Format.NUMBER)
                .stat(SpellStat.IMPACT_DAMAGE, 4.0)
                .radius(2.0)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.CONTROL, SpellTags.COMBAT);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x5C9EFF;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public boolean canTarget(Entity entity) {
        return entity instanceof LivingEntity;
    }

    @Override
    public boolean canTarget(CastContext context, Entity entity) {
        if (entity == context.caster()) {
            return false;
        }
        if (entity instanceof LivingEntity) {
            return true;
        }
        return context.has(PERK_DISPERSE) && (entity instanceof Projectile || entity instanceof ItemEntity);
    }

    @Override
    public List<Entity> findTargets(CastContext context, double range, double radius) {
        ServerPlayer caster = context.caster();
        Vec3 look = caster.getLookAngle();
        if (context.has(PERK_RECOIL)) {
            double strength = context.values().power();
            caster.setDeltaMovement(new Vec3(-look.x * strength, Math.max(0.28, -look.y * strength * 0.45), -look.z * strength));
            caster.hurtMarked = true;
        }
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.WIND_CHARGE_THROW, SoundSource.PLAYERS, 0.9F, 0.9F);
        Vec3 wavePos = caster.getEyePosition().add(look.scale(1.4));
        context.level().sendParticles(ParticleTypes.GUST, wavePos.x, wavePos.y, wavePos.z, 2, 0.3, 0.2, 0.3, 0.05);

        if (context.has(PERK_SHOCKWAVE_RING)) {
            return findRingTargets(context, range);
        }
        if (context.has(PERK_BATTERING_RAM)) {
            RayHitscan.HitscanResult hit = RayHitscan.trace(caster, range, radius, entity -> canTarget(context, entity));
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.BEAM, -1, hit.hitLocation(), themeColor());
            return hit.hitEntity() != null ? List.of(hit.hitEntity()) : List.of();
        }
        return RayTargeting.find(caster, range, radius, true, entity -> canTarget(context, entity));
    }

    @Override
    public boolean tryApply(CastContext context, Entity target) {
        ServerPlayer caster = context.caster();
        double strength = context.values().power() * (context.has(PERK_BATTERING_RAM) ? 2.0 : 1.0);
        Vec3 pushDir = context.has(PERK_SHOCKWAVE_RING)
                ? target.getBoundingBox().getCenter().subtract(caster.getBoundingBox().getCenter())
                : caster.getLookAngle();
        Vec3 horizontal = new Vec3(pushDir.x, 0.0, pushDir.z);
        Vec3 dir = horizontal.lengthSqr() > 1.0E-4 ? horizontal.normalize() : new Vec3(0.0, 0.0, 1.0);
        double verticalLift = context.has(PERK_LAUNCH_UP) ? 0.65 : 0.28;

        if (target instanceof LivingEntity living) {
            if (ShieldHandler.tryDeflectRay(context.level(), caster, living, living.getBoundingBox().getCenter(), themeColor())) {
                return false;
            }
            double impactDamage = context.values().get(SpellStat.IMPACT_DAMAGE)
                    + (context.has(PERK_BATTERING_RAM) ? context.scaleDamage(BATTERING_RAM_DAMAGE) : 0.0);
            boolean damaged = false;
            if (impactDamage > 0.0) {
                damaged = SpellDamage.hurt(
                        context, caster, living, impactDamage, MagicDamageTypes.SPELL, themeColor(), SpellDamage.Options.NO_KNOCKBACK)
                        .applied();
            }
            boolean pushed = false;
            if (context.canControl(living)) {
                living.setDeltaMovement(dir.x * strength, Math.max(living.getDeltaMovement().y, verticalLift), dir.z * strength);
                living.hurtMarked = true;
                pushed = true;
                if (context.has(PERK_SLAM_IMPACT) && living.isAlive()) {
                    watchWallSlam(context, living, dir);
                }
            }
            return damaged || pushed;
        }

        // Non-living projectile or dropped item when Disperse is active.
        target.setDeltaMovement(dir.x * strength, Math.max(target.getDeltaMovement().y, 0.25), dir.z * strength);
        target.hurtMarked = true;
        return true;
    }

    private List<Entity> findRingTargets(CastContext context, double range) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        Vec3 eye = caster.getEyePosition();
        Vec3 center = caster.getBoundingBox().getCenter();
        double rangeSqr = range * range;
        List<Entity> result = new ArrayList<>();
        for (Entity candidate : level.getEntities(caster, new AABB(center, center).inflate(range), entity -> canTarget(context, entity))) {
            Vec3 targetCenter = candidate.getBoundingBox().getCenter();
            if (targetCenter.distanceToSqr(center) > rangeSqr) {
                continue;
            }
            if (level.clip(new ClipContext(eye, targetCenter, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)).getType() == HitResult.Type.MISS) {
                result.add(candidate);
            }
        }
        return result;
    }

    private void watchWallSlam(CastContext context, LivingEntity living, Vec3 dir) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        ServerTickTasks.repeat(level, 1, 1, SLAM_MONITOR_TICKS, () -> {
            if (!living.isAlive() || living.isRemoved() || caster.isRemoved()) {
                return false;
            }
            boolean hitWall = living.horizontalCollision
                    || !level.noCollision(living, living.getBoundingBox().move(dir.x * 0.35, 0.0, dir.z * 0.35));
            if (hitWall) {
                living.invulnerableTime = 0;
                SpellDamage.hurt(caster, caster, living, context.scaleDamage(SLAM_DAMAGE), MagicDamageTypes.SPELL, themeColor());
                if (living.isAlive()) {
                    living.addEffect(new MobEffectInstance(MagicEffects.STUNNED, SLAM_STUN_TICKS, 0, false, true), caster);
                }
                return false;
            }
            return living.getDeltaMovement().horizontalDistanceSqr() > 0.01;
        });
    }
}
