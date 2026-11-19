package tc.magiccraft.core;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.item.ArcaneInsightItem;
import tc.magiccraft.core.item.SpellBookItem;

/** Items that belong to the magic system itself rather than to one content pack. */
public final class MagicItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TcMagic.MODID);

    public static final DeferredItem<SpellBookItem> SPELL_BOOK = ITEMS.registerItem("spell_book", SpellBookItem::new, properties -> properties.stacksTo(16));
    public static final DeferredItem<ArcaneInsightItem> ARCANE_INSIGHT = ITEMS.registerItem(
            "arcane_insight", ArcaneInsightItem::new, properties -> properties.stacksTo(16).rarity(Rarity.RARE));

    private MagicItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }

    /** A spell book that teaches the given spell. */
    public static ItemStack spellBook(Identifier spell) {
        ItemStack stack = new ItemStack(SPELL_BOOK.get());
        stack.set(MagicComponents.SPELL, spell);
        return stack;
    }
}
