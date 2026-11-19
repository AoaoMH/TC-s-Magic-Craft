package tc.magiccraft.core.progression;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

import com.mojang.serialization.DataResult;

import net.minecraft.core.Holder;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.spell.Spell;

/**
 * Loads per-spell talent definitions from {@code data/<ns>/spell_talents/<spell>.json}.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class SpellTalentsLoader extends SimpleJsonResourceReloadListener<SpellTalents> {
    private static final Identifier LISTENER_ID = TcMagic.id("spell_talents");

    public SpellTalentsLoader() {
        super(SpellTalents.CODEC, FileToIdConverter.json("spell_talents"));
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(LISTENER_ID, new SpellTalentsLoader());
    }

    @Override
    protected void apply(Map<Identifier, SpellTalents> loaded, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<Identifier, SpellTalents> validated = new LinkedHashMap<>();
        loaded.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                .forEach(entry -> {
                    Identifier spellId = entry.getKey();
                    Holder<Spell> holder = MagicRegistries.SPELLS.get(spellId).orElse(null);
                    if (holder == null) {
                        TcMagic.LOGGER.error("Rejected spell talents for unknown spell {}", spellId);
                        return;
                    }
                    DataResult<SpellTalents> result = entry.getValue().validate(holder.value());
                    if (result.isSuccess()) {
                        validated.put(spellId, result.getOrThrow());
                    } else {
                        TcMagic.LOGGER.error("Rejected spell talents for {}: {}", spellId,
                                result.error().map(DataResult.Error::message).orElse("unknown validation error"));
                    }
                });
        SpellTalentsManager.setAll(validated);
    }
}
