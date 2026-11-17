package tc.magiccraft.core;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.spell.Spell;

public final class MagicRegistries {
    public static final ResourceKey<Registry<Spell>> SPELL_KEY = ResourceKey.createRegistryKey(TcMagic.id("spell"));
    public static final Registry<Spell> SPELLS = new RegistryBuilder<>(SPELL_KEY).sync(true).create();

    private MagicRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((NewRegistryEvent event) -> event.register(SPELLS));
    }
}
