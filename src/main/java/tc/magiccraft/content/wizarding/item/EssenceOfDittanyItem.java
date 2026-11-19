package tc.magiccraft.content.wizarding.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.consume_effects.RemoveStatusEffectsConsumeEffect;
import net.minecraft.world.level.Level;

/** Drinkable healing tonic that restores 8 HP, clears Poison and Wither, and returns a glass bottle. */
public class EssenceOfDittanyItem extends Item {
    public static final float HEAL_AMOUNT = 8.0F;
    public static final float DRINK_SECONDS = 1.6F;
    public static final float COOLDOWN_SECONDS = 10.0F;

    private static final Consumable DITTANY_CONSUMABLE = Consumables.defaultDrink()
            .consumeSeconds(DRINK_SECONDS)
            .onConsume(new RemoveStatusEffectsConsumeEffect(HolderSet.direct(MobEffects.POISON, MobEffects.WITHER)))
            .build();

    public EssenceOfDittanyItem(Properties properties) {
        super(properties);
    }

    public static Properties createProperties(Properties properties) {
        return properties
                .stacksTo(16)
                .craftRemainder(Items.GLASS_BOTTLE)
                .usingConvertsTo(Items.GLASS_BOTTLE)
                .useCooldown(COOLDOWN_SECONDS)
                .component(DataComponents.CONSUMABLE, DITTANY_CONSUMABLE);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide()) {
            entity.heal(HEAL_AMOUNT);
        }
        return result;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> builder,
            TooltipFlag flag) {
        builder.accept(Component.translatable("tooltip.tcmagic.essence_of_dittany").withStyle(ChatFormatting.GRAY));
    }
}
