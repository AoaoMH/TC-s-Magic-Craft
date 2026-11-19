package tc.magiccraft.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import tc.magiccraft.TcMagic;

public final class MagicTags {
    /** Items that can be cast with. Holding one in the main hand is required for every spell. */
    public static final TagKey<Item> WANDS = TagKey.create(Registries.ITEM, TcMagic.id("wands"));

    /** Entities that disruptive spells never affect. */
    public static final TagKey<EntityType<?>> CONTROL_IMMUNE = TagKey.create(Registries.ENTITY_TYPE, TcMagic.id("control_immune"));

    /** Blocks that Defodio can never dig regardless of harvest tier. */
    public static final TagKey<Block> DEFODIO_IMMUNE = TagKey.create(Registries.BLOCK, TcMagic.id("defodio_immune"));

    /** Blocks highlighted by Ore Sense and targeted by ore-focused effects. */
    public static final TagKey<Block> ORE_SENSE_TARGETS = TagKey.create(Registries.BLOCK, TcMagic.id("ore_sense_targets"));

    private MagicTags() {
    }

    /** Entity types that take extra damage from hits carrying {@code element}: {@code <ns>:weak_to/<path>}. */
    public static TagKey<EntityType<?>> weakTo(Identifier element) {
        return TagKey.create(Registries.ENTITY_TYPE, element.withPrefix("weak_to/"));
    }

    /** Entity types that take reduced damage from hits carrying {@code element}: {@code <ns>:resists/<path>}. */
    public static TagKey<EntityType<?>> resists(Identifier element) {
        return TagKey.create(Registries.ENTITY_TYPE, element.withPrefix("resists/"));
    }
}
