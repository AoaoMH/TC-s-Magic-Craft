package tc.magiccraft.core;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.block.ConjuredStoneBlock;

/** Blocks owned by the magic core. */
public final class MagicBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TcMagic.MODID);

    public static final DeferredBlock<ConjuredStoneBlock> CONJURED_STONE = BLOCKS.registerBlock(
            "conjured_stone",
            ConjuredStoneBlock::new,
            properties -> properties
                    .mapColor(MapColor.STONE)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.STONE)
                    .noLootTable());

    private MagicBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}
