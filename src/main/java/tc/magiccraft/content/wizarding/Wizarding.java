package tc.magiccraft.content.wizarding;

import net.neoforged.bus.api.IEventBus;

/** Wires up the wizarding-world content pack. */
public final class Wizarding {
    private Wizarding() {
    }

    public static void register(IEventBus modEventBus) {
        WizardingItems.register(modEventBus);
        WizardingSpells.register(modEventBus);
    }
}
