package tc.magiccraft.core.item;

import java.util.Optional;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
import tc.magiccraft.core.MagicComponents;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellLearning;
import tc.magiccraft.core.spell.SpellText;

/** Teaches the spell stored on the stack when used, and is used up by that. */
public class SpellBookItem extends Item {
    public SpellBookItem(Properties properties) {
        super(properties);
    }

    /** The registered spell this book teaches; empty for a blank book or a spell that no longer exists. */
    public static Optional<Identifier> spell(ItemStack stack) {
        return Optional.ofNullable(stack.get(MagicComponents.SPELL)).filter(MagicRegistries.SPELLS::containsKey);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Optional<Identifier> spell = spell(stack);
        if (spell.isEmpty()) {
            return InteractionResult.PASS;
        }
        Component name = SpellText.name(spell.get());
        if (MagicData.of(player).hasLearned(spell.get())) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.tcmagic.spell_book.already_learned", name));
            }
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            SpellLearning.learn(serverPlayer, spell.get());
            stack.consume(1, serverPlayer);
            serverPlayer.sendOverlayMessage(Component.translatable("message.tcmagic.spell_book.learned", name));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        return spell(stack)
                .<Component>map(spell -> Component.translatable("item.tcmagic.spell_book.named", SpellText.name(spell)))
                .orElseGet(() -> super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        spell(stack).ifPresent(spell -> {
            builder.accept(Component.translatable("tooltip.tcmagic.spell_book.teaches", SpellText.name(spell)).withStyle(ChatFormatting.GRAY));
            builder.accept(SpellText.description(spell).copy().withStyle(ChatFormatting.DARK_GRAY));
        });
    }
}
