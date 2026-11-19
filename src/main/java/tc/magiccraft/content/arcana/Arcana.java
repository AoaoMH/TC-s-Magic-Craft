package tc.magiccraft.content.arcana;

import net.neoforged.bus.api.IEventBus;

/** Wires up the original arcane content pack. */
public final class Arcana {
    private Arcana() {
    }

    public static void register(IEventBus modEventBus) {
        ArcanaSpells.register(modEventBus);
    }
}
