package tc.magiccraft.core.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.TalentProgress;

/** Grants one permanent bonus talent point up to the server-configured cap. */
public class ArcaneInsightItem extends Item {
    public ArcaneInsightItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        int max = MagicCore.SPELL_CONFIG.maxBonusTalentPoints();
        if (!TalentProgress.grantBonusPoint(serverPlayer)) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.tcmagic.arcane_insight.max_reached", max));
            return InteractionResult.FAIL;
        }
        ItemStack stack = player.getItemInHand(hand);
        stack.consume(1, serverPlayer);
        int current = MagicData.of(serverPlayer).bonusTalentPoints();
        serverPlayer.sendOverlayMessage(Component.translatable("message.tcmagic.arcane_insight.used", current, max));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75F, 1.3F);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> builder,
            TooltipFlag flag) {
        builder.accept(Component.translatable("tooltip.tcmagic.arcane_insight").withStyle(ChatFormatting.GRAY));
    }
}
