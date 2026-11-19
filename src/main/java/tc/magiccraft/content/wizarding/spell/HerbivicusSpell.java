package tc.magiccraft.content.wizarding.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.KelpPlantBlock;
import net.minecraft.world.level.block.NyliumBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.ServerTickTasks;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

@EventBusSubscriber(modid = TcMagic.MODID)
public final class HerbivicusSpell implements RaySpell {
    public static final Identifier PERK_HARVEST = TcMagic.id("herbivicus/harvest");
    public static final Identifier PERK_LUSH = TcMagic.id("herbivicus/lush");
    public static final Identifier PERK_ENTANGLE = TcMagic.id("herbivicus/entangle");
    public static final Identifier PERK_FERTILE_SOIL = TcMagic.id("herbivicus/fertile_soil");
    public static final Identifier PERK_THORNS = TcMagic.id("herbivicus/thorns");
    public static final Identifier PERK_VITALITY = TcMagic.id("herbivicus/vitality");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_HARVEST,
            PERK_LUSH,
            PERK_ENTANGLE,
            PERK_FERTILE_SOIL,
            PERK_THORNS,
            PERK_VITALITY);

    private static final int ENTANGLE_TICKS = 60;
    private static final int FERTILE_SOIL_TICKS = 6000;
    private static final int THORNS_SECONDS = 5;
    private static final double THORNS_DAMAGE = 2.0;
    private static final int VITALITY_REGEN_TICKS = 120;

    private static final Map<GlobalPos, Long> FERTILE_FARMLAND = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> DOUBLE_GROWTH_ACTIVE = ThreadLocal.withInitial(() -> false);

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(8.0)
                .range(8.0)
                .power(2.0, SpellStat.Format.COUNT)
                .radius(3.0)
                .proficiency(8)
                .build();
    }

    @Override
    public Target target() {
        return Target.BLOCK;
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.ENVIRONMENT, SpellTags.NATURE);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x6BE86B;
    }

    @Override
    public int beamColor() {
        return 0x6BE86B;
    }

    @Override
    public boolean applyBlock(CastContext context, BlockHitResult hit) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        BlockPos center = hit.getBlockPos();
        double radius = context.values().radius();
        int attempts = Math.max(1, (int) Math.round(context.values().power()));
        int r = Math.max(1, (int) Math.ceil(radius));
        double rSqr = radius * radius;

        boolean anyEffect = false;
        List<BlockPos> lushCandidates = new ArrayList<>();
        List<BlockPos> fertileCandidates = new ArrayList<>();
        ItemStack hoeTool = new ItemStack(Items.IRON_HOE);

        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSqr) {
                        continue;
                    }
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!WorldEdits.canModify(caster, pos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (context.has(PERK_FERTILE_SOIL) && state.getBlock() instanceof FarmlandBlock) {
                        fertileCandidates.add(pos.immutable());
                    }
                    if (context.has(PERK_HARVEST) && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
                        if (WorldEdits.breakBlock(caster, pos, hoeTool)) {
                            WorldEdits.placeBlock(caster, pos, crop.getStateForAge(0));
                            anyEffect = true;
                            continue;
                        }
                    }
                    if (isBaseGrowable(state) && state.getBlock() instanceof BonemealableBlock) {
                        for (int i = 0; i < attempts; i++) {
                            if (BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), level, pos, caster)) {
                                anyEffect = true;
                            }
                        }
                    } else if (context.has(PERK_LUSH) && isLushTarget(state)) {
                        lushCandidates.add(pos.immutable());
                    }
                }
            }
        }

        if (context.has(PERK_LUSH)) {
            for (BlockPos pos : lushCandidates) {
                if (applyLushGrowth(caster, level, pos, attempts)) {
                    anyEffect = true;
                }
            }
        }

        if (context.has(PERK_FERTILE_SOIL) && !fertileCandidates.isEmpty()) {
            long expiresAt = level.getGameTime() + FERTILE_SOIL_TICKS;
            for (BlockPos pos : fertileCandidates) {
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof FarmlandBlock && state.getValue(FarmlandBlock.MOISTURE) < FarmlandBlock.MAX_MOISTURE) {
                    WorldEdits.placeBlock(caster, pos, state.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE));
                }
                FERTILE_FARMLAND.put(GlobalPos.of(level.dimension(), pos), expiresAt);
            }
            ServerTickTasks.repeat(level, 20, 20, FERTILE_SOIL_TICKS / 20, () -> {
                long now = level.getGameTime();
                boolean stillAny = false;
                for (BlockPos pos : fertileCandidates) {
                    GlobalPos key = GlobalPos.of(level.dimension(), pos);
                    Long until = FERTILE_FARMLAND.get(key);
                    if (until == null || now >= until) {
                        FERTILE_FARMLAND.remove(key);
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof FarmlandBlock) {
                        if (state.getValue(FarmlandBlock.MOISTURE) < FarmlandBlock.MAX_MOISTURE) {
                            level.setBlock(pos, state.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), 2);
                        }
                        stillAny = true;
                    } else {
                        FERTILE_FARMLAND.remove(key);
                    }
                }
                return stillAny;
            });
            anyEffect = true;
        }

        Vec3 vecCenter = Vec3.atCenterOf(center);
        if (context.has(PERK_ENTANGLE)) {
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(vecCenter, vecCenter).inflate(radius),
                    e -> e.isAlive() && e.getBoundingBox().getCenter().distanceToSqr(vecCenter) <= rSqr && context.canControl(e))) {
                living.setDeltaMovement(0.0, Math.min(0.0, living.getDeltaMovement().y), 0.0);
                living.hurtMarked = true;
                living.addEffect(new MobEffectInstance(MagicEffects.ROOTED, ENTANGLE_TICKS, 0, false, true), caster);
                anyEffect = true;
            }
        }

        if (context.has(PERK_THORNS)) {
            ServerTickTasks.repeat(level, 1, 20, THORNS_SECONDS, () -> {
                if (caster.isRemoved()) {
                    return false;
                }
                for (LivingEntity hostile : level.getEntitiesOfClass(LivingEntity.class, new AABB(vecCenter, vecCenter).inflate(radius),
                        e -> e.isAlive() && e instanceof Enemy && context.canDamage(e)
                                && e.getBoundingBox().getCenter().distanceToSqr(vecCenter) <= rSqr)) {
                    SpellDamage.hurt(context, caster, hostile, context.scaleDamage(THORNS_DAMAGE),
                            MagicDamageTypes.SPELL, beamColor(), SpellDamage.Options.NO_KNOCKBACK);
                }
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, vecCenter.x, vecCenter.y + 0.5, vecCenter.z,
                        8, radius * 0.4, 0.3, radius * 0.4, 0.02);
                return true;
            });
            anyEffect = true;
        }

        if (context.has(PERK_VITALITY)) {
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(vecCenter, vecCenter).inflate(radius),
                    e -> e.isAlive() && (e instanceof Player || e instanceof Animal)
                            && e.getBoundingBox().getCenter().distanceToSqr(vecCenter) <= rSqr)) {
                living.addEffect(new MobEffectInstance(MobEffects.REGENERATION, VITALITY_REGEN_TICKS, 1, false, true), caster);
                if (living instanceof Animal animal && animal.isBaby()) {
                    animal.setAge(0);
                }
                anyEffect = true;
            }
        }

        if (!anyEffect) {
            return false;
        }
        level.playSound(null, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                SoundEvents.BONE_MEAL_USE, SoundSource.PLAYERS, 0.9F, 1.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, vecCenter.x, vecCenter.y + 0.8, vecCenter.z,
                12, radius * 0.35, 0.3, radius * 0.35, 0.04);
        return true;
    }

    private static boolean isBaseGrowable(BlockState state) {
        var block = state.getBlock();
        return !(block instanceof GrassBlock)
                && !(block instanceof NyliumBlock)
                && !state.is(Blocks.MOSS_BLOCK)
                && !(block instanceof SugarCaneBlock)
                && !(block instanceof CactusBlock)
                && !(block instanceof BambooStalkBlock)
                && !(block instanceof BambooSaplingBlock)
                && !(block instanceof KelpBlock)
                && !(block instanceof KelpPlantBlock)
                && !(block instanceof VineBlock);
    }

    private static boolean isLushTarget(BlockState state) {
        var block = state.getBlock();
        return block instanceof GrassBlock
                || block instanceof SugarCaneBlock
                || block instanceof CactusBlock
                || block instanceof BambooStalkBlock
                || block instanceof BambooSaplingBlock
                || block instanceof KelpBlock
                || block instanceof KelpPlantBlock
                || block instanceof VineBlock;
    }

    private static boolean applyLushGrowth(ServerPlayer caster, ServerLevel level, BlockPos pos, int attempts) {
        BlockState state = level.getBlockState(pos);
        var block = state.getBlock();
        if (block instanceof GrassBlock) {
            boolean grew = false;
            for (int i = 0; i < attempts; i++) {
                if (BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), level, pos, caster)) {
                    grew = true;
                }
            }
            return grew;
        }
        if (block instanceof SugarCaneBlock) {
            return growColumnUp(caster, level, pos, Blocks.SUGAR_CANE, Blocks.SUGAR_CANE.defaultBlockState());
        }
        if (block instanceof CactusBlock) {
            return growColumnUp(caster, level, pos, Blocks.CACTUS, Blocks.CACTUS.defaultBlockState());
        }
        if (block instanceof BambooSaplingBlock || block instanceof BambooStalkBlock) {
            return growBamboo(caster, level, pos);
        }
        if (block instanceof KelpBlock || block instanceof KelpPlantBlock) {
            return growKelp(caster, level, pos);
        }
        if (block instanceof VineBlock) {
            BlockPos below = pos.below();
            if (level.getBlockState(below).isAir() && WorldEdits.canModify(caster, below)) {
                return WorldEdits.placeBlock(caster, below, state.setValue(VineBlock.UP, false), Direction.DOWN);
            }
        }
        return false;
    }

    private static boolean growColumnUp(ServerPlayer caster, ServerLevel level, BlockPos start, net.minecraft.world.level.block.Block columnBlock, BlockState placedState) {
        BlockPos top = start;
        while (level.getBlockState(top.above()).is(columnBlock)) {
            top = top.above();
        }
        BlockPos above = top.above();
        if (level.getBlockState(above).isAir() && WorldEdits.canModify(caster, above)) {
            return WorldEdits.placeBlock(caster, above, placedState, Direction.UP);
        }
        return false;
    }

    private static boolean growBamboo(ServerPlayer caster, ServerLevel level, BlockPos pos) {
        BlockPos top = pos;
        while (level.getBlockState(top.above()).is(Blocks.BAMBOO) || level.getBlockState(top.above()).is(Blocks.BAMBOO_SAPLING)) {
            top = top.above();
        }
        BlockPos above = top.above();
        if (!level.getBlockState(above).isAir() || !WorldEdits.canModify(caster, above)) {
            return false;
        }
        if (level.getBlockState(top).is(Blocks.BAMBOO_SAPLING)) {
            WorldEdits.placeBlock(caster, top, Blocks.BAMBOO.defaultBlockState());
        }
        return WorldEdits.placeBlock(caster, above, Blocks.BAMBOO.defaultBlockState(), Direction.UP);
    }

    private static boolean growKelp(ServerPlayer caster, ServerLevel level, BlockPos pos) {
        BlockPos top = pos;
        while (level.getBlockState(top.above()).is(Blocks.KELP) || level.getBlockState(top.above()).is(Blocks.KELP_PLANT)) {
            top = top.above();
        }
        BlockPos above = top.above();
        if (level.getFluidState(above).is(FluidTags.WATER) && level.getBlockState(above).is(Blocks.WATER)
                && WorldEdits.canModify(caster, above)) {
            return WorldEdits.placeBlock(caster, above, Blocks.KELP.defaultBlockState(), Direction.UP);
        }
        return false;
    }

    public static boolean isFertileFarmland(ServerLevel level, BlockPos pos) {
        Long until = FERTILE_FARMLAND.get(GlobalPos.of(level.dimension(), pos));
        if (until == null) {
            return false;
        }
        if (level.getGameTime() >= until) {
            FERTILE_FARMLAND.remove(GlobalPos.of(level.dimension(), pos));
            return false;
        }
        return true;
    }

    @SubscribeEvent
    static void onFarmlandTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getLevel() instanceof ServerLevel level && isFertileFarmland(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onCropGrowPost(CropGrowEvent.Post event) {
        if (DOUBLE_GROWTH_ACTIVE.get() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        if (!isFertileFarmland(level, pos.below())) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)) {
            DOUBLE_GROWTH_ACTIVE.set(true);
            try {
                level.setBlock(pos, crop.getStateForAge(crop.getAge(state) + 1), 2);
            } finally {
                DOUBLE_GROWTH_ACTIVE.remove();
            }
        }
    }
}
