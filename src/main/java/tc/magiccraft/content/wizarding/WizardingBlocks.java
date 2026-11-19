package tc.magiccraft.content.wizarding;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.block.DittanyBlock;
import tc.magiccraft.content.wizarding.block.EclipseAltarBlock;
import tc.magiccraft.content.wizarding.block.MandrakeBlock;
import tc.magiccraft.content.wizarding.block.MoondewBlock;
import tc.magiccraft.content.wizarding.block.VenomousTentaculaBlock;

/** Wizarding-world plants and world blocks. */
public final class WizardingBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TcMagic.MODID);

    public static final DeferredBlock<MandrakeBlock> MANDRAKE = BLOCKS.registerBlock(
            "mandrake",
            MandrakeBlock::new,
            properties -> properties
                    .mapColor(MapColor.PLANT)
                    .noCollision()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.CROP)
                    .pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<DittanyBlock> DITTANY = BLOCKS.registerBlock(
            "dittany",
            DittanyBlock::new,
            properties -> properties
                    .mapColor(MapColor.PLANT)
                    .noCollision()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.SWEET_BERRY_BUSH)
                    .pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<VenomousTentaculaBlock> VENOMOUS_TENTACULA = BLOCKS.registerBlock(
            "venomous_tentacula",
            VenomousTentaculaBlock::new,
            properties -> properties
                    .mapColor(MapColor.PLANT)
                    .noCollision()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.SWEET_BERRY_BUSH)
                    .pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<MoondewBlock> MOONDEW = BLOCKS.registerBlock(
            "moondew",
            MoondewBlock::new,
            properties -> properties
                    .mapColor(MapColor.PLANT)
                    .noCollision()
                    .randomTicks()
                    .instabreak()
                    .lightLevel(state -> state.getValue(MoondewBlock.OPEN) ? 7 : 0)
                    .sound(SoundType.GRASS)
                    .pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<EclipseAltarBlock> ECLIPSE_ALTAR = BLOCKS.registerBlock(
            "eclipse_altar",
            EclipseAltarBlock::new,
            properties -> properties
                    .mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops()
                    .strength(4.0F, 12.0F)
                    .lightLevel(state -> 5)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    private WizardingBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}
