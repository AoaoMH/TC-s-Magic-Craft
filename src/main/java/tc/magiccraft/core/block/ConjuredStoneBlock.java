package tc.magiccraft.core.block;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.SpellMarks;

/** Temporary stone conjured by spells; removes itself when its scheduled tick fires. */
public final class ConjuredStoneBlock extends Block {
    public static final MapCodec<ConjuredStoneBlock> CODEC = simpleCodec(ConjuredStoneBlock::new);
    public static final BooleanProperty SPIKED = BooleanProperty.create("spiked");
    private static final Identifier MARK_SPIKE_TICK = TcMagic.id("conjured_stone_spike");
    private static final int SPIKE_INTERVAL_TICKS = 20;
    private static final int SPIKE_SLOWNESS_TICKS = 30;
    private static final Map<GlobalPos, SpikeOwner> SPIKE_OWNERS = new ConcurrentHashMap<>();

    private record SpikeOwner(UUID casterId, double damage) {
    }

    public ConjuredStoneBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SPIKED, false));
    }

    @Override
    protected MapCodec<ConjuredStoneBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SPIKED);
    }

    public static void recordSpikeOwner(ServerLevel level, BlockPos pos, ServerPlayer caster, double damage) {
        SPIKE_OWNERS.put(GlobalPos.of(level.dimension(), pos.immutable()), new SpikeOwner(caster.getUUID(), damage));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        SPIKE_OWNERS.remove(GlobalPos.of(level.dimension(), pos));
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        level.removeBlock(pos, false);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!level.isClientSide() && state.getValue(SPIKED) && entity instanceof LivingEntity living && level instanceof ServerLevel serverLevel) {
            SpikeOwner owner = SPIKE_OWNERS.get(GlobalPos.of(serverLevel.dimension(), pos));
            if (owner != null && owner.casterId().equals(living.getUUID())) {
                super.stepOn(level, pos, state, entity);
                return;
            }
            if (SpellMarks.get(living, MARK_SPIKE_TICK).isEmpty()) {
                SpellMarks.apply(living, MARK_SPIKE_TICK, SPIKE_INTERVAL_TICKS, 0.0, null);
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SPIKE_SLOWNESS_TICKS, 0, false, true));
                ServerPlayer caster = owner != null ? serverLevel.getServer().getPlayerList().getPlayer(owner.casterId()) : null;
                double damage = owner != null ? owner.damage() : 2.0;
                SpellDamage.hurt(caster, caster, living, damage, MagicDamageTypes.SPELL, 0x9BA3AE);
            }
        }
        super.stepOn(level, pos, state, entity);
    }
}
