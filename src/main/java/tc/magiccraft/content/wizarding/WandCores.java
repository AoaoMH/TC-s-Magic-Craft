package tc.magiccraft.content.wizarding;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.item.WandBasicAttack.BasicAttackEffect;
import tc.magiccraft.core.item.WandCore;
import tc.magiccraft.core.item.WandCore.AttributeBonus;
import tc.magiccraft.core.spell.SpellTags;

/**
 * Registers the six wizarding wand cores along with their innate basic-attack behavior, main-hand
 * attribute bonuses, and tint colors.
 */
public final class WandCores {
    private static final DeferredRegister<WandCore> CORES = DeferredRegister.create(MagicRegistries.WAND_CORE_KEY, TcMagic.MODID);
    private static final Map<Identifier, WandCore> BY_ID = new LinkedHashMap<>();

    public static final Identifier PHOENIX_FEATHER = add("phoenix_feather", new WandCore(
            new WandBasicAttack(0xFF9633, 24.0, 2.0F, 0.15, 6, BasicAttackEffect.IGNITE, 60, 1, 0.0, 0.0, 1.45F),
            List.of(new AttributeBonus(MagicAttributes.CRIT_CHANCE, 0.05, AttributeModifier.Operation.ADD_VALUE)),
            0xC8322E,
            0xFFAA2A,
            Optional.of(SpellTags.FIRE)));

    public static final Identifier UNICORN_HAIR = add("unicorn_hair", new WandCore(
            new WandBasicAttack(0x4AA8FF, 28.0, 3.0F, 0.15, 9, BasicAttackEffect.SLOWNESS, 20, 1, 0.0, 0.0, 1.25F),
            List.of(new AttributeBonus(MagicAttributes.EFFECT_DURATION, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)),
            0xD9DEE8,
            0x7CE8FF,
            Optional.of(SpellTags.ICE)));

    public static final Identifier DRAGON_HEARTSTRING = add("dragon_heartstring", new WandCore(
            new WandBasicAttack(0xD954FF, 24.0, 5.5F, 0.85, 16, BasicAttackEffect.KNOCKBACK, 0, 1, 0.0, 0.0, 1.05F),
            List.of(new AttributeBonus(MagicAttributes.SPELL_POWER, 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)),
            0x6B3FA0,
            0xD55CFF,
            Optional.of(SpellTags.ARCANE)));

    public static final Identifier THESTRAL_TAIL_HAIR = add("thestral_tail_hair", new WandCore(
            new WandBasicAttack(0xE2ECFF, 24.0, 3.0F, 0.15, 12, BasicAttackEffect.PIERCE, 0, 3, 0.0, 0.0, 1.15F),
            List.of(new AttributeBonus(MagicAttributes.CAST_RANGE, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)),
            0x9CA7B8,
            0xE2ECFF,
            Optional.of(SpellTags.SHADOW)));

    public static final Identifier THUNDERBIRD_TAIL_FEATHER = add("thunderbird_tail_feather", new WandCore(
            new WandBasicAttack(0xFFD447, 24.0, 2.5F, 0.15, 10, BasicAttackEffect.CHAIN, 0, 1, 4.0, 0.60, 1.30F),
            List.of(new AttributeBonus(MagicAttributes.EFFECT_AREA, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)),
            0xD49B27,
            0xFFE36E,
            Optional.of(SpellTags.LIGHTNING)));

    public static final Identifier TROLL_WHISKER = add("troll_whisker", new WandCore(
            new WandBasicAttack(0xC99B4E, 20.0, 4.5F, 0.15, 14, BasicAttackEffect.SPLASH, 0, 1, 2.0, 0.50, 0.95F),
            List.of(new AttributeBonus(MagicAttributes.EFFECT_AREA, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)),
            0x7A5C32,
            0xC99B4E,
            Optional.of(SpellTags.EARTH)));

    public static final List<Identifier> ALL = List.copyOf(BY_ID.keySet());

    private WandCores() {
    }

    /** Registers all wand cores and defines their basic-attack server config entries. */
    public static void register(IEventBus modEventBus) {
        CORES.register(modEventBus);
        BY_ID.forEach((id, core) -> MagicCore.SPELL_CONFIG.defineBasicAttack(id, core.basicAttack()));
    }

    public static WandCore get(Identifier id) {
        return BY_ID.get(id);
    }

    private static Identifier add(String name, WandCore core) {
        Identifier id = TcMagic.id(name);
        CORES.register(name, () -> core);
        BY_ID.put(id, core);
        return id;
    }
}
