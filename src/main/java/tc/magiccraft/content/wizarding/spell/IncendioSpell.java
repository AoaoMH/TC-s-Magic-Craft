package tc.magiccraft.content.wizarding.spell;

import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.ServerTickTasks;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.entity.SpellBolt;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.ProjectileSpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

@EventBusSubscriber(modid = TcMagic.MODID)
public final class IncendioSpell implements ProjectileSpell {
    public static final Identifier PERK_COMBUST = TcMagic.id("incendio/combust");
    public static final Identifier PERK_IGNITE_BLOCK = TcMagic.id("incendio/ignite_block");
    public static final Identifier PERK_SCORCH = TcMagic.id("incendio/scorch");
    public static final Identifier PERK_FIRE_TRAIL = TcMagic.id("incendio/fire_trail");
    public static final Identifier PERK_TRIPLE_FIREBALL = TcMagic.id("incendio/triple_fireball");
    public static final Identifier PERK_DETONATE = TcMagic.id("incendio/detonate");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_COMBUST,
            PERK_IGNITE_BLOCK,
            PERK_SCORCH,
            PERK_FIRE_TRAIL,
            PERK_TRIPLE_FIREBALL,
            PERK_DETONATE);

    private static final double COMBUST_RADIUS = 2.5;
    private static final double DETONATE_RADIUS = 3.0;
    private static final double SCORCH_BONUS = 1.20;
    private static final double TRIPLE_DAMAGE_SCALE = 0.60;
    private static final double TRIPLE_SPREAD_RADIANS = Math.toRadians(12.0);
    private static final int FIRE_TRAIL_TICKS = 60;

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getSource().getEntity() instanceof ServerPlayer caster
                && MagicDamageTypes.isSpellDamage(event.getSource())
                && event.getEntity().isOnFire()
                && TalentProgress.hasPerk(caster, WizardingSpells.INCENDIO, PERK_SCORCH)) {
            event.setAmount((float) (event.getAmount() * SCORCH_BONUS));
        }
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(4.0)
                .range(24.0)
                .duration(4.0)
                .scaledPower(8.0)
                .stat(SpellStat.PROJECTILE_SPEED, 2.0)
                .proficiency(10)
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
        return 0xFF6B2B;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public int trailColor() {
        return 0xFF6B2B;
    }

    @Override
    public double speed() {
        return 2.0;
    }

    @Override
    public void launch(CastContext context) {
        Vec3 forward = context.caster().getLookAngle();
        if (!context.has(PERK_TRIPLE_FIREBALL)) {
            SpellBolt.launch(context, forward);
            return;
        }
        SpellBolt.launch(context, forward);
        SpellBolt.launch(context, rotateHorizontal(forward, -TRIPLE_SPREAD_RADIANS));
        SpellBolt.launch(context, rotateHorizontal(forward, TRIPLE_SPREAD_RADIANS));
    }

    @Override
    public void onHit(CastContext context, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            return;
        }
        boolean wasBurning = living.isOnFire() || living.getRemainingFireTicks() > 0;
        double baseDamage = context.values().power() * (context.has(PERK_TRIPLE_FIREBALL) ? TRIPLE_DAMAGE_SCALE : 1.0);
        if (context.has(PERK_DETONATE) && wasBurning) {
            detonate(context, living);
        } else {
            SpellDamage.hurt(context, context.caster(), living, baseDamage, MagicDamageTypes.SPELL_FIRE, trailColor());
            if (!living.fireImmune() && context.canDamage(living)) {
                living.igniteForTicks(Math.max(1, context.values().durationTicks()));
            }
        }
        if (context.has(PERK_COMBUST)) {
            combustNearby(context, living.getBoundingBox().getCenter(), living);
        }
        context.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7F, 1.0F);
        context.level().sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(0.5), target.getZ(), 12, 0.3, 0.3, 0.3, 0.05);
    }

    @Override
    public void onHitBlock(CastContext context, BlockHitResult hit) {
        if (!context.has(PERK_IGNITE_BLOCK)) {
            return;
        }
        ServerLevel level = context.level();
        ServerPlayer caster = context.caster();
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TntBlock) {
            WorldEdits.igniteTnt(caster, pos, hit.getDirection());
            return;
        }
        if (CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state)) {
            WorldEdits.placeBlock(caster, pos, state.setValue(BlockStateProperties.LIT, true), hit.getDirection());
            return;
        }
        BlockPos firePos = pos.relative(hit.getDirection());
        if (level.getBlockState(firePos).isAir() && BaseFireBlock.canBePlacedAt(level, firePos, hit.getDirection())) {
            WorldEdits.placeBlock(caster, firePos, BaseFireBlock.getState(level, firePos), hit.getDirection());
        }
    }

    @Override
    public void onFlightTick(CastContext context, Vec3 from, Vec3 to) {
        if (!context.has(PERK_FIRE_TRAIL)) {
            return;
        }
        ServerLevel level = context.level();
        ServerPlayer caster = context.caster();
        double dist = from.distanceTo(to);
        int steps = Math.max(1, (int) Math.ceil(dist / 0.8));
        for (int i = 0; i <= steps; i++) {
            Vec3 point = from.lerp(to, (double) i / steps);
            placeTemporaryFireBelow(level, caster, BlockPos.containing(point));
        }
    }

    private static void placeTemporaryFireBelow(ServerLevel level, ServerPlayer caster, BlockPos start) {
        for (int dy = 0; dy <= 4; dy++) {
            BlockPos pos = start.below(dy);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                BlockPos firePos = pos.above();
                if (level.getBlockState(firePos).isAir() && BaseFireBlock.canBePlacedAt(level, firePos, Direction.UP)) {
                    if (WorldEdits.placeBlock(caster, firePos, BaseFireBlock.getState(level, firePos), Direction.UP)) {
                        ServerTickTasks.schedule(level, FIRE_TRAIL_TICKS, () -> {
                            if (level.getBlockState(firePos).is(Blocks.FIRE)) {
                                level.removeBlock(firePos, false);
                            }
                        });
                    }
                }
                return;
            }
        }
    }

    private void detonate(CastContext context, LivingEntity burningTarget) {
        Vec3 center = burningTarget.getBoundingBox().getCenter();
        double blastDamage = context.values().power() * 1.5;
        double radiusSqr = DETONATE_RADIUS * DETONATE_RADIUS;
        for (LivingEntity candidate : context.level().getEntitiesOfClass(
                LivingEntity.class,
                new AABB(center, center).inflate(DETONATE_RADIUS),
                entity -> entity.isAlive() && entity.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr)) {
            if (context.canDamage(candidate)) {
                SpellDamage.hurt(context, context.caster(), candidate, blastDamage, MagicDamageTypes.SPELL_FIRE, trailColor());
            }
        }
        burningTarget.clearFire();
        context.level().playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
        context.level().sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 3, 0.3, 0.3, 0.3, 0.0);
    }

    private static void combustNearby(CastContext context, Vec3 center, Entity excluded) {
        int burnTicks = Math.max(1, context.values().durationTicks());
        double radiusSqr = COMBUST_RADIUS * COMBUST_RADIUS;
        for (LivingEntity candidate : context.level().getEntitiesOfClass(
                LivingEntity.class,
                new AABB(center, center).inflate(COMBUST_RADIUS),
                entity -> entity.isAlive() && !entity.fireImmune()
                        && entity != excluded
                        && entity.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr
                        && context.canDamage(entity))) {
            candidate.igniteForTicks(burnTicks);
        }
    }

    private static Vec3 rotateHorizontal(Vec3 vec, double yawRadians) {
        double cos = Math.cos(yawRadians);
        double sin = Math.sin(yawRadians);
        return new Vec3(vec.x * cos - vec.z * sin, vec.y, vec.x * sin + vec.z * cos);
    }
}
