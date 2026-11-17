package tc.magiccraft.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import tc.magiccraft.TcMagic;

public final class MagicTags {
    /** Items that can be cast with. Holding one in the main hand is required for every spell. */
    public static final TagKey<Item> WANDS = TagKey.create(Registries.ITEM, TcMagic.id("wands"));

    /** Entities that disruptive spells never affect. */
    public static final TagKey<EntityType<?>> CONTROL_IMMUNE = TagKey.create(Registries.ENTITY_TYPE, TcMagic.id("control_immune"));

    private MagicTags() {
    }
}
