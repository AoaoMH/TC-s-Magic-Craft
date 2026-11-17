package tc.magiccraft.core;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import tc.magiccraft.core.network.MagicNetwork;
import tc.magiccraft.core.player.MagicAttachments;
import tc.magiccraft.core.spell.SpellConfig;

/** Wires up the theme-agnostic magic core. */
public final class MagicCore {
    /** Content packs define their spells here before {@link #registerConfig} is called. */
    public static final SpellConfig SPELL_CONFIG = new SpellConfig();

    private MagicCore() {
    }

    public static void register(IEventBus modEventBus) {
        MagicRegistries.register(modEventBus);
        MagicComponents.register(modEventBus);
        MagicItems.register(modEventBus);
        MagicEffects.register(modEventBus);
        MagicAttributes.register(modEventBus);
        MagicAttachments.register(modEventBus);
        MagicEntities.register(modEventBus);
        MagicNetwork.register(modEventBus);
    }

    /** Call once, after every content pack has defined its spells. */
    public static void registerConfig(ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, SPELL_CONFIG.build());
    }
}
