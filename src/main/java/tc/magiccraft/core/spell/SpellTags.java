package tc.magiccraft.core.spell;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicRegistries;

/**
 * Registers the 17 built-in functional and elemental spell tags and provides ordering helpers.
 */
public final class SpellTags {
    private static final DeferredRegister<SpellTag> REGISTRY = DeferredRegister.create(MagicRegistries.SPELL_TAG_KEY, TcMagic.MODID);

    public static final Identifier COMBAT = function("combat", 0);
    public static final Identifier CONTROL = function("control", 1);
    public static final Identifier UTILITY = function("utility", 2);
    public static final Identifier DEFENSE = function("defense", 3);
    public static final Identifier MOBILITY = function("mobility", 4);
    public static final Identifier HEALING = function("healing", 5);
    public static final Identifier GATHERING = function("gathering", 6);
    public static final Identifier ENVIRONMENT = function("environment", 7);

    public static final Identifier FIRE = element("fire", 8);
    public static final Identifier ICE = element("ice", 9);
    public static final Identifier LIGHTNING = element("lightning", 10);
    public static final Identifier WATER = element("water", 11);
    public static final Identifier EARTH = element("earth", 12);
    public static final Identifier NATURE = element("nature", 13);
    public static final Identifier ARCANE = element("arcane", 14);
    public static final Identifier LIGHT = element("light", 15);
    public static final Identifier SHADOW = element("shadow", 16);

    public static final List<Identifier> ALL = List.of(
            COMBAT, CONTROL, UTILITY, DEFENSE, MOBILITY, HEALING, GATHERING, ENVIRONMENT,
            FIRE, ICE, LIGHTNING, WATER, EARTH, NATURE, ARCANE, LIGHT, SHADOW);

    private SpellTags() {
    }

    public static void register(IEventBus modEventBus) {
        REGISTRY.register(modEventBus);
    }

    public static Optional<SpellTag> get(Identifier id) {
        return MagicRegistries.SPELL_TAGS.getOptional(id);
    }

    public static boolean exists(Identifier id) {
        return MagicRegistries.SPELL_TAGS.containsKey(id);
    }

    public static boolean hasFunctionTag(Collection<Identifier> ids) {
        return ids.stream()
                .map(SpellTags::get)
                .flatMap(Optional::stream)
                .anyMatch(SpellTag::isFunction);
    }

    public static List<Identifier> ordered(Collection<Identifier> ids) {
        return new LinkedHashSet<>(ids).stream()
                .sorted(Comparator
                        .comparingInt((Identifier id) -> get(id).map(tag -> tag.category().ordinal()).orElse(Integer.MAX_VALUE))
                        .thenComparingInt(id -> get(id).map(SpellTag::displayOrder).orElseGet(() -> {
                            int index = ALL.indexOf(id);
                            return index >= 0 ? index : Integer.MAX_VALUE;
                        }))
                        .thenComparing(Identifier::toString))
                .toList();
    }

    private static Identifier function(String path, int order) {
        return add(path, SpellTag.Category.FUNCTION, order);
    }

    private static Identifier element(String path, int order) {
        return add(path, SpellTag.Category.ELEMENT, order);
    }

    private static Identifier add(String path, SpellTag.Category category, int order) {
        REGISTRY.register(path, () -> new SpellTag(category, order));
        return TcMagic.id(path);
    }
}
