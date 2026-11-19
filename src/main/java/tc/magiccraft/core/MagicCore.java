package tc.magiccraft.core;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.network.MagicNetwork;
import tc.magiccraft.core.player.MagicAttachments;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.SpellConfig;
import tc.magiccraft.core.spell.SpellTags;

/** Wires up the theme-agnostic magic core. */
public final class MagicCore {
    /** Content packs define their spells here before {@link #registerConfig} is called. */
    public static final SpellConfig SPELL_CONFIG = new SpellConfig();

    private MagicCore() {
    }

    public static void register(IEventBus modEventBus) {
        MagicRegistries.register(modEventBus);
        SpellTags.register(modEventBus);
        MagicComponents.register(modEventBus);
        MagicBlocks.register(modEventBus);
        MagicItems.register(modEventBus);
        MagicEffects.register(modEventBus);
        MagicAttributes.register(modEventBus);
        MagicAttachments.register(modEventBus);
        MagicEntities.register(modEventBus);
        MagicParticles.register(modEventBus);
        MagicNetwork.register(modEventBus);
        modEventBus.addListener(MagicCore::onConfigLoading);
        modEventBus.addListener(MagicCore::onConfigReloading);
    }

    private static void onConfigLoading(ModConfigEvent.Loading event) {
        if (SPELL_CONFIG.owns(event.getConfig().getSpec())
                && SPELL_CONFIG.applyDefaultsRevision() == SpellConfig.RevisionUpdate.RESET) {
            TcMagic.LOGGER.warn(
                    "The default spell numbers changed (revision {}): every customised value under [spells] and "
                            + "[basic_attacks] in {} was reset to the new defaults.",
                    SpellConfig.DEFAULTS_REVISION,
                    event.getConfig().getFileName());
        }
    }

    private static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (!SPELL_CONFIG.owns(event.getConfig().getSpec())) {
            return;
        }
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.execute(() -> server.getPlayerList().getPlayers().forEach(TalentProgress::syncConfig));
        }
    }

    /** Call once, after every content pack has defined its spells. */
    public static void registerConfig(ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, SPELL_CONFIG.build());
    }
}
