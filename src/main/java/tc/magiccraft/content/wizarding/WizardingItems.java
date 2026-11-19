package tc.magiccraft.content.wizarding;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.item.EclipseOfferingItem;
import tc.magiccraft.content.wizarding.item.EssenceOfDittanyItem;
import tc.magiccraft.content.wizarding.item.ScreamingMandrakeItem;
import tc.magiccraft.content.wizarding.item.SimpleTooltipBlockItem;
import tc.magiccraft.content.wizarding.item.SimpleTooltipItem;
import tc.magiccraft.content.wizarding.item.TrollBaitItem;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicItems;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.item.WandAffix;
import tc.magiccraft.core.item.WandCore.AttributeBonus;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.StatModifier;

public final class WizardingItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TcMagic.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TcMagic.MODID);

    private static final List<AttributeBonus> TIER_2_BONUSES = List.of(
            powerBonus(0.25));
    private static final List<AttributeBonus> TIER_3_BONUSES = List.of(
            powerBonus(0.50), cooldownBonus(0.05));
    private static final List<AttributeBonus> TIER_4_BONUSES = List.of(
            powerBonus(0.80), cooldownBonus(0.10));
    private static final List<AttributeBonus> TIER_5_BONUSES = List.of(
            powerBonus(1.20), cooldownBonus(0.15));
    private static final List<AttributeBonus> ELDER_BONUSES = List.of(
            powerBonus(1.20),
            cooldownBonus(0.15),
            new AttributeBonus(MagicAttributes.CRIT_CHANCE, 0.10, AttributeModifier.Operation.ADD_VALUE));

    public static final DeferredItem<WandItem> NOVICE_WAND = wand("novice_wand", 1, List.of());
    public static final DeferredItem<WandItem> APPRENTICE_STAFF = wand("apprentice_staff", 2, TIER_2_BONUSES);
    public static final DeferredItem<WandItem> RUNED_STAFF = wand("runed_staff", 3, TIER_3_BONUSES);
    public static final DeferredItem<WandItem> UMBRAL_STAFF = wand("umbral_staff", 4, TIER_4_BONUSES);
    public static final DeferredItem<WandItem> ARCHMAGE_STAFF = wand("archmage_staff", 5, TIER_5_BONUSES);
    public static final List<DeferredItem<WandItem>> WANDS = List.of(
            NOVICE_WAND, APPRENTICE_STAFF, RUNED_STAFF, UMBRAL_STAFF, ARCHMAGE_STAFF);

    public static final DeferredItem<WandItem> PROSPECTOR_STAFF = affixWand(
            "prospector_staff", 2, Rarity.UNCOMMON, TIER_2_BONUSES,
            new WandAffix(Set.of(SpellTags.GATHERING), List.of(
                    StatModifier.multiply(SpellStat.COOLDOWN, -0.30),
                    StatModifier.multiply(SpellStat.RANGE, 0.25))));
    public static final DeferredItem<WandItem> EMBER_STAFF = affixWand(
            "ember_staff", 3, Rarity.RARE, TIER_3_BONUSES,
            new WandAffix(Set.of(SpellTags.FIRE), List.of(
                    StatModifier.multiply(SpellStat.POWER, 0.30))));
    public static final DeferredItem<WandItem> FROSTWHISPER_STAFF = affixWand(
            "frostwhisper_staff", 3, Rarity.RARE, TIER_3_BONUSES,
            new WandAffix(Set.of(SpellTags.ICE), List.of(
                    StatModifier.multiply(SpellStat.POWER, 0.20),
                    StatModifier.multiply(SpellStat.DURATION, 0.40))));
    public static final DeferredItem<WandItem> TROLLBONE_STAFF = affixWand(
            "trollbone_staff", 4, Rarity.RARE, TIER_4_BONUSES,
            new WandAffix(Set.of(SpellTags.CONTROL), List.of(
                    StatModifier.multiply(SpellStat.DURATION, 0.30),
                    StatModifier.multiply(SpellStat.RADIUS, 0.30))));
    public static final DeferredItem<WandItem> ECLIPSE_STAFF = affixWand(
            "eclipse_staff", 5, Rarity.EPIC, TIER_5_BONUSES,
            new WandAffix(Set.of(SpellTags.SHADOW, SpellTags.ARCANE), List.of(
                    StatModifier.multiply(SpellStat.POWER, 0.25))));
    public static final DeferredItem<WandItem> ELDER_WAND = affixWand(
            "elder_wand", 5, Rarity.EPIC, ELDER_BONUSES,
            new WandAffix(Set.of(), List.of(
                    StatModifier.multiply(SpellStat.COOLDOWN, -0.15))));
    public static final List<DeferredItem<WandItem>> AFFIX_WANDS = List.of(
            PROSPECTOR_STAFF, EMBER_STAFF, FROSTWHISPER_STAFF, TROLLBONE_STAFF, ECLIPSE_STAFF, ELDER_WAND);
    public static final List<DeferredItem<WandItem>> ALL_WANDS = List.of(
            NOVICE_WAND, APPRENTICE_STAFF, RUNED_STAFF, UMBRAL_STAFF, ARCHMAGE_STAFF,
            PROSPECTOR_STAFF, EMBER_STAFF, FROSTWHISPER_STAFF, TROLLBONE_STAFF, ECLIPSE_STAFF, ELDER_WAND);

    public static final Map<DeferredItem<WandItem>, Identifier> FACTORY_CORES = Map.of(
            EMBER_STAFF, WandCores.PHOENIX_FEATHER,
            FROSTWHISPER_STAFF, WandCores.UNICORN_HAIR,
            TROLLBONE_STAFF, WandCores.TROLL_WHISKER,
            ECLIPSE_STAFF, WandCores.THESTRAL_TAIL_HAIR,
            ELDER_WAND, WandCores.THESTRAL_TAIL_HAIR);

    public static final DeferredItem<SimpleTooltipItem> APPRENTICE_STAFF_BLANK = staffBlank("apprentice_staff_blank", Rarity.COMMON);
    public static final DeferredItem<SimpleTooltipItem> RUNED_STAFF_BLANK = staffBlank("runed_staff_blank", Rarity.COMMON);
    public static final DeferredItem<SimpleTooltipItem> UMBRAL_STAFF_BLANK = staffBlank("umbral_staff_blank", Rarity.UNCOMMON);
    public static final DeferredItem<SimpleTooltipItem> ARCHMAGE_STAFF_BLANK = staffBlank("archmage_staff_blank", Rarity.RARE);
    public static final List<DeferredItem<SimpleTooltipItem>> STAFF_BLANKS = List.of(
            APPRENTICE_STAFF_BLANK, RUNED_STAFF_BLANK, UMBRAL_STAFF_BLANK, ARCHMAGE_STAFF_BLANK);

    public static final DeferredItem<SimpleTooltipItem> MOONDEW_DROP = material("moondew_drop", Rarity.COMMON);
    public static final DeferredItem<SimpleTooltipItem> DITTANY_LEAF = material("dittany_leaf", Rarity.COMMON);
    public static final DeferredItem<SimpleTooltipItem> MANDRAKE_ROOT = material("mandrake_root", Rarity.COMMON);
    public static final DeferredItem<SimpleTooltipItem> TENTACULA_LEAF = material("tentacula_leaf", Rarity.COMMON);
    public static final DeferredItem<SimpleTooltipItem> PIXIE_WING = material("pixie_wing", Rarity.COMMON);
    public static final DeferredItem<SimpleTooltipItem> MOONSTONE = material("moonstone", Rarity.UNCOMMON);
    public static final DeferredItem<SimpleTooltipItem> DEMENTOR_SHROUD = material("dementor_shroud", Rarity.UNCOMMON);
    public static final DeferredItem<SimpleTooltipItem> TROLL_TUSK = material("troll_tusk", Rarity.UNCOMMON);
    public static final DeferredItem<SimpleTooltipItem> TROLL_WHISKER = material("troll_whisker", Rarity.UNCOMMON);
    public static final DeferredItem<SimpleTooltipItem> ECLIPSE_CORE = material("eclipse_core", Rarity.RARE);
    public static final List<DeferredItem<SimpleTooltipItem>> MATERIALS = List.of(
            MOONDEW_DROP, DITTANY_LEAF, MANDRAKE_ROOT, TENTACULA_LEAF, PIXIE_WING,
            MOONSTONE, DEMENTOR_SHROUD, TROLL_TUSK, TROLL_WHISKER, ECLIPSE_CORE);

    public static final DeferredItem<EssenceOfDittanyItem> ESSENCE_OF_DITTANY = ITEMS.registerItem(
            "essence_of_dittany",
            EssenceOfDittanyItem::new,
            EssenceOfDittanyItem::createProperties);
    public static final DeferredItem<ScreamingMandrakeItem> SCREAMING_MANDRAKE = ITEMS.registerItem(
            "screaming_mandrake",
            ScreamingMandrakeItem::new,
            ScreamingMandrakeItem::createProperties);
    public static final DeferredItem<TrollBaitItem> TROLL_BAIT = ITEMS.registerItem(
            "troll_bait",
            TrollBaitItem::new,
            TrollBaitItem::createProperties);
    public static final DeferredItem<EclipseOfferingItem> ECLIPSE_OFFERING = ITEMS.registerItem(
            "eclipse_offering",
            EclipseOfferingItem::new,
            EclipseOfferingItem::createProperties);
    public static final DeferredItem<SimpleTooltipBlockItem> ECLIPSE_ALTAR = ITEMS.registerItem(
            "eclipse_altar",
            properties -> new SimpleTooltipBlockItem(
                    WizardingBlocks.ECLIPSE_ALTAR.get(), properties, "tooltip.tcmagic.eclipse_altar"),
            Item.Properties::useBlockDescriptionPrefix);

    public static final DeferredItem<SimpleTooltipBlockItem> MANDRAKE_SEEDLING = ITEMS.registerItem(
            "mandrake_seedling",
            properties -> new SimpleTooltipBlockItem(WizardingBlocks.MANDRAKE.get(), properties, "tooltip.tcmagic.mandrake_seedling"));
    public static final DeferredItem<SimpleTooltipBlockItem> DITTANY = ITEMS.registerItem(
            "dittany",
            properties -> new SimpleTooltipBlockItem(WizardingBlocks.DITTANY.get(), properties, "tooltip.tcmagic.dittany"),
            Item.Properties::useBlockDescriptionPrefix);
    public static final DeferredItem<SimpleTooltipBlockItem> TENTACULA_SEEDS = ITEMS.registerItem(
            "tentacula_seeds",
            properties -> new SimpleTooltipBlockItem(WizardingBlocks.VENOMOUS_TENTACULA.get(), properties, "tooltip.tcmagic.tentacula_seeds"));
    public static final DeferredItem<SimpleTooltipBlockItem> MOONDEW = ITEMS.registerItem(
            "moondew",
            properties -> new SimpleTooltipBlockItem(WizardingBlocks.MOONDEW.get(), properties, "tooltip.tcmagic.moondew"),
            Item.Properties::useBlockDescriptionPrefix);
    public static final List<DeferredItem<SimpleTooltipBlockItem>> PLANT_SEEDS = List.of(
            MANDRAKE_SEEDLING, DITTANY, TENTACULA_SEEDS, MOONDEW);

    public static final DeferredItem<SpawnEggItem> CORNISH_PIXIE_SPAWN_EGG =
            spawnEgg("cornish_pixie_spawn_egg", WizardingEntities.CORNISH_PIXIE);
    public static final DeferredItem<SpawnEggItem> NIFFLER_SPAWN_EGG =
            spawnEgg("niffler_spawn_egg", WizardingEntities.NIFFLER);
    public static final DeferredItem<SpawnEggItem> DEMENTOR_SPAWN_EGG =
            spawnEgg("dementor_spawn_egg", WizardingEntities.DEMENTOR);
    public static final DeferredItem<SpawnEggItem> TROLL_SPAWN_EGG =
            spawnEgg("troll_spawn_egg", WizardingEntities.TROLL);
    public static final DeferredItem<SpawnEggItem> UMBRAL_ARCHMAGE_SPAWN_EGG =
            spawnEgg("umbral_archmage_spawn_egg", WizardingEntities.UMBRAL_ARCHMAGE);
    public static final List<DeferredItem<SpawnEggItem>> SPAWN_EGGS = List.of(
            CORNISH_PIXIE_SPAWN_EGG, NIFFLER_SPAWN_EGG, DEMENTOR_SPAWN_EGG,
            TROLL_SPAWN_EGG, UMBRAL_ARCHMAGE_SPAWN_EGG);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.tcmagic.main"))
            .icon(() -> wandStack(NOVICE_WAND.get(), WandCores.PHOENIX_FEATHER))
            .displayItems((parameters, output) -> {
                WANDS.forEach(wand -> WandCores.ALL.forEach(core -> output.accept(wandStack(wand.get(), core))));
                AFFIX_WANDS.forEach(wand -> output.accept(defaultStack(wand)));
                STAFF_BLANKS.forEach(blank -> output.accept(blank.get()));
                MATERIALS.forEach(item -> output.accept(item.get()));
                output.accept(ESSENCE_OF_DITTANY.get());
                output.accept(SCREAMING_MANDRAKE.get());
                output.accept(TROLL_BAIT.get());
                output.accept(ECLIPSE_OFFERING.get());
                output.accept(MagicItems.ARCANE_INSIGHT.get());
                output.accept(ECLIPSE_ALTAR.get());
                PLANT_SEEDS.forEach(seed -> output.accept(seed.get()));
                SPAWN_EGGS.forEach(egg -> output.accept(egg.get()));
                MagicRegistries.SPELLS.keySet().stream()
                        .filter(id -> id.getNamespace().equals(TcMagic.MODID))
                        .forEach(spell -> output.accept(MagicItems.spellBook(spell)));
            })
            .build());

    private WizardingItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.addAlias(TcMagic.id("holly_wand"), TcMagic.id("novice_wand"));
        ITEMS.addAlias(TcMagic.id("vine_wand"), TcMagic.id("novice_wand"));
        ITEMS.addAlias(TcMagic.id("hawthorn_wand"), TcMagic.id("novice_wand"));
        ITEMS.register(modEventBus);
        TABS.register(modEventBus);
    }

    /** A wand or staff of the given tier made with the given core. */
    public static ItemStack wandStack(Item wand, Identifier core) {
        return WandItem.withCore(new ItemStack(wand), core);
    }

    /** An affix wand with its factory core, or coreless when it ships without one. */
    public static ItemStack defaultStack(DeferredItem<WandItem> wand) {
        Identifier core = FACTORY_CORES.get(wand);
        return core != null ? wandStack(wand.get(), core) : new ItemStack(wand.get());
    }

    private static AttributeBonus powerBonus(double amount) {
        return new AttributeBonus(MagicAttributes.SPELL_POWER, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static AttributeBonus cooldownBonus(double amount) {
        return new AttributeBonus(MagicAttributes.COOLDOWN_REDUCTION, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    private static DeferredItem<WandItem> wand(String name, int tier, List<AttributeBonus> bonuses) {
        return ITEMS.registerItem(
                name,
                properties -> new WandItem(properties, tier),
                properties -> WandItem.wandProperties(properties, bonuses));
    }

    private static DeferredItem<WandItem> affixWand(
            String name,
            int equivalentTier,
            Rarity rarity,
            List<AttributeBonus> bonuses,
            WandAffix affix) {
        return ITEMS.registerItem(
                name,
                properties -> new WandItem(properties, equivalentTier, Optional.of(affix)),
                properties -> WandItem.wandProperties(properties.rarity(rarity), bonuses));
    }

    private static DeferredItem<SimpleTooltipItem> staffBlank(String name, Rarity rarity) {
        return ITEMS.registerItem(
                name,
                SimpleTooltipItem::new,
                properties -> properties.stacksTo(1).rarity(rarity));
    }

    private static DeferredItem<SimpleTooltipItem> material(String name, Rarity rarity) {
        return ITEMS.registerItem(
                name,
                SimpleTooltipItem::new,
                properties -> properties.rarity(rarity));
    }

    private static DeferredItem<SpawnEggItem> spawnEgg(String name, Supplier<? extends EntityType<?>> entityType) {
        return ITEMS.registerItem(
                name,
                SpawnEggItem::new,
                properties -> properties.spawnEgg(entityType.get()));
    }
}
