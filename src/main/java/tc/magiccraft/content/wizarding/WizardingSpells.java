package tc.magiccraft.content.wizarding;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.spell.AccioSpell;
import tc.magiccraft.content.wizarding.spell.ExpelliarmusSpell;
import tc.magiccraft.content.wizarding.spell.LevitationSpell;
import tc.magiccraft.content.wizarding.spell.LumosSpell;
import tc.magiccraft.content.wizarding.spell.ProtegoSpell;
import tc.magiccraft.content.wizarding.spell.StupefySpell;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.spell.Spell;

public final class WizardingSpells {
    private static final DeferredRegister<Spell> SPELLS = DeferredRegister.create(MagicRegistries.SPELL_KEY, TcMagic.MODID);
    private static final Map<Identifier, Spell> BY_ID = new LinkedHashMap<>();

    public static final Identifier LUMOS = add("lumos", new LumosSpell());
    public static final Identifier WINGARDIUM_LEVIOSA = add("wingardium_leviosa", new LevitationSpell());
    public static final Identifier EXPELLIARMUS = add("expelliarmus", new ExpelliarmusSpell());
    public static final Identifier STUPEFY = add("stupefy", new StupefySpell());
    public static final Identifier PROTEGO = add("protego", new ProtegoSpell());
    public static final Identifier ACCIO = add("accio", new AccioSpell());
    /** Every spell of this pack, in the order they are listed to players. */
    public static final List<Identifier> ALL = List.copyOf(BY_ID.keySet());

    private WizardingSpells() {
    }

    /** Registers the spells and gives each one its section in the server config. */
    public static void register(IEventBus modEventBus) {
        SPELLS.register(modEventBus);
        BY_ID.forEach((id, spell) -> MagicCore.SPELL_CONFIG.define(id, spell.defaults()));
    }

    public static Spell get(Identifier id) {
        return BY_ID.get(id);
    }

    private static Identifier add(String name, Spell spell) {
        Identifier id = TcMagic.id(name);
        SPELLS.register(name, () -> spell);
        BY_ID.put(id, spell);
        return id;
    }
}
