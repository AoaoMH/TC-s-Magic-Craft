package tc.magiccraft.content.wizarding.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.ItemAbilities;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.core.block.SpellHarvestable;

/** Three-stage hostile-biting plant whose leaves can be sheared or cut with Diffindo. */
public class VenomousTentaculaBlock extends VegetationBlock implements BonemealableBlock, SpellHarvestable {
    public static final MapCodec<VenomousTentaculaBlock> CODEC = simpleCodec(VenomousTentaculaBlock::new);
    public static final int MAX_AGE = 2;
    public static final IntegerProperty AGE = BlockStateProperties.AGE_2;
    public static final int BITE_INTERVAL_TICKS = 40;
    public static final double BITE_RADIUS = 2.5;
    public static final float BITE_DAMAGE = 3.0F;
    public static final int BITE_POISON_TICKS = 80;
    public static final int CONTACT_POISON_TICKS = 60;

    private static final VoxelShape[] SHAPES = Block.boxes(MAX_AGE, age -> Block.column(12.0, 0.0, 7 + age * 4));

    public VenomousTentaculaBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected MapCodec<? extends VenomousTentaculaBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.MOSS_BLOCK);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AGE)];
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getValue(AGE) == MAX_AGE && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, BITE_INTERVAL_TICKS);
        }
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < MAX_AGE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < MAX_AGE
                && level.getRawBrightness(pos.above(), 0) >= 9
                && CommonHooks.canCropGrow(level, pos, state, random.nextInt(5) == 0)) {
            setAge(level, pos, state, age + 1);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(AGE) != MAX_AGE) {
            return;
        }
        biteNearestHostile(level, pos);
        level.scheduleTick(pos, this, BITE_INTERVAL_TICKS);
    }

    @Override
    protected void entityInside(
            BlockState state,
            Level level,
            BlockPos pos,
            Entity entity,
            InsideBlockEffectApplier effectApplier,
            boolean isPrecise) {
        if (!level.isClientSide() && entity instanceof LivingEntity living && !living.isSpectator()) {
            living.addEffect(new MobEffectInstance(MobEffects.POISON, CONTACT_POISON_TICKS, 0, false, true));
        }
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack itemStack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult) {
        int age = state.getValue(AGE);
        if (age < MAX_AGE && itemStack.is(Items.BONE_MEAL)) {
            return InteractionResult.PASS;
        }
        if (itemStack.is(Items.SHEARS) || itemStack.canPerformAction(ItemAbilities.SHEARS_HARVEST)) {
            if (age < MAX_AGE) {
                return InteractionResult.PASS;
            }
            if (level instanceof ServerLevel serverLevel) {
                harvestLeaves(serverLevel, pos, state, null, false);
                itemStack.hurtAndBreak(1, player, hand.asEquipmentSlot());
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(itemStack, state, level, pos, player, hand, hitResult);
    }

    @Override
    public boolean harvestBySpell(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            ServerPlayer caster,
            boolean directToInventory) {
        if (state.getValue(AGE) < MAX_AGE) {
            return false;
        }
        harvestLeaves(level, pos, state, caster, directToInventory);
        return true;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(WizardingItems.TENTACULA_SEEDS.get());
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return state.getValue(AGE) < MAX_AGE;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        setAge(level, pos, state, Math.min(MAX_AGE, state.getValue(AGE) + 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    private void setAge(ServerLevel level, BlockPos pos, BlockState state, int newAge) {
        BlockState next = state.setValue(AGE, newAge);
        level.setBlock(pos, next, 2);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(next));
        if (newAge == MAX_AGE && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, BITE_INTERVAL_TICKS);
        }
    }

    private static void biteNearestHostile(ServerLevel level, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        double rSqr = BITE_RADIUS * BITE_RADIUS;
        LivingEntity nearest = null;
        double bestDistSqr = rSqr;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(BITE_RADIUS))) {
            if (!(candidate instanceof Enemy) || !candidate.isAlive() || candidate.isSpectator()) {
                continue;
            }
            double distSqr = candidate.getBoundingBox().getCenter().distanceToSqr(center);
            if (distSqr <= bestDistSqr) {
                bestDistSqr = distSqr;
                nearest = candidate;
            }
        }
        if (nearest == null) {
            return;
        }
        nearest.hurtServer(level, level.damageSources().generic(), BITE_DAMAGE);
        nearest.addEffect(new MobEffectInstance(MobEffects.POISON, BITE_POISON_TICKS, 1, false, true));
        level.playSound(null, pos, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.BLOCKS, 0.65F, 1.35F);
        Vec3 targetCenter = nearest.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.SNEEZE, targetCenter.x, targetCenter.y, targetCenter.z, 6, 0.2, 0.2, 0.2, 0.02);
    }

    private static void harvestLeaves(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            ServerPlayer caster,
            boolean directToInventory) {
        int count = 1 + level.getRandom().nextInt(2);
        ItemStack drop = new ItemStack(WizardingItems.TENTACULA_LEAF.get(), count);
        if (directToInventory && caster != null) {
            caster.getInventory().placeItemBackInInventory(drop);
        } else {
            Block.popResource(level, pos, drop);
        }
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.9F, 1.1F);
        BlockState reset = state.setValue(AGE, 1);
        level.setBlock(pos, reset, 2);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(caster, reset));
    }
}
