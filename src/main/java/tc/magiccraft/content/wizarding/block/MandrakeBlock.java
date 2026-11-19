package tc.magiccraft.content.wizarding.block;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.core.MagicTags;

/** Four-stage crop that emits a non-lethal disorienting scream when harvested mature. */
public class MandrakeBlock extends CropBlock {
    public static final MapCodec<MandrakeBlock> CODEC = simpleCodec(MandrakeBlock::new);
    public static final int MAX_AGE = 3;
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    public static final BooleanProperty WILD = BooleanProperty.create("wild");
    public static final double SCREAM_RADIUS = 8.0;
    public static final float SCREAM_DAMAGE = 4.0F;
    public static final int NAUSEA_TICKS = 160;
    public static final int SLOWNESS_TICKS = 80;
    public static final int SLOWNESS_AMPLIFIER = 2;

    private static final VoxelShape[] SHAPES = Block.boxes(MAX_AGE, age -> Block.column(12.0, 0.0, 4 + age * 3));

    public MandrakeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0).setValue(WILD, false));
    }

    @Override
    public MapCodec<MandrakeBlock> codec() {
        return CODEC;
    }

    @Override
    protected IntegerProperty getAgeProperty() {
        return AGE;
    }

    @Override
    public int getMaxAge() {
        return MAX_AGE;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return WizardingItems.MANDRAKE_SEEDLING.get();
    }

    @Override
    protected int getBonemealAgeIncrease(Level level) {
        return 1;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, WILD);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(WILD)) {
            BlockPos below = pos.below();
            return mayPlaceWildOn(level.getBlockState(below));
        }
        return super.canSurvive(state, level, pos);
    }

    protected static boolean mayPlaceWildOn(BlockState below) {
        return below.is(BlockTags.DIRT)
                || below.is(Blocks.MUD)
                || below.is(Blocks.MUDDY_MANGROVE_ROOTS)
                || below.is(Blocks.MOSS_BLOCK)
                || below.is(Blocks.CLAY);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[getAge(state)];
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel serverLevel && isMaxAge(state)) {
            scream(serverLevel, Vec3.atCenterOf(pos));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Emits a mature mandrake's scream around {@code origin}, sparing bosses and pumpkin wearers. */
    public static void scream(ServerLevel level, Vec3 origin) {
        level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.GHAST_SCREAM, SoundSource.BLOCKS, 1.2F, 1.55F);
        level.sendParticles(ParticleTypes.SONIC_BOOM, origin.x, origin.y + 0.3, origin.z, 1, 0.0, 0.0, 0.0, 0.0);
        for (LivingEntity target : collectScreamTargets(level, origin, SCREAM_RADIUS, null, true, false)) {
            target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, NAUSEA_TICKS, 0, false, true));
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWNESS_TICKS, SLOWNESS_AMPLIFIER, false, true));
            float maxSafe = Math.max(0.0F, target.getHealth() - 1.0F);
            float damage = Math.min(SCREAM_DAMAGE, maxSafe);
            if (damage > 0.0F) {
                target.hurtServer(level, level.damageSources().magic(), damage);
                if (target.isAlive() && target.getHealth() < 1.0F) {
                    target.setHealth(1.0F);
                }
            }
        }
    }

    /**
     * Collects living entities within {@code radius} of {@code origin} affected by a mandrake scream,
     * always filtering out spectators and {@code tcmagic:control_immune} entities.
     */
    public static List<LivingEntity> collectScreamTargets(
            ServerLevel level,
            Vec3 origin,
            double radius,
            @Nullable Entity excluded,
            boolean checkCarvedPumpkin,
            boolean checkPvp) {
        double rSqr = radius * radius;
        List<LivingEntity> targets = new ArrayList<>();
        AABB box = new AABB(origin, origin).inflate(radius + 1.0);
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (candidate == excluded || !candidate.isAlive() || candidate.isSpectator()) {
                continue;
            }
            if (candidate.is(MagicTags.CONTROL_IMMUNE)) {
                continue;
            }
            if (checkCarvedPumpkin && candidate.getItemBySlot(EquipmentSlot.HEAD).is(Items.CARVED_PUMPKIN)) {
                continue;
            }
            if (checkPvp && excluded instanceof ServerPlayer thrower && candidate instanceof ServerPlayer victim
                    && !thrower.canHarmPlayer(victim)) {
                continue;
            }
            if (candidate.getBoundingBox().getCenter().distanceToSqr(origin) <= rSqr) {
                targets.add(candidate);
            }
        }
        return targets;
    }
}
