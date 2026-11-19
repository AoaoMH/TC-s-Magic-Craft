package tc.magiccraft.content.wizarding.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Simple crafting or ritual material with a gray source/usage tooltip line. */
public class SimpleTooltipItem extends Item {
    public SimpleTooltipItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> builder,
            TooltipFlag flag) {
        String descId = getDescriptionId();
        String tooltipKey = descId.startsWith("item.") ? "tooltip." + descId.substring("item.".length()) : "tooltip." + descId;
        builder.accept(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
    }
}
