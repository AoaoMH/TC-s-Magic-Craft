package tc.magiccraft.content.wizarding.item;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.content.wizarding.creature.TrollEntity;
import tc.magiccraft.core.cast.ServerTickTasks;

/** Summoning bait used on overworld ground to call forth a Troll boss after a short delay. */
public class TrollBaitItem extends Item {
    public static final int SUMMON_DELAY_TICKS = 60;
    public static final int MIN_DISTANCE = 6;
    public static final int MAX_DISTANCE = 10;

    public TrollBaitItem(Properties properties) {
        super(properties);
    }

    public static Properties createProperties(Properties properties) {
        return properties.stacksTo(16);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        if (serverLevel.dimension() != Level.OVERWORLD) {
            notifyBlocked(player, "message.tcmagic.troll_bait.wrong_dimension");
            return InteractionResult.FAIL;
        }
        if (serverLevel.getDifficulty() == Difficulty.PEACEFUL) {
            notifyBlocked(player, "message.tcmagic.troll_bait.peaceful");
            return InteractionResult.FAIL;
        }
        BlockPos anchor = context.getClickedPos().above();
        Vec3 spawnPos = findSpawnPosition(serverLevel, anchor);
        if (spawnPos == null) {
            notifyBlocked(player, "message.tcmagic.troll_bait.no_space");
            return InteractionResult.FAIL;
        }

        ItemStack stack = context.getItemInHand();
        if (player != null) {
            stack.consume(1, player);
            player.getCooldowns().addCooldown(stack, SUMMON_DELAY_TICKS);
        } else {
            stack.shrink(1);
        }

        serverLevel.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.9F, 0.7F);
        serverLevel.sendParticles(ParticleTypes.SMOKE, spawnPos.x, spawnPos.y + 0.5, spawnPos.z, 24, 0.7, 0.5, 0.7, 0.04);

        ServerTickTasks.schedule(serverLevel, SUMMON_DELAY_TICKS, () -> {
            if (serverLevel.getDifficulty() == Difficulty.PEACEFUL) {
                return;
            }
            Vec3 finalPos = findSpawnPosition(serverLevel, anchor);
            if (finalPos == null) {
                finalPos = spawnPos;
            }
            TrollEntity troll = WizardingEntities.TROLL.get().create(serverLevel, EntitySpawnReason.EVENT);
            if (troll != null) {
                troll.snapTo(finalPos.x, finalPos.y, finalPos.z, serverLevel.getRandom().nextFloat() * 360.0F, 0.0F);
                serverLevel.addFreshEntity(troll);
                serverLevel.playSound(null, finalPos.x, finalPos.y, finalPos.z,
                        SoundEvents.IRON_GOLEM_REPAIR, SoundSource.HOSTILE, 1.0F, 0.55F);
                serverLevel.sendParticles(ParticleTypes.CLOUD, finalPos.x, finalPos.y + 1.5, finalPos.z, 20, 0.8, 1.0, 0.8, 0.05);
            }
        });
        return InteractionResult.CONSUME;
    }

    public static @Nullable Vec3 findSpawnPosition(ServerLevel level, BlockPos anchor) {
        List<BlockPos> candidates = new java.util.ArrayList<>();
        for (int dx = -MAX_DISTANCE; dx <= MAX_DISTANCE; dx++) {
            for (int dz = -MAX_DISTANCE; dz <= MAX_DISTANCE; dz++) {
                int distSqr = dx * dx + dz * dz;
                if (distSqr < MIN_DISTANCE * MIN_DISTANCE || distSqr > MAX_DISTANCE * MAX_DISTANCE) {
                    continue;
                }
                for (int dy = 3; dy >= -3; dy--) {
                    BlockPos feet = anchor.offset(dx, dy, dz);
                    if (canStandTroll(level, feet)) {
                        candidates.add(feet);
                        break;
                    }
                }
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        BlockPos chosen = candidates.get(level.getRandom().nextInt(candidates.size()));
        return new Vec3(chosen.getX() + 0.5, chosen.getY(), chosen.getZ() + 0.5);
    }

    private static boolean canStandTroll(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        BlockState floor = level.getBlockState(below);
        if (floor.getCollisionShape(level, below).isEmpty()) {
            return false;
        }
        AABB box = WizardingEntities.TROLL.get().getSpawnAABB(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        return level.noCollision(box);
    }

    private static void notifyBlocked(@Nullable Player player, String key) {
        if (player != null) {
            player.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            java.util.function.Consumer<Component> builder,
            TooltipFlag flag) {
        builder.accept(Component.translatable("tooltip.tcmagic.troll_bait").withStyle(ChatFormatting.GRAY));
    }
}
