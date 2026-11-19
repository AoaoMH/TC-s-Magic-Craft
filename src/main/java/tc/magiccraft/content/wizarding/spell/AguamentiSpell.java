package tc.magiccraft.content.wizarding.spell;

import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.RayTargeting;
import tc.magiccraft.core.cast.ServerTickTasks;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

public final class AguamentiSpell implements RaySpell {
    public static final Identifier PERK_WATER_JET = TcMagic.id("aguamenti/water_jet");
    public static final Identifier PERK_IRRIGATE = TcMagic.id("aguamenti/irrigate");
    public static final Identifier PERK_FIRE_BRIGADE = TcMagic.id("aguamenti/fire_brigade");
    public static final Identifier PERK_SIPHON = TcMagic.id("aguamenti/siphon");
    public static final Identifier PERK_NETHER_WATER = TcMagic.id("aguamenti/nether_water");
    public static final Identifier PERK_RAINMAKER = TcMagic.id("aguamenti/rainmaker");
    public static final Identifier PERK_WATER_PRISON = TcMagic.id("aguamenti/water_prison");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_WATER_JET,
            PERK_IRRIGATE,
            PERK_FIRE_BRIGADE,
            PERK_SIPHON,
            PERK_NETHER_WATER,
            PERK_RAINMAKER,
            PERK_WATER_PRISON);

    private static final int FIRE_RESISTANCE_TICKS = 100;
    private static final int WATER_PRISON_TICKS = 60;
    private static final double WATER_JET_PUSH = 1.1;
    private static final double WATER_BOLT_PUSH = 0.7;
    private static final double WATER_JET_RADIUS = 1.0;
    private static final double RAINMAKER_COOLDOWN_SECONDS = 600.0;

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(4.0)
                .range(10.0)
                .scaledPower(5.0)
                .radius(3.0)
                .stat(SpellStat.WET_RADIUS, 4.0)
                .proficiency(5)
                .build();
    }

    @Override
    public Target target() {
        return Target.ENTITY_OR_BLOCK;
    }

    @Override
    public boolean canTarget(Entity entity) {
        return entity instanceof LivingEntity;
    }

    @Override
    public boolean canTarget(CastContext context, Entity entity) {
        return entity != context.caster()
                && entity instanceof LivingEntity
                && (context.canDamage(entity) || entity.isOnFire());
    }

    @Override
    public ClipContext.Fluid fluidClip(CastContext context) {
        return context.has(PERK_SIPHON) ? ClipContext.Fluid.SOURCE_ONLY : ClipContext.Fluid.NONE;
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.ENVIRONMENT, SpellTags.WATER);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x4FC3FF;
    }

    @Override
    public int beamColor() {
        return 0x4FC3FF;
    }

    @Override
    public boolean tryApply(CastContext context, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            return false;
        }
        if (context.has(PERK_WATER_JET)) {
            return castWaterJet(context, context.values().range(), living.blockPosition());
        }
        ServerPlayer caster = context.caster();
        Vec3 look = caster.getLookAngle();
        living.clearFire();
        if (context.canControl(living)) {
            living.push(look.x * WATER_BOLT_PUSH, 0.25, look.z * WATER_BOLT_PUSH);
            living.hurtMarked = true;
        }
        if (context.canDamage(living)) {
            SpellDamage.hurt(context, caster, living, context.values().power(), MagicDamageTypes.SPELL, beamColor(), SpellDamage.Options.NO_KNOCKBACK);
        }
        if (context.has(PERK_WATER_PRISON)) {
            applyWaterPrison(context, living);
        }
        context.level().playSound(null, living.getX(), living.getY(), living.getZ(),
                SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.85F, 1.15F);
        return true;
    }

    @Override
    public boolean applyBlock(CastContext context, BlockHitResult hit) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        BlockPos hitPos = hit.getBlockPos();
        BlockState hitState = level.getBlockState(hitPos);
        if (context.has(PERK_SIPHON) && trySiphon(caster, hit, hitState)) {
            level.playSound(null, hitPos.getX() + 0.5, hitPos.getY() + 0.5, hitPos.getZ() + 0.5,
                    SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.85F, 1.1F);
            return true;
        }
        if (context.has(PERK_WATER_JET)) {
            double blockDist = hit.getLocation().distanceTo(caster.getEyePosition());
            return castWaterJet(context, blockDist, hitPos);
        }

        boolean changed = false;
        BlockPos effectCenter = hitPos;
        if (hitState.is(Blocks.CAULDRON)
                || (hitState.is(Blocks.WATER_CAULDRON) && hitState.getValue(LayeredCauldronBlock.LEVEL) < LayeredCauldronBlock.MAX_FILL_LEVEL)) {
            BlockState fullCauldron = Blocks.WATER_CAULDRON.defaultBlockState()
                    .setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL);
            changed = WorldEdits.placeBlock(caster, hitPos, fullCauldron, hit.getDirection());
        } else if (hitState.getBlock() instanceof FarmlandBlock) {
            if (hitState.getValue(FarmlandBlock.MOISTURE) < FarmlandBlock.MAX_MOISTURE) {
                changed = WorldEdits.placeBlock(caster, hitPos, hitState.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), hit.getDirection());
            } else {
                changed = WorldEdits.canModify(caster, hitPos);
            }
        } else {
            BlockPos placePos = hitState.canBeReplaced(Fluids.WATER) ? hitPos : hitPos.relative(hit.getDirection());
            effectCenter = placePos;
            boolean evaporates = level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, placePos);
            if (evaporates && !context.has(PERK_NETHER_WATER)) {
                level.playSound(null, placePos.getX() + 0.5, placePos.getY() + 0.5, placePos.getZ() + 0.5,
                        SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8F, 1.2F);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, placePos.getX() + 0.5, placePos.getY() + 0.5, placePos.getZ() + 0.5,
                        8, 0.25, 0.25, 0.25, 0.02);
                changed = true;
            } else {
                BlockState placeState = level.getBlockState(placePos);
                if (placeState.canBeReplaced(Fluids.WATER)) {
                    changed = WorldEdits.placeBlock(caster, placePos, Blocks.WATER.defaultBlockState(), hit.getDirection());
                } else if (placeState.getBlock() instanceof SimpleWaterloggedBlock
                        && placeState.hasProperty(BlockStateProperties.WATERLOGGED)
                        && !placeState.getValue(BlockStateProperties.WATERLOGGED)) {
                    changed = WorldEdits.placeBlock(caster, placePos, placeState.setValue(BlockStateProperties.WATERLOGGED, true), hit.getDirection());
                }
            }
        }

        boolean extinguished = extinguishArea(context, effectCenter, context.values().radius());
        int wetRadius = Math.max(1, (int) Math.round(context.values().get(SpellStat.WET_RADIUS)));
        boolean wetted = wetAndIrrigateArea(caster, level, hitPos, wetRadius, context.has(PERK_IRRIGATE));
        if (wetted) {
            changed = true;
        }
        if (context.has(PERK_FIRE_BRIGADE)) {
            applyFireBrigade(caster, level, effectCenter, context.values().radius());
            changed = true;
        }
        if (!changed && !extinguished) {
            return false;
        }
        level.playSound(null, effectCenter.getX() + 0.5, effectCenter.getY() + 0.5, effectCenter.getZ() + 0.5,
                SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.8F, 1.15F);
        level.sendParticles(ParticleTypes.SPLASH, effectCenter.getX() + 0.5, effectCenter.getY() + 0.5, effectCenter.getZ() + 0.5,
                14, 0.35, 0.35, 0.35, 0.08);
        return true;
    }

    @Override
    public boolean applyMiss(CastContext context) {
        double range = context.values().range();
        if (context.has(PERK_WATER_JET)) {
            BlockPos endPos = BlockPos.containing(context.caster().getEyePosition().add(context.caster().getLookAngle().scale(range)));
            return castWaterJet(context, range, endPos);
        }
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        if (context.has(PERK_RAINMAKER) && caster.getLookAngle().y > 0.35 && level.canSeeSky(caster.blockPosition())) {
            level.getServer().setWeatherParameters(0, ServerLevel.RAIN_DURATION.sample(level.getRandom()), true, false);
            SpellCasting.overrideCurrentCastCooldownSeconds(RAINMAKER_COOLDOWN_SECONDS);
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.5F, 1.4F);
            return true;
        }
        return false;
    }

    private boolean castWaterJet(CastContext context, double maxDistance, BlockPos impactPos) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        Vec3 look = caster.getLookAngle();
        double jetDamage = context.values().power() * 1.5;
        boolean waterPrison = context.has(PERK_WATER_PRISON);
        for (Entity entity : RayTargeting.find(caster, maxDistance, WATER_JET_RADIUS, true, e -> e != caster && e.isAlive())) {
            if (ShieldHandler.tryDeflectRay(level, caster, entity, entity.getBoundingBox().getCenter(), beamColor())) {
                continue;
            }
            entity.clearFire();
            if (entity instanceof LivingEntity living) {
                if (context.canControl(living)) {
                    living.push(look.x * WATER_JET_PUSH, 0.25, look.z * WATER_JET_PUSH);
                    living.hurtMarked = true;
                }
                if (context.canDamage(living)) {
                    SpellDamage.hurt(context, caster, living, jetDamage, MagicDamageTypes.SPELL, beamColor(), SpellDamage.Options.NO_KNOCKBACK);
                }
                if (waterPrison) {
                    applyWaterPrison(context, living);
                }
            }
        }
        extinguishArea(context, impactPos, context.values().radius());
        if (context.has(PERK_FIRE_BRIGADE)) {
            applyFireBrigade(caster, level, impactPos, context.values().radius());
        }
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.85F, 1.15F);
        return true;
    }

    private static void applyWaterPrison(CastContext context, LivingEntity living) {
        ServerPlayer caster = context.caster();
        if (!living.canBreatheUnderwater() && context.canControl(living)) {
            living.setDeltaMovement(0.0, Math.min(0.0, living.getDeltaMovement().y), 0.0);
            living.hurtMarked = true;
            living.addEffect(new MobEffectInstance(MagicEffects.ROOTED, WATER_PRISON_TICKS, 0, false, true), caster);
            ServerTickTasks.repeat(context.level(), 5, 10, 6, () -> {
                if (!living.isAlive() || !living.hasEffect(MagicEffects.ROOTED)) {
                    return false;
                }
                context.level().sendParticles(ParticleTypes.BUBBLE, living.getX(), living.getY(0.5), living.getZ(),
                        8, 0.4, 0.5, 0.4, 0.02);
                return true;
            });
        }
    }

    private static boolean trySiphon(ServerPlayer caster, BlockHitResult hit, BlockState hitState) {
        BlockPos pos = hit.getBlockPos();
        if (hitState.getBlock() instanceof SimpleWaterloggedBlock
                && hitState.hasProperty(BlockStateProperties.WATERLOGGED)
                && hitState.getValue(BlockStateProperties.WATERLOGGED)) {
            return WorldEdits.placeBlock(caster, pos, hitState.setValue(BlockStateProperties.WATERLOGGED, false), hit.getDirection());
        }
        if (hitState.getBlock() instanceof LiquidBlock && hitState.getFluidState().isSource()) {
            return WorldEdits.placeBlock(caster, pos, Blocks.AIR.defaultBlockState(), hit.getDirection());
        }
        return false;
    }

    private static boolean extinguishArea(CastContext context, BlockPos center, double radius) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        int r = Math.max(1, (int) Math.ceil(radius));
        double rSqr = radius * radius;
        boolean any = false;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSqr) {
                        continue;
                    }
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (WorldEdits.extinguishFire(caster, pos)) {
                        any = true;
                    }
                }
            }
        }
        Vec3 vecCenter = Vec3.atCenterOf(center);
        for (Entity entity : level.getEntitiesOfClass(Entity.class, new AABB(vecCenter, vecCenter).inflate(radius),
                e -> e.isAlive() && e.isOnFire() && distanceSqrToBox(vecCenter, e.getBoundingBox()) <= rSqr)) {
            entity.clearFire();
            any = true;
        }
        return any;
    }

    private static double distanceSqrToBox(Vec3 point, AABB box) {
        double dx = Math.max(0.0, Math.max(box.minX - point.x, point.x - box.maxX));
        double dy = Math.max(0.0, Math.max(box.minY - point.y, point.y - box.maxY));
        double dz = Math.max(0.0, Math.max(box.minZ - point.z, point.z - box.maxZ));
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean wetAndIrrigateArea(
            ServerPlayer caster,
            ServerLevel level,
            BlockPos center,
            int radius,
            boolean growCrops) {
        boolean any = false;
        int rSqr = radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > rSqr) {
                        continue;
                    }
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof FarmlandBlock && state.getValue(FarmlandBlock.MOISTURE) < FarmlandBlock.MAX_MOISTURE) {
                        any |= WorldEdits.placeBlock(caster, pos, state.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE));
                    } else if (growCrops && state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)) {
                        any |= WorldEdits.placeBlock(caster, pos, crop.getStateForAge(crop.getAge(state) + 1));
                    }
                }
            }
        }
        return any;
    }

    private static void applyFireBrigade(ServerPlayer caster, ServerLevel level, BlockPos center, double radius) {
        Vec3 vecCenter = Vec3.atCenterOf(center);
        double rSqr = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && player.getBoundingBox().getCenter().distanceToSqr(vecCenter) <= rSqr) {
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, FIRE_RESISTANCE_TICKS, 0, false, true), caster);
            }
        }
    }
}
