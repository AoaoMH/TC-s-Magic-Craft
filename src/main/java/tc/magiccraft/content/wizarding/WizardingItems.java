package tc.magiccraft.content.wizarding;

import java.util.List;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicItems;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.item.WandItem;

public final class WizardingItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TcMagic.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TcMagic.MODID);

    public static final DeferredItem<WandItem> HOLLY_WAND = wand("holly_wand", new WandBasicAttack(0xFF9633, 28.0, 4.0F, 0.25, 7, 0, 1.45F));
    public static final DeferredItem<WandItem> VINE_WAND = wand("vine_wand", new WandBasicAttack(0x4AA8FF, 26.0, 3.5F, 0.15, 9, 20, 1.25F));
    public static final DeferredItem<WandItem> HAWTHORN_WAND = wand("hawthorn_wand", new WandBasicAttack(0xD954FF, 24.0, 5.5F, 0.55, 11, 0, 1.05F));
    public static final List<DeferredItem<WandItem>> WANDS = List.of(HOLLY_WAND, VINE_WAND, HAWTHORN_WAND);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.tcmagic.main"))
            .icon(() -> wandStack(HOLLY_WAND.get(), WandCores.PHOENIX_FEATHER))
            .displayItems((parameters, output) -> {
                WANDS.forEach(wand -> WandCores.ALL.forEach(core -> output.accept(wandStack(wand.get(), core))));
                WizardingSpells.ALL.forEach(spell -> output.accept(MagicItems.spellBook(spell)));
            })
            .build());

    private WizardingItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        TABS.register(modEventBus);
    }

    /** A wand of the given wood made with the given core. */
    public static ItemStack wandStack(Item wand, Identifier core) {
        return WandItem.withCore(new ItemStack(wand), core);
    }

    private static DeferredItem<WandItem> wand(String name, WandBasicAttack basicAttack) {
        return ITEMS.registerItem(name, properties -> new WandItem(properties, basicAttack), WandItem::wandProperties);
    }
}
