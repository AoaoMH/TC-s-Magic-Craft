package tc.magiccraft.content.wizarding;

import java.util.List;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import tc.magiccraft.content.wizarding.spell.AccioSpell;
import tc.magiccraft.content.wizarding.spell.AguamentiSpell;
import tc.magiccraft.content.wizarding.spell.ApparateSpell;
import tc.magiccraft.content.wizarding.spell.ArrestoMomentumSpell;
import tc.magiccraft.content.wizarding.spell.BombardaSpell;
import tc.magiccraft.content.wizarding.spell.DefodioSpell;
import tc.magiccraft.content.wizarding.spell.DepulsoSpell;
import tc.magiccraft.content.wizarding.spell.DiffindoSpell;
import tc.magiccraft.content.wizarding.spell.EpiskeySpell;
import tc.magiccraft.content.wizarding.spell.ExpelliarmusSpell;
import tc.magiccraft.content.wizarding.spell.GlaciusSpell;
import tc.magiccraft.content.wizarding.spell.HerbivicusSpell;
import tc.magiccraft.content.wizarding.spell.IncendioSpell;
import tc.magiccraft.content.wizarding.spell.LevitationSpell;
import tc.magiccraft.content.wizarding.spell.LumosSpell;
import tc.magiccraft.content.wizarding.spell.ProtegoSpell;
import tc.magiccraft.content.wizarding.spell.ReparoSpell;
import tc.magiccraft.content.wizarding.spell.StupefySpell;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellRegistry;

public final class WizardingSpells {
    private static final SpellRegistry REGISTRY = new SpellRegistry();

    public static final Identifier LUMOS = add("lumos", new LumosSpell());
    public static final Identifier WINGARDIUM_LEVIOSA = add("wingardium_leviosa", new LevitationSpell());
    public static final Identifier EXPELLIARMUS = add("expelliarmus", new ExpelliarmusSpell());
    public static final Identifier STUPEFY = add("stupefy", new StupefySpell());
    public static final Identifier PROTEGO = add("protego", new ProtegoSpell());
    public static final Identifier ACCIO = add("accio", new AccioSpell());
    public static final Identifier INCENDIO = add("incendio", new IncendioSpell());
    public static final Identifier GLACIUS = add("glacius", new GlaciusSpell());
    public static final Identifier BOMBARDA = add("bombarda", new BombardaSpell());
    public static final Identifier DIFFINDO = add("diffindo", new DiffindoSpell());
    public static final Identifier DEPULSO = add("depulso", new DepulsoSpell());
    public static final Identifier EPISKEY = add("episkey", new EpiskeySpell());
    public static final Identifier ARRESTO_MOMENTUM = add("arresto_momentum", new ArrestoMomentumSpell());
    public static final Identifier APPARATE = add("apparate", new ApparateSpell());
    public static final Identifier DEFODIO = add("defodio", new DefodioSpell());
    public static final Identifier AGUAMENTI = add("aguamenti", new AguamentiSpell());
    public static final Identifier HERBIVICUS = add("herbivicus", new HerbivicusSpell());
    public static final Identifier REPARO = add("reparo", new ReparoSpell());
    /** Every spell of this pack, in the order they are listed to players. */
    public static final List<Identifier> ALL = REGISTRY.all();

    private WizardingSpells() {
    }

    /** Registers the spells and gives each one its section in the server config. */
    public static void register(IEventBus modEventBus) {
        REGISTRY.register(modEventBus);
    }

    public static Spell get(Identifier id) {
        return REGISTRY.get(id);
    }

    private static Identifier add(String name, Spell spell) {
        return REGISTRY.add(name, spell);
    }
}
