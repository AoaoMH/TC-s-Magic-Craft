package tc.magiccraft.content.wizarding;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import tc.magiccraft.TcMagic;

/** Data-driven tags belonging to the wizarding content pack. */
public final class WizardingTags {
    /** Shiny items that Nifflers follow and pick up into their pocket. */
    public static final TagKey<Item> NIFFLER_LOVED = TagKey.create(Registries.ITEM, TcMagic.id("niffler_loved"));

    private WizardingTags() {
    }
}
