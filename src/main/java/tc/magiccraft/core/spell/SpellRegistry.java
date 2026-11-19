package tc.magiccraft.core.spell;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;

/**
 * Shared spell registration helper used by content packs to register spells under the mod
 * namespace and bind their server config defaults.
 */
public final class SpellRegistry {
    private final DeferredRegister<Spell> register = DeferredRegister.create(MagicRegistries.SPELL_KEY, TcMagic.MODID);
    private final Map<Identifier, Spell> byId = new LinkedHashMap<>();

    public Identifier add(String name, Spell spell) {
        Identifier id = TcMagic.id(name);
        register.register(name, () -> spell);
        byId.put(id, spell);
        return id;
    }

    public Spell get(Identifier id) {
        return byId.get(id);
    }

    public List<Identifier> all() {
        return List.copyOf(byId.keySet());
    }

    public void register(IEventBus modEventBus) {
        register.register(modEventBus);
        byId.forEach((id, spell) -> MagicCore.SPELL_CONFIG.define(id, spell.defaults()));
    }
}
