package tc.magiccraft;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import tc.magiccraft.content.arcana.Arcana;
import tc.magiccraft.content.wizarding.Wizarding;
import tc.magiccraft.core.MagicCore;

@Mod(TcMagic.MODID)
public final class TcMagic {
    public static final String MODID = "tcmagic";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TcMagic(IEventBus modEventBus, ModContainer modContainer) {
        MagicCore.register(modEventBus);
        Wizarding.register(modEventBus);
        Arcana.register(modEventBus);
        MagicCore.registerConfig(modContainer);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
