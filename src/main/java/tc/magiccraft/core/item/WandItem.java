package tc.magiccraft.core.item;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicComponents;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.StatModifier;

/**
 * A wand. Pressing the use key with it in the main hand casts the selected spell; the wand then
 * stays "in use" until the key is let go, which is what ends a channelled spell and what stops the
 * game from casting again every few ticks while the key is held.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public class WandItem extends Item {
    private static final int HOLD_TICKS = 72000;
    private final int tier;
    private final Optional<WandAffix> affix;

    public WandItem(Properties properties) {
        this(properties, 1, Optional.empty());
    }

    public WandItem(Properties properties, int tier) {
        this(properties, tier, Optional.empty());
    }

    public WandItem(Properties properties, int tier, Optional<WandAffix> affix) {
        super(properties);
        if (tier < 1) {
            throw new IllegalArgumentException("Wand tier must be at least 1, got " + tier);
        }
        this.tier = tier;
        this.affix = affix;
    }

    /** Item properties every wand needs: one per slot, and no slowdown while the use key is held. */
    public static Properties wandProperties(Properties properties) {
        return wandProperties(properties, List.of());
    }

    /** Item properties for a tiered wand/staff with main-hand spell-power and cooldown-reduction bonuses. */
    public static Properties wandProperties(Properties properties, double spellPowerBonus, double cooldownReductionBonus) {
        List<WandCore.AttributeBonus> bonuses = new ArrayList<>();
        if (spellPowerBonus > 0.0) {
            bonuses.add(new WandCore.AttributeBonus(
                    MagicAttributes.SPELL_POWER, spellPowerBonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        if (cooldownReductionBonus > 0.0) {
            bonuses.add(new WandCore.AttributeBonus(
                    MagicAttributes.COOLDOWN_REDUCTION, cooldownReductionBonus, AttributeModifier.Operation.ADD_VALUE));
        }
        return wandProperties(properties, bonuses);
    }

    /** Item properties for a wand/staff with an arbitrary list of main-hand attribute bonuses. */
    public static Properties wandProperties(Properties properties, List<WandCore.AttributeBonus> bonuses) {
        Properties configured = properties.stacksTo(1)
                .component(DataComponents.USE_EFFECTS, new UseEffects(true, false, 1.0F))
                .component(DataComponents.SWING_ANIMATION, new SwingAnimation(SwingAnimationType.NONE, 6));
        if (bonuses.isEmpty()) {
            return configured;
        }
        ItemAttributeModifiers.Builder modifiers = ItemAttributeModifiers.builder();
        for (WandCore.AttributeBonus bonus : bonuses) {
            Identifier modifierId = TcMagic.id("tier/" + bonus.attribute().unwrapKey()
                    .map(key -> key.identifier().getPath())
                    .orElse("bonus"));
            modifiers.add(
                    bonus.attribute(),
                    new AttributeModifier(modifierId, bonus.amount(), bonus.operation()),
                    EquipmentSlotGroup.MAINHAND);
        }
        return configured.component(DataComponents.ATTRIBUTE_MODIFIERS, modifiers.build());
    }

    public int tier() {
        return tier;
    }

    public Optional<WandAffix> affix() {
        return affix;
    }

    public static Optional<WandAffix> affix(ItemStack stack) {
        return stack.getItem() instanceof WandItem wand ? wand.affix() : Optional.empty();
    }

    public static Optional<WandCore> lookupCore(Identifier coreId) {
        return MagicRegistries.WAND_CORES.get(coreId).map(Holder::value);
    }

    /** Effective basic attack parameters for {@code stack}, reading server config if loaded. */
    public static WandBasicAttack basicAttack(ItemStack stack) {
        Optional<Identifier> coreId = core(stack);
        if (coreId.isPresent()) {
            Optional<WandCore> registered = lookupCore(coreId.get());
            if (registered.isPresent()) {
                return MagicCore.SPELL_CONFIG.basicAttack(coreId.get(), registered.get().basicAttack());
            }
        }
        return MagicCore.SPELL_CONFIG.basicAttack(WandBasicAttack.DEFAULT_ID, WandBasicAttack.DEFAULT);
    }

    /** Element tag carried by {@code stack}'s core on basic attacks, if any. */
    public static Optional<Identifier> basicAttackElement(ItemStack stack) {
        return core(stack).flatMap(WandItem::lookupCore).flatMap(WandCore::element);
    }

    @SubscribeEvent
    static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof WandItem) && !stack.is(MagicTags.WANDS)) {
            return;
        }
        core(stack).flatMap(WandItem::lookupCore).ifPresent(wandCore -> {
            for (WandCore.AttributeBonus bonus : wandCore.attributeBonuses()) {
                Identifier modifierId = TcMagic.id("core/" + bonus.attribute().unwrapKey()
                        .map(key -> key.identifier().getPath())
                        .orElse("bonus"));
                event.addModifier(
                        bonus.attribute(),
                        new AttributeModifier(modifierId, bonus.amount(), bonus.operation()),
                        EquipmentSlotGroup.MAINHAND);
            }
        });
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
        String tierKey = affix.isPresent() ? "tooltip.tcmagic.wand_equivalent_tier" : "tooltip.tcmagic.wand_tier";
        builder.accept(Component.translatable(tierKey, tier).withStyle(ChatFormatting.GOLD));
        Component coreComponent = core(stack)
                .<Component>map(coreId -> Component.translatable(coreNameKey(coreId)))
                .orElseGet(() -> Component.translatable("tooltip.tcmagic.wand_core.none"));
        builder.accept(Component.translatable("tooltip.tcmagic.wand_core", coreComponent).withStyle(ChatFormatting.GRAY));

        affix.ifPresent(wandAffix -> builder.accept(formatAffix(wandAffix).withStyle(ChatFormatting.LIGHT_PURPLE)));

        WandBasicAttack attack = basicAttack(stack);
        Component elementComponent = basicAttackElement(stack)
                .<Component>map(tagId -> Component.translatable("tooltip.tcmagic.basic_attack.element", tagName(tagId)))
                .orElseGet(() -> Component.translatable("tooltip.tcmagic.basic_attack.element.none"));
        builder.accept(Component.translatable(
                "tooltip.tcmagic.basic_attack",
                formatNumber(attack.damage()),
                formatNumber(attack.cooldownTicks() / 20.0),
                formatEffect(attack),
                elementComponent).withStyle(ChatFormatting.DARK_AQUA));
    }

    private static MutableComponent formatAffix(WandAffix wandAffix) {
        MutableComponent mods = Component.empty();
        List<StatModifier> modifiers = wandAffix.modifiers();
        for (int index = 0; index < modifiers.size(); index++) {
            if (index > 0) {
                mods.append(Component.translatable("tooltip.tcmagic.wand_affix.stat_separator"));
            }
            StatModifier modifier = modifiers.get(index);
            String statKey = "spell_stat." + modifier.stat().getNamespace() + "." + modifier.stat().getPath();
            double pct = modifier.multiply() * 100.0;
            String sign = pct >= 0.0 ? "+" : "-";
            mods.append(Component.translatable(statKey))
                    .append(" ")
                    .append(sign + formatNumber(Math.abs(pct)) + "%");
        }
        Set<Identifier> tags = wandAffix.tags();
        if (tags.isEmpty()) {
            return Component.translatable("tooltip.tcmagic.wand_affix.all", mods);
        }
        List<Identifier> orderedTags = SpellTags.ordered(tags);
        MutableComponent tagList = Component.empty();
        for (int index = 0; index < orderedTags.size(); index++) {
            if (index > 0) {
                tagList.append(Component.translatable("tooltip.tcmagic.wand_affix.tag_separator"));
            }
            tagList.append(tagName(orderedTags.get(index)));
        }
        return Component.translatable("tooltip.tcmagic.wand_affix", tagList, mods);
    }

    private static Component tagName(Identifier tagId) {
        return Component.translatable("spell_tag." + tagId.getNamespace() + "." + tagId.getPath());
    }

    private static Component formatEffect(WandBasicAttack attack) {
        return switch (attack.effect()) {
            case NONE, KNOCKBACK -> Component.translatable(attack.effect().translationKey());
            case IGNITE, SLOWNESS -> Component.translatable(attack.effect().translationKey(), formatNumber(attack.effectDurationTicks() / 20.0));
            case PIERCE -> Component.translatable(attack.effect().translationKey(), attack.maxTargets());
            case CHAIN, SPLASH -> Component.translatable(
                    attack.effect().translationKey(),
                    formatNumber(attack.chainRange()),
                    formatNumber(attack.chainDamageRatio() * 100.0));
        };
    }

    private static String formatNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 1.0E-6) {
            return Long.toString(Math.round(value));
        }
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value);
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
