package tc.magiccraft.core.item;

import java.util.Optional;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.level.Level;
import tc.magiccraft.core.MagicComponents;
import tc.magiccraft.core.cast.SpellCasting;

/**
 * A wand. Pressing the use key with it in the main hand casts the selected spell; the wand then
 * stays "in use" until the key is let go, which is what ends a channelled spell and what stops the
 * game from casting again every few ticks while the key is held.
 */
public class WandItem extends Item {
    private static final int HOLD_TICKS = 72000;
    private final WandBasicAttack basicAttack;

    public WandItem(Properties properties) {
        this(properties, WandBasicAttack.DEFAULT);
    }

    public WandItem(Properties properties, WandBasicAttack basicAttack) {
        super(properties);
        this.basicAttack = basicAttack;
    }

    /** Item properties every wand needs: one per slot, and no slowdown while the use key is held. */
    public static Properties wandProperties(Properties properties) {
        return properties.stacksTo(1)
                .component(DataComponents.USE_EFFECTS, new UseEffects(true, false, 1.0F))
                .component(DataComponents.SWING_ANIMATION, new SwingAnimation(SwingAnimationType.NONE, 6));
    }

    public WandBasicAttack basicAttack() {
        return basicAttack;
    }

    public static boolean isLit(ItemStack stack) {
        return stack.has(MagicComponents.LIT);
    }

    public static void setLit(ItemStack stack, boolean lit) {
        if (lit) {
            stack.set(MagicComponents.LIT, Unit.INSTANCE);
        } else {
            stack.remove(MagicComponents.LIT);
        }
    }

    /** The core this wand was made with, if any. A wand without one works the same and looks plain. */
    public static Optional<Identifier> core(ItemStack stack) {
        return Optional.ofNullable(stack.get(MagicComponents.WAND_CORE));
    }

    public static ItemStack withCore(ItemStack stack, Identifier core) {
        stack.set(MagicComponents.WAND_CORE, core);
        return stack;
    }

    /** Translation key of a core's name, e.g. {@code wand_core.tcmagic.phoenix_feather}. */
    public static String coreNameKey(Identifier core) {
        return Util.makeDescriptionId("wand_core", core);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        core(stack).ifPresent(core -> builder.accept(
                Component.translatable("tooltip.tcmagic.wand_core", Component.translatable(coreNameKey(core))).withStyle(ChatFormatting.GRAY)));
    }

    /** The tip glows exactly while the wand is in the main hand of a player whose running spell lights it. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        boolean lit = slot == EquipmentSlot.MAINHAND && owner instanceof ServerPlayer player && SpellCasting.lightsWand(player);
        if (isLit(stack) != lit) {
            setLit(stack, lit);
        }
    }

    /** A wand thrown on the ground while lit goes out. */
    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!entity.level().isClientSide() && isLit(stack)) {
            setLit(stack, false);
        }
        return false;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            SpellCasting.pressUse(serverPlayer);
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return HOLD_TICKS;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTicks) {
        if (user instanceof ServerPlayer serverPlayer) {
            SpellCasting.releaseUse(serverPlayer);
        }
        return false;
    }
}
