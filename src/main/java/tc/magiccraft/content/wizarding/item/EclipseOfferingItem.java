package tc.magiccraft.content.wizarding.item;

import java.util.function.Consumer;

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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingBlocks;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.content.wizarding.block.MoondewBlock;
import tc.magiccraft.content.wizarding.creature.UmbralArchmageEntity;
import tc.magiccraft.core.cast.ServerTickTasks;

/** Ritual offering used on an Eclipse Altar at night to summon the Umbral Archmage. */
public class EclipseOfferingItem extends Item {
    public static final int SUMMON_DELAY_TICKS = 60;
    public static final double EXISTING_BOSS_CHECK_RADIUS = 48.0;

    public EclipseOfferingItem(Properties properties) {
        super(properties);
    }

    public static Properties createProperties(Properties properties) {
        return properties.stacksTo(16);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos altarPos = context.getClickedPos();
        if (!level.getBlockState(altarPos).is(WizardingBlocks.ECLIPSE_ALTAR.get())) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        if (serverLevel.getDifficulty() == Difficulty.PEACEFUL) {
            notifyBlocked(player, "message.tcmagic.eclipse_offering.peaceful");
            return InteractionResult.FAIL;
        }
        if (!MoondewBlock.isNight(serverLevel)) {
            notifyBlocked(player, "message.tcmagic.eclipse_offering.not_night");
            return InteractionResult.FAIL;
        }
        if (!hasClearance(serverLevel, altarPos)) {
            notifyBlocked(player, "message.tcmagic.eclipse_offering.obstructed");
            return InteractionResult.FAIL;
        }
        if (hasNearbyArchmage(serverLevel, altarPos)) {
            notifyBlocked(player, "message.tcmagic.eclipse_offering.already_active");
            return InteractionResult.FAIL;
        }

        ItemStack stack = context.getItemInHand();
        if (player != null) {
            stack.consume(1, player);
            player.getCooldowns().addCooldown(stack, SUMMON_DELAY_TICKS);
        } else {
            stack.shrink(1);
        }

        Vec3 ritualCenter = Vec3.atCenterOf(altarPos.above());
        serverLevel.playSound(null, ritualCenter.x, ritualCenter.y, ritualCenter.z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.0F, 0.7F);
        serverLevel.sendParticles(ParticleTypes.WITCH, ritualCenter.x, ritualCenter.y + 0.3, ritualCenter.z, 24, 0.5, 0.5, 0.5, 0.05);

        ServerTickTasks.schedule(serverLevel, SUMMON_DELAY_TICKS, () -> {
            if (serverLevel.getDifficulty() == Difficulty.PEACEFUL
                    || !hasClearance(serverLevel, altarPos)
                    || hasNearbyArchmage(serverLevel, altarPos)) {
                return;
            }
            UmbralArchmageEntity boss = WizardingEntities.UMBRAL_ARCHMAGE.get().create(serverLevel, EntitySpawnReason.EVENT);
            if (boss != null) {
                boss.snapTo(ritualCenter.x, altarPos.getY() + 1.2, ritualCenter.z, serverLevel.getRandom().nextFloat() * 360.0F, 0.0F);
                serverLevel.addFreshEntity(boss);
                serverLevel.playSound(null, ritualCenter.x, ritualCenter.y, ritualCenter.z,
                        SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.9F, 1.1F);
                serverLevel.sendParticles(ParticleTypes.PORTAL, ritualCenter.x, ritualCenter.y + 1.0, ritualCenter.z, 35, 0.6, 0.8, 0.6, 0.1);
            }
        });
        return InteractionResult.CONSUME;
    }

    private static boolean hasClearance(ServerLevel level, BlockPos altarPos) {
        for (int dy = 1; dy <= 3; dy++) {
            BlockPos above = altarPos.above(dy);
            if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasNearbyArchmage(ServerLevel level, BlockPos altarPos) {
        Vec3 center = Vec3.atCenterOf(altarPos);
        AABB scan = new AABB(center, center).inflate(EXISTING_BOSS_CHECK_RADIUS);
        return !level.getEntitiesOfClass(
                        UmbralArchmageEntity.class,
                        scan,
                        entity -> entity.isAlive()
                                && entity.distanceToSqr(center) <= EXISTING_BOSS_CHECK_RADIUS * EXISTING_BOSS_CHECK_RADIUS)
                .isEmpty();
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
            Consumer<Component> builder,
            TooltipFlag flag) {
        builder.accept(Component.translatable("tooltip.tcmagic.eclipse_offering").withStyle(ChatFormatting.GRAY));
    }
}
