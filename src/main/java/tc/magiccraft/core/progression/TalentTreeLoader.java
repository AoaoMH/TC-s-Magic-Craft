package tc.magiccraft.core.progression;

import java.util.Map;

import com.mojang.serialization.DataResult;

import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import tc.magiccraft.TcMagic;

/**
 * Loads data-driven talent tree JSON definitions from {@code data/<ns>/talent_trees/*.json}.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class TalentTreeLoader extends SimpleJsonResourceReloadListener<TalentTree.RawTree> {
    private static final Identifier LISTENER_ID = TcMagic.id("talent_trees");

    public TalentTreeLoader() {
        super(TalentTree.RawTree.CODEC, FileToIdConverter.json("talent_trees"));
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(LISTENER_ID, new TalentTreeLoader());
    }

    @Override
    protected void apply(Map<Identifier, TalentTree.RawTree> loaded, ResourceManager resourceManager, ProfilerFiller profiler) {
        TalentTree selected = selectActiveTree(loaded);
        TalentTreeManager.setCurrent(selected);
    }

    static TalentTree selectActiveTree(Map<Identifier, TalentTree.RawTree> loaded) {
        if (loaded.containsKey(TalentTree.DEFAULT_ID)) {
            DataResult<TalentTree> result = TalentTree.validate(
                    loaded.get(TalentTree.DEFAULT_ID),
                    net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE::containsKey);
            if (result.isSuccess()) {
                return result.getOrThrow();
            }
            TcMagic.LOGGER.error("Rejected talent tree {}: {}", TalentTree.DEFAULT_ID,
                    result.error().map(DataResult.Error::message).orElse("unknown validation error"));
            return TalentTree.EMPTY;
        }
        for (Map.Entry<Identifier, TalentTree.RawTree> entry : loaded.entrySet().stream()
                .sorted(Map.Entry.comparingByKey((a, b) -> a.toString().compareTo(b.toString())))
                .toList()) {
            DataResult<TalentTree> result = TalentTree.validate(
                    entry.getValue(),
                    net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE::containsKey);
            if (result.isSuccess()) {
                return result.getOrThrow();
            }
            TcMagic.LOGGER.error("Rejected talent tree {}: {}", entry.getKey(),
                    result.error().map(DataResult.Error::message).orElse("unknown validation error"));
        }
        return TalentTree.EMPTY;
    }
}
