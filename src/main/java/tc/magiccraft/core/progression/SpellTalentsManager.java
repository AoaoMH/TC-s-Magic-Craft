package tc.magiccraft.core.progression;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

/**
 * Holds validated per-spell talent definitions on the server and synced copies on the client.
 */
public final class SpellTalentsManager {
    private static volatile Map<Identifier, SpellTalents> serverDefinitions = Map.of();
    private static volatile Map<Identifier, SpellTalents> clientDefinitions = Map.of();

    private SpellTalentsManager() {
    }

    public static Map<Identifier, SpellTalents> all() {
        return serverDefinitions;
    }

    public static Optional<SpellTalents> get(Identifier spellId) {
        return Optional.ofNullable(serverDefinitions.get(spellId));
    }

    public static void setAll(Map<Identifier, SpellTalents> definitions) {
        serverDefinitions = copyOrdered(definitions);
    }

    public static Map<Identifier, SpellTalents> clientAll() {
        return clientDefinitions;
    }

    public static Optional<SpellTalents> clientGet(Identifier spellId) {
        return Optional.ofNullable(clientDefinitions.get(spellId));
    }

    public static void setClientAll(Map<Identifier, SpellTalents> definitions) {
        clientDefinitions = copyOrdered(definitions);
    }

    public static Map<Identifier, SpellTalents> forLevel(Level level) {
        return level.isClientSide() ? clientDefinitions : serverDefinitions;
    }

    private static Map<Identifier, SpellTalents> copyOrdered(Map<Identifier, SpellTalents> definitions) {
        if (definitions == null || definitions.isEmpty()) {
            return Map.of();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(definitions));
    }
}
