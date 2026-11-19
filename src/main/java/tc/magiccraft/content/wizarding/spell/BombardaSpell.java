package tc.magiccraft.content.wizarding.spell;

import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.ServerTickTasks;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.ProjectileSpell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

public final class BombardaSpell implements ProjectileSpell {
    public static final Identifier PERK_DEMOLISH = TcMagic.id("bombarda/demolish");
    public static final Identifier PERK_SHOCKWAVE = TcMagic.id("bombarda/shockwave");
    public static final Identifier PERK_SHRAPNEL = TcMagic.id("bombarda/shrapnel");
    public static final Identifier PERK_BLAST_JUMP = TcMagic.id("bombarda/blast_jump");
    public static final Identifier PERK_CLUSTER = TcMagic.id("bombarda/cluster");
    public static final Identifier PERK_IMPLOSION = TcMagic.id("bombarda/implosion");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_DEMOLISH,
            PERK_SHOCKWAVE,
            PERK_SHRAPNEL,
            PERK_BLAST_JUMP,
            PERK_CLUSTER,
            PERK_IMPLOSION);

    private static final double BASE_KNOCKBACK = 0.9;
    private static final double SHRAPNEL_RADIUS = 1.5;
    private static final double IMPLOSION_PULL_RADIUS = 5.0;
    private static final int IMPLOSION_DELAY_TICKS = 6;
    private static final int CLUSTER_DELAY_TICKS = 10;
    private static final int SHOCKWAVE_STUN_TICKS = 30;
    private static final float CREEPER_RESISTANCE_CEILING = 6.0F;

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(12.0)
                .range(24.0)
                .scaledPower(14.0)
                .radius(3.0)
                .proficiency(12)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.COMBAT, SpellTags.FIRE);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xFF4326;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public int trailColor() {
        return 0xFF4326;
    }

    @Override
    public double speed() {
        return 2.0;
    }

    @Override
    public void onHit(CastContext context, Entity target) {
        impact(context, target.getBoundingBox().getCenter());
    }

    @Override
    public void onHitBlock(CastContext context, BlockHitResult hit) {
        impact(context, hit.getLocation());
    }

    private void impact(CastContext context, Vec3 center) {
        if (context.has(PERK_IMPLOSION)) {
            pullBeforeImplosion(context, center);
            ServerTickTasks.schedule(context.level(), IMPLOSION_DELAY_TICKS,
                    () -> explode(context, center, 1.0, context.has(PERK_DEMOLISH)));
            return;
        }
        explode(context, center, 1.0, context.has(PERK_DEMOLISH));
        if (context.has(PERK_CLUSTER)) {
            ServerTickTasks.schedule(context.level(), CLUSTER_DELAY_TICKS, () -> {
                double offset = Math.max(1.2, context.values().radius() * 0.6);
                for (int i = 0; i < 3; i++) {
                    double angle = i * (Math.PI * 2.0 / 3.0);
                    Vec3 subCenter = center.add(Math.cos(angle) * offset, 0.0, Math.sin(angle) * offset);
                    explode(context, subCenter, 0.5, false);
                }
            });
        }
    }

    private static void pullBeforeImplosion(CastContext context, Vec3 center) {
        double radiusSqr = IMPLOSION_PULL_RADIUS * IMPLOSION_PULL_RADIUS;
        for (LivingEntity candidate : context.level().getEntitiesOfClass(
                LivingEntity.class,
                new AABB(center, center).inflate(IMPLOSION_PULL_RADIUS),
                entity -> entity != context.caster() && entity.isAlive()
                        && entity.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr
                        && context.canControl(entity))) {
            Vec3 pull = center.subtract(candidate.getBoundingBox().getCenter());
            if (pull.lengthSqr() > 1.0E-4) {
                Vec3 vel = pull.normalize().scale(Math.min(1.3, Math.max(0.45, pull.length() * 0.35)));
                candidate.setDeltaMovement(vel.x, Math.max(0.15, vel.y), vel.z);
                candidate.hurtMarked = true;
            }
        }
    }

    private void explode(CastContext context, Vec3 center, double damageScale, boolean breakBlocks) {
        ServerLevel level = context.level();
        double radius = context.values().radius();
        double radiusSqr = radius * radius;
        boolean shockwave = context.has(PERK_SHOCKWAVE);
        boolean shrapnel = context.has(PERK_SHRAPNEL);
        boolean blastJump = context.has(PERK_BLAST_JUMP);

        for (LivingEntity target : level.getEntitiesOfClass(
                LivingEntity.class,
                new AABB(center, center).inflate(radius),
                entity -> entity.isAlive() && entity.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr)) {
            if (target == context.caster()) {
                if (blastJump) {
                    pushFromCenter(target, center, BASE_KNOCKBACK * 1.4, 0.65);
                }
                continue;
            }
            double dist = target.getBoundingBox().getCenter().distanceTo(center);
            double damage = context.values().power() * damageScale * (shrapnel && dist <= SHRAPNEL_RADIUS ? 1.4 : 1.0);
            if (damageScale < 1.0) {
                target.invulnerableTime = 0;
            }
            SpellDamage.hurt(context, context.caster(), target, damage, MagicDamageTypes.SPELL, trailColor());
            if (target.isAlive() && context.canControl(target)) {
                pushFromCenter(target, center, BASE_KNOCKBACK * (shockwave ? 2.0 : 1.0), shockwave ? 0.38 : 0.25);
                if (shockwave) {
                    target.addEffect(new MobEffectInstance(MagicEffects.STUNNED, SHOCKWAVE_STUN_TICKS, 0, false, true), context.caster());
                }
            }
        }

        if (breakBlocks) {
            int r = (int) Math.ceil(radius);
            BlockPos origin = BlockPos.containing(center);
            var tool = WorldEdits.virtualPickaxe(level, 2, 0, false);
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (Vec3.atCenterOf(pos).distanceToSqr(center) > radiusSqr) {
                            continue;
                        }
                        BlockState state = level.getBlockState(pos);
                        if (!state.isAir() && state.getFluidState().isEmpty()
                                && state.getBlock().getExplosionResistance() <= CREEPER_RESISTANCE_CEILING) {
                            WorldEdits.breakBlock(context.caster(), pos, tool);
                        }
                    }
                }
            }
        }

        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);
    }

    private static void pushFromCenter(LivingEntity target, Vec3 center, double horizontalSpeed, double verticalBoost) {
        Vec3 diff = target.getBoundingBox().getCenter().subtract(center);
        Vec3 horizontal = new Vec3(diff.x, 0.0, diff.z);
        Vec3 dir = horizontal.lengthSqr() > 1.0E-4 ? horizontal.normalize() : new Vec3(0.0, 0.0, 1.0);
        target.setDeltaMovement(dir.x * horizontalSpeed, Math.max(target.getDeltaMovement().y, verticalBoost), dir.z * horizontalSpeed);
        target.hurtMarked = true;
    }
}
