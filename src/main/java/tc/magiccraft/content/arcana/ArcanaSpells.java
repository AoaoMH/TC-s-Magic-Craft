package tc.magiccraft.content.arcana;

import java.util.List;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import tc.magiccraft.content.arcana.spell.ArcaneMissilesSpell;
import tc.magiccraft.content.arcana.spell.ChainLightningSpell;
import tc.magiccraft.content.arcana.spell.ConjureStoneSpell;
import tc.magiccraft.content.arcana.spell.LifeDrainSpell;
import tc.magiccraft.content.arcana.spell.OreSenseSpell;
import tc.magiccraft.content.arcana.spell.SmeltSpell;
import tc.magiccraft.content.arcana.spell.StoneSkinSpell;
import tc.magiccraft.content.arcana.spell.SwiftnessSpell;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellRegistry;

/** Spell registry for the original arcane content pack. */
public final class ArcanaSpells {
    private static final SpellRegistry REGISTRY = new SpellRegistry();

    public static final Identifier CHAIN_LIGHTNING = add("chain_lightning", new ChainLightningSpell());
    public static final Identifier ARCANE_MISSILES = add("arcane_missiles", new ArcaneMissilesSpell());
    public static final Identifier LIFE_DRAIN = add("life_drain", new LifeDrainSpell());
    public static final Identifier SWIFTNESS = add("swiftness", new SwiftnessSpell());
    public static final Identifier STONE_SKIN = add("stone_skin", new StoneSkinSpell());
    public static final Identifier ORE_SENSE = add("ore_sense", new OreSenseSpell());
    public static final Identifier SMELT = add("smelt", new SmeltSpell());
    public static final Identifier CONJURE_STONE = add("conjure_stone", new ConjureStoneSpell());

    /** Every spell of this pack, in the order they are listed to players. */
    public static final List<Identifier> ALL = REGISTRY.all();

    private ArcanaSpells() {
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
