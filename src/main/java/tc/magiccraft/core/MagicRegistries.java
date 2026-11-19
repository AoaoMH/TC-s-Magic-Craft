package tc.magiccraft.core;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.item.WandCore;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellTag;

public final class MagicRegistries {
    public static final ResourceKey<Registry<Spell>> SPELL_KEY = ResourceKey.createRegistryKey(TcMagic.id("spell"));
    public static final Registry<Spell> SPELLS = new RegistryBuilder<>(SPELL_KEY).sync(true).create();

    public static final ResourceKey<Registry<SpellTag>> SPELL_TAG_KEY = ResourceKey.createRegistryKey(TcMagic.id("spell_tag"));
    public static final Registry<SpellTag> SPELL_TAGS = new RegistryBuilder<>(SPELL_TAG_KEY).sync(true).create();

    public static final ResourceKey<Registry<WandCore>> WAND_CORE_KEY = ResourceKey.createRegistryKey(TcMagic.id("wand_core"));
    public static final Registry<WandCore> WAND_CORES = new RegistryBuilder<>(WAND_CORE_KEY).sync(true).create();

    private MagicRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((NewRegistryEvent event) -> {
            event.register(SPELLS);
            event.register(SPELL_TAGS);
            event.register(WAND_CORES);
        });
    }
}
