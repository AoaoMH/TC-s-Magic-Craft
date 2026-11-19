package tc.magiccraft.content.wizarding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import tc.magiccraft.TcMagic;
import tc.magiccraft.TcMagicTest;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicItems;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.item.WandAffix;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.item.WandBasicAttack.BasicAttackEffect;
import tc.magiccraft.core.item.WandCore;
import tc.magiccraft.core.item.WandCore.AttributeBonus;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.StatModifier;

/**
 * Verifies wand tiers, wand cores, legacy item aliases, tooltips, recipe parsing/uniqueness,
 * creative tab contents, and {@code docs/wands.md} parity.
 */
class WandSystemTest {
    private static final Pattern PERCENT_PATTERN = Pattern.compile("([+-]?\\d+(?:\\.\\d+)?)%");
    private static final List<String> TIER_ITEMS = List.of(
            "novice_wand",
            "apprentice_staff",
            "runed_staff",
            "umbral_staff",
            "archmage_staff");

    @BeforeAll
    static void bindDefaultComponents() {
        TcMagicTest.ensureDefaultComponentsBound();
    }

    @Test
    void sixCoresAreRegisteredWithExpectedDesignValues() {
        assertEquals(6, WandCores.ALL.size());
        assertEquals(Set.copyOf(WandCores.ALL), MagicRegistries.WAND_CORES.keySet());

        assertCore(
                WandCores.PHOENIX_FEATHER, 2.0F, 6, 24.0, BasicAttackEffect.IGNITE, 60, 1, 0.0, 0.0,
                SpellTags.FIRE,
                MagicAttributes.CRIT_CHANCE, 0.05, AttributeModifier.Operation.ADD_VALUE);
        assertCore(
                WandCores.UNICORN_HAIR, 3.0F, 9, 28.0, BasicAttackEffect.SLOWNESS, 20, 1, 0.0, 0.0,
                SpellTags.ICE,
                MagicAttributes.EFFECT_DURATION, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        assertCore(
                WandCores.DRAGON_HEARTSTRING, 5.5F, 16, 24.0, BasicAttackEffect.KNOCKBACK, 0, 1, 0.0, 0.0,
                SpellTags.ARCANE,
                MagicAttributes.SPELL_POWER, 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        assertCore(
                WandCores.THESTRAL_TAIL_HAIR, 3.0F, 12, 24.0, BasicAttackEffect.PIERCE, 0, 3, 0.0, 0.0,
                SpellTags.SHADOW,
                MagicAttributes.CAST_RANGE, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        assertCore(
                WandCores.THUNDERBIRD_TAIL_FEATHER, 2.5F, 10, 24.0, BasicAttackEffect.CHAIN, 0, 1, 4.0, 0.60,
                SpellTags.LIGHTNING,
                MagicAttributes.EFFECT_AREA, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        assertCore(
                WandCores.TROLL_WHISKER, 4.5F, 14, 20.0, BasicAttackEffect.SPLASH, 0, 1, 2.0, 0.50,
                SpellTags.EARTH,
                MagicAttributes.EFFECT_AREA, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        assertEquals(3.0F, WandBasicAttack.DEFAULT.damage());
        assertEquals(10, WandBasicAttack.DEFAULT.cooldownTicks());
        assertEquals(24.0, WandBasicAttack.DEFAULT.range());
        assertEquals(BasicAttackEffect.NONE, WandBasicAttack.DEFAULT.effect());
    }

    @Test
    void sixAffixWandsHaveExpectedBonusesAndAffixes() {
        assertEquals(6, WizardingItems.AFFIX_WANDS.size());
        assertEquals(11, WizardingItems.ALL_WANDS.size());

        assertAffixWand(
                WizardingItems.PROSPECTOR_STAFF.get(), 2, 0.25, 0.0, 0.0,
                Set.of(SpellTags.GATHERING),
                List.of(StatModifier.multiply(SpellStat.COOLDOWN, -0.30), StatModifier.multiply(SpellStat.RANGE, 0.25)));
        assertAffixWand(
                WizardingItems.EMBER_STAFF.get(), 3, 0.50, 0.05, 0.0,
                Set.of(SpellTags.FIRE),
                List.of(StatModifier.multiply(SpellStat.POWER, 0.30)));
        assertAffixWand(
                WizardingItems.FROSTWHISPER_STAFF.get(), 3, 0.50, 0.05, 0.0,
                Set.of(SpellTags.ICE),
                List.of(StatModifier.multiply(SpellStat.POWER, 0.20), StatModifier.multiply(SpellStat.DURATION, 0.40)));
        assertAffixWand(
                WizardingItems.TROLLBONE_STAFF.get(), 4, 0.80, 0.10, 0.0,
                Set.of(SpellTags.CONTROL),
                List.of(StatModifier.multiply(SpellStat.DURATION, 0.30), StatModifier.multiply(SpellStat.RADIUS, 0.30)));
        assertAffixWand(
                WizardingItems.ECLIPSE_STAFF.get(), 5, 1.20, 0.15, 0.0,
                Set.of(SpellTags.SHADOW, SpellTags.ARCANE),
                List.of(StatModifier.multiply(SpellStat.POWER, 0.25)));
        assertAffixWand(
                WizardingItems.ELDER_WAND.get(), 5, 1.20, 0.15, 0.10,
                Set.of(),
                List.of(StatModifier.multiply(SpellStat.COOLDOWN, -0.15)));

        WandAffix elderAffix = WizardingItems.ELDER_WAND.get().affix().orElseThrow();
        assertTrue(elderAffix.appliesTo(Set.of()));
        assertTrue(elderAffix.appliesTo(Set.of(SpellTags.COMBAT)));
        WandAffix eclipseAffix = WizardingItems.ECLIPSE_STAFF.get().affix().orElseThrow();
        assertTrue(eclipseAffix.appliesTo(Set.of(SpellTags.SHADOW)));
        assertTrue(eclipseAffix.appliesTo(Set.of(SpellTags.ARCANE)));
        assertFalse(eclipseAffix.appliesTo(Set.of(SpellTags.FIRE)));
    }

    @Test
    void legacyWoodWandIdsResolveToNoviceWandAndPreserveCore() {
        RegistryOps<JsonElement> ops = RegistryOps.create(
                JsonOps.INSTANCE,
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        for (String legacyPath : List.of("holly_wand", "vine_wand", "hawthorn_wand")) {
            Identifier legacyId = TcMagic.id(legacyPath);
            assertEquals(WizardingItems.NOVICE_WAND.get(), BuiltInRegistries.ITEM.getValue(legacyId));

            JsonObject json = new JsonObject();
            json.addProperty("id", legacyId.toString());
            json.addProperty("count", 1);
            JsonObject components = new JsonObject();
            components.addProperty("tcmagic:wand_core", WandCores.DRAGON_HEARTSTRING.toString());
            json.add("components", components);

            ItemStack decoded = ItemStack.CODEC.parse(ops, json).getOrThrow();
            assertEquals(WizardingItems.NOVICE_WAND.get(), decoded.getItem());
            assertEquals(Optional.of(WandCores.DRAGON_HEARTSTRING), WandItem.core(decoded));
        }
    }

    @Test
    void runedStaffWithPhoenixFeatherShowsExpectedTooltipDetails() throws IOException {
        JsonObject english = TcMagicTest.loadLanguage("en_us");
        ItemStack wand = WizardingItems.wandStack(WizardingItems.RUNED_STAFF.get(), WandCores.PHOENIX_FEATHER);
        List<String> lines = wand.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL).stream()
                .map(line -> renderText(line, english))
                .toList();
        String joined = String.join("\n", lines);

        assertTrue(joined.contains("Tier 3"), joined);
        assertTrue(joined.contains("Phoenix Feather"), joined);
        assertTrue(joined.contains("+50% Spell Power"), joined);
        assertTrue(joined.contains("+5% Cooldown Reduction"), joined);
        assertTrue(joined.contains("+5% Critical Chance"), joined);
        assertTrue(joined.contains("2 dmg"), joined);
        assertTrue(joined.contains("0.3s"), joined);
        assertTrue(joined.contains("Ignite (3s)"), joined);
        assertTrue(joined.contains("Fire Element"), joined);

        JsonObject chinese = TcMagicTest.loadLanguage("zh_cn");
        String chineseJoined = wand.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL).stream()
                .map(line -> renderText(line, chinese))
                .collect(java.util.stream.Collectors.joining("\n"));
        assertTrue(chineseJoined.contains("阶级 3"), chineseJoined);
        assertTrue(chineseJoined.contains("凤凰羽毛"), chineseJoined);
        assertTrue(chineseJoined.contains("+50% 咒语强度"), chineseJoined);
        assertTrue(chineseJoined.contains("+5% 冷却缩减"), chineseJoined);
        assertTrue(chineseJoined.contains("+5% 暴击几率"), chineseJoined);
        assertTrue(chineseJoined.contains("点燃"), chineseJoined);
        assertTrue(chineseJoined.contains("火元素"), chineseJoined);
    }

    @Test
    void affixWandsShowEquivalentTierAffixAndBasicAttackElementInTooltips() throws IOException {
        JsonObject english = TcMagicTest.loadLanguage("en_us");
        JsonObject chinese = TcMagicTest.loadLanguage("zh_cn");

        ItemStack ember = WizardingItems.defaultStack(WizardingItems.EMBER_STAFF);
        String emberEn = ember.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL).stream()
                .map(line -> renderText(line, english))
                .collect(java.util.stream.Collectors.joining("\n"));
        String emberZh = ember.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL).stream()
                .map(line -> renderText(line, chinese))
                .collect(java.util.stream.Collectors.joining("\n"));
        assertTrue(emberEn.contains("Equivalent to Tier 3"), emberEn);
        assertTrue(emberEn.contains("Spells with Fire tag: Power +30%"), emberEn);
        assertTrue(emberEn.contains("Fire Element"), emberEn);
        assertTrue(emberZh.contains("相当于第 3 阶"), emberZh);
        assertTrue(emberZh.contains("带火标记的咒语：威力 +30%"), emberZh);
        assertTrue(emberZh.contains("火元素"), emberZh);

        ItemStack prospector = WizardingItems.defaultStack(WizardingItems.PROSPECTOR_STAFF);
        String prospectorZh = prospector.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL).stream()
                .map(line -> renderText(line, chinese))
                .collect(java.util.stream.Collectors.joining("\n"));
        assertTrue(prospectorZh.contains("相当于第 2 阶"), prospectorZh);
        assertTrue(prospectorZh.contains("带采集标记的咒语：冷却 -30%，距离 +25%"), prospectorZh);
        assertTrue(prospectorZh.contains("无元素"), prospectorZh);

        ItemStack elder = WizardingItems.defaultStack(WizardingItems.ELDER_WAND);
        String elderZh = elder.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL).stream()
                .map(line -> renderText(line, chinese))
                .collect(java.util.stream.Collectors.joining("\n"));
        assertTrue(elderZh.contains("+10% 暴击几率"), elderZh);
        assertTrue(elderZh.contains("全部咒语：冷却 -15%"), elderZh);
    }

    private static String renderText(Component component, JsonObject modLang) {
        StringBuilder out = new StringBuilder();
        if (component.getContents() instanceof TranslatableContents translatable) {
            String key = translatable.getKey();
            String pattern = modLang.has(key)
                    ? modLang.get(key).getAsString()
                    : Language.getInstance().getOrDefault(key, translatable.getFallback() != null ? translatable.getFallback() : key);
            Object[] renderedArgs = Arrays.stream(translatable.getArgs())
                    .map(arg -> arg instanceof Component sub ? renderText(sub, modLang) : String.valueOf(arg))
                    .toArray();
            out.append(renderedArgs.length == 0 ? pattern : String.format(Locale.ROOT, pattern, renderedArgs));
        } else {
            component.getContents().visit(text -> {
                out.append(text);
                return Optional.empty();
            });
        }
        for (Component sibling : component.getSiblings()) {
            out.append(renderText(sibling, modLang));
        }
        return out.toString();
    }

    @Test
    void allGeneratedRecipesParseAndSpellBookIngredientsAreUnique() throws IOException {
        Path recipeDir = Path.of(System.getProperty("tcmagic.projectDir"), "src", "main", "resources", "data", "tcmagic", "recipe");
        RegistryOps<JsonElement> ops = RegistryOps.create(
                JsonOps.INSTANCE,
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));

        Set<String> fileNames = new HashSet<>();
        Map<String, String> spellBookMaterials = new HashMap<>();
        int noviceCount = 0;
        int blankCount = 0;
        int upgradeCount = 0;
        int recoreCount = 0;
        Set<String> blankAdditions = new HashSet<>();
        Set<String> recoreAdditions = new HashSet<>();
        Set<String> affixWandIds = WizardingItems.AFFIX_WANDS.stream()
                .map(wand -> wand.getId().toString())
                .collect(java.util.stream.Collectors.toSet());
        try (Stream<Path> files = Files.list(recipeDir)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                String name = file.getFileName().toString();
                fileNames.add(name);
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    Recipe<?> parsed = Recipe.CODEC.parse(ops, json).getOrThrow();
                    assertFalse(parsed.placementInfo().isImpossibleToPlace(), "unplaceable recipe: " + name);
                    String resultId = json.getAsJsonObject("result").get("id").getAsString();
                    assertFalse(MagicItems.ARCANE_INSIGHT.getId().toString().equals(resultId),
                            "arcane_insight must not be craftable: " + name);
                    if (!name.startsWith("recore_")) {
                        assertFalse(affixWandIds.contains(resultId),
                                "affix wand must only appear as result of recore recipes: " + name);
                    }
                    if (name.startsWith("novice_wand_")) {
                        assertTrue(parsed instanceof ShapedRecipe, "novice wand must be shaped: " + name);
                        noviceCount++;
                    } else if (name.endsWith("_staff_blank.json")) {
                        assertTrue(parsed instanceof ShapedRecipe, "staff blank must be shaped: " + name);
                        blankCount++;
                    } else if (name.startsWith("upgrade_")) {
                        assertTrue(parsed instanceof SmithingTransformRecipe, "upgrade must be smithing: " + name);
                        assertFalse(json.has("template"), "upgrade must have no template: " + name);
                        blankAdditions.add(json.get("addition").getAsString());
                        upgradeCount++;
                    } else if (name.startsWith("recore_")) {
                        assertTrue(parsed instanceof SmithingTransformRecipe, "recore must be smithing: " + name);
                        recoreAdditions.add(json.get("addition").getAsString());
                        recoreCount++;
                    }
                    if (name.startsWith("spell_book_")) {
                        List<String> ingredients = json.getAsJsonArray("ingredients").asList().stream()
                                .map(JsonElement::getAsString)
                                .filter(ingredient -> !"minecraft:book".equals(ingredient))
                                .toList();
                        assertEquals(1, ingredients.size(), "spell book recipe should have 1 unique material: " + name);
                        String material = ingredients.getFirst();
                        String previous = spellBookMaterials.put(material, name);
                        assertTrue(previous == null, "duplicate spell book material " + material + " in " + previous + " and " + name);
                    }
                }
            }
        }

        for (Identifier coreId : WandCores.ALL) {
            boolean expectedNovice = !coreId.equals(WandCores.TROLL_WHISKER);
            assertEquals(expectedNovice, fileNames.contains("novice_wand_" + coreId.getPath() + ".json"),
                    "novice recipe expectation for " + coreId);
        }
        for (int index = 1; index < TIER_ITEMS.size(); index++) {
            assertTrue(fileNames.contains("upgrade_" + TIER_ITEMS.get(index) + ".json"), "missing upgrade for " + TIER_ITEMS.get(index));
        }
        for (var blank : WizardingItems.STAFF_BLANKS) {
            assertTrue(fileNames.contains(blank.getId().getPath() + ".json"), "missing blank recipe for " + blank.getId());
        }
        for (var wand : WizardingItems.ALL_WANDS) {
            for (Identifier coreId : WandCores.ALL) {
                assertTrue(fileNames.contains("recore_" + wand.getId().getPath() + "_" + coreId.getPath() + ".json"),
                        "missing recore for " + wand.getId() + " " + coreId);
            }
        }
        assertEquals(5, noviceCount);
        assertEquals(4, blankCount);
        assertEquals(4, upgradeCount);
        assertEquals(66, recoreCount);
        assertTrue(java.util.Collections.disjoint(blankAdditions, recoreAdditions),
                "staff blanks and core materials must not intersect");
        assertEquals(26, spellBookMaterials.size());
    }

    @Test
    void creativeTabContainsAllWandsBlanksMaterialsConsumablesAndSpellBooks() {
        List<ItemStack> items = TcMagicTest.creativeTabItems();
        long wandCount = items.stream().filter(stack -> stack.getItem() instanceof WandItem).count();
        long blankCount = WizardingItems.STAFF_BLANKS.stream()
                .filter(blank -> items.stream().anyMatch(stack -> stack.is(blank.get())))
                .count();
        long bookCount = items.stream().filter(stack -> stack.is(MagicItems.SPELL_BOOK.get())).count();
        long insightCount = items.stream().filter(stack -> stack.is(MagicItems.ARCANE_INSIGHT.get())).count();
        long registeredModSpells = MagicRegistries.SPELLS.keySet().stream()
                .filter(id -> id.getNamespace().equals(TcMagic.MODID))
                .count();

        assertEquals(36L, wandCount);
        assertEquals(4L, blankCount);
        assertEquals(registeredModSpells, bookCount);
        assertEquals(1L, insightCount);
        long materialCount = WizardingItems.MATERIALS.stream()
                .filter(material -> items.stream().anyMatch(stack -> stack.is(material.get())))
                .count();
        long dittanyCount = items.stream().filter(stack -> stack.is(WizardingItems.ESSENCE_OF_DITTANY.get())).count();
        long mandrakeCount = items.stream().filter(stack -> stack.is(WizardingItems.SCREAMING_MANDRAKE.get())).count();
        long trollBaitCount = items.stream().filter(stack -> stack.is(WizardingItems.TROLL_BAIT.get())).count();
        long eclipseOfferingCount = items.stream().filter(stack -> stack.is(WizardingItems.ECLIPSE_OFFERING.get())).count();
        long eclipseAltarCount = items.stream().filter(stack -> stack.is(WizardingItems.ECLIPSE_ALTAR.get())).count();
        long plantSeedCount = WizardingItems.PLANT_SEEDS.stream()
                .filter(seed -> items.stream().anyMatch(stack -> stack.is(seed.get())))
                .count();
        long spawnEggCount = WizardingItems.SPAWN_EGGS.stream()
                .filter(egg -> items.stream().anyMatch(stack -> stack.is(egg.get())))
                .count();
        assertEquals(10L, materialCount);
        assertEquals(1L, dittanyCount);
        assertEquals(1L, mandrakeCount);
        assertEquals(1L, trollBaitCount);
        assertEquals(1L, eclipseOfferingCount);
        assertEquals(1L, eclipseAltarCount);
        assertEquals(4L, plantSeedCount);
        assertEquals(WizardingItems.SPAWN_EGGS.size(), spawnEggCount);
        assertEquals(36L + 4L + 10L + 5L + 1L + 4L + WizardingItems.SPAWN_EGGS.size() + registeredModSpells, items.size());
    }

    @Test
    void wandsDocTablesMatchCodeValues() throws IOException {
        List<String> lines = Files.readAllLines(Path.of(System.getProperty("tcmagic.projectDir"), "docs", "wands.md"));
        Map<Identifier, Item> itemsById = Map.of(
                WizardingItems.NOVICE_WAND.getId(), WizardingItems.NOVICE_WAND.get(),
                WizardingItems.APPRENTICE_STAFF.getId(), WizardingItems.APPRENTICE_STAFF.get(),
                WizardingItems.RUNED_STAFF.getId(), WizardingItems.RUNED_STAFF.get(),
                WizardingItems.UMBRAL_STAFF.getId(), WizardingItems.UMBRAL_STAFF.get(),
                WizardingItems.ARCHMAGE_STAFF.getId(), WizardingItems.ARCHMAGE_STAFF.get());
        Map<Identifier, WandItem> affixById = WizardingItems.AFFIX_WANDS.stream()
                .collect(java.util.stream.Collectors.toMap(wand -> wand.getId(), wand -> wand.get()));

        Set<Identifier> seenTiers = new HashSet<>();
        Set<Identifier> seenAffixWands = new HashSet<>();
        Set<Identifier> seenCores = new HashSet<>();
        boolean seenDefault = false;

        for (String line : lines) {
            if (!line.startsWith("|")) {
                continue;
            }
            List<String> cells = List.of(line.split("\\|"));
            if (cells.size() >= 7 && cells.get(3).contains("`tcmagic:")) {
                Identifier itemId = Identifier.parse(cells.get(3).replace("`", "").trim());
                Item item = itemsById.get(itemId);
                assertTrue(item instanceof WandItem, "unknown wand in docs/wands.md: " + itemId);
                seenTiers.add(itemId);

                int docTier = Integer.parseInt(cells.get(1).trim());
                assertEquals(docTier, ((WandItem) item).tier());

                ItemAttributeModifiers modifiers = item.components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
                assertEquals(parsePercentCell(cells.get(4)), modifierAmount(modifiers, MagicAttributes.SPELL_POWER), 1.0E-9, "spell power for " + itemId);
                assertEquals(parsePercentCell(cells.get(5)), modifierAmount(modifiers, MagicAttributes.COOLDOWN_REDUCTION), 1.0E-9, "cdr for " + itemId);
            } else if (cells.size() >= 9 && (cells.get(2).contains("`tcmagic:") || "无杖芯".equals(cells.get(1).trim()))) {
                String idCell = cells.get(2).replace("`", "").trim();
                WandBasicAttack expectedAttack;
                double expectedBonus;
                if ("—".equals(idCell)) {
                    seenDefault = true;
                    expectedAttack = WandBasicAttack.DEFAULT;
                    expectedBonus = 0.0;
                } else {
                    Identifier coreId = Identifier.parse(idCell);
                    seenCores.add(coreId);
                    WandCore core = MagicRegistries.WAND_CORES.getValue(coreId);
                    expectedAttack = core.basicAttack();
                    expectedBonus = core.attributeBonuses().getFirst().amount();
                }
                assertEquals(expectedAttack.damage(), Float.parseFloat(cells.get(4).trim()), 1.0E-6, "damage for " + idCell);
                assertEquals(expectedAttack.cooldownTicks(), Integer.parseInt(cells.get(5).trim()), "cooldown for " + idCell);
                assertEquals(expectedAttack.range(), Double.parseDouble(cells.get(6).trim()), 1.0E-6, "range for " + idCell);
                assertEquals(expectedBonus, parsePercentCell(cells.get(8)), 1.0E-9, "attribute bonus for " + idCell);
            } else if (cells.size() >= 7 && cells.get(2).contains("`tcmagic:") && affixById.containsKey(Identifier.parse(cells.get(2).replace("`", "").trim()))) {
                Identifier itemId = Identifier.parse(cells.get(2).replace("`", "").trim());
                WandItem wand = affixById.get(itemId);
                seenAffixWands.add(itemId);
                assertEquals(Integer.parseInt(cells.get(3).trim()), wand.tier(), "equivalent tier for " + itemId);
            }
        }

        assertEquals(itemsById.keySet(), seenTiers);
        assertEquals(affixById.keySet(), seenAffixWands);
        assertEquals(Set.copyOf(WandCores.ALL), seenCores);
        assertTrue(seenDefault, "docs/wands.md must document coreless default basic attack");
    }

    private static void assertAffixWand(
            WandItem wand,
            int expectedTier,
            double expectedPower,
            double expectedCdr,
            double expectedCrit,
            Set<Identifier> expectedTags,
            List<StatModifier> expectedModifiers) {
        assertEquals(expectedTier, wand.tier());
        ItemAttributeModifiers modifiers = wand.components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        assertEquals(expectedPower, modifierAmount(modifiers, MagicAttributes.SPELL_POWER), 1.0E-9);
        assertEquals(expectedCdr, modifierAmount(modifiers, MagicAttributes.COOLDOWN_REDUCTION), 1.0E-9);
        assertEquals(expectedCrit, modifierAmount(modifiers, MagicAttributes.CRIT_CHANCE), 1.0E-9);
        WandAffix affix = wand.affix().orElseThrow();
        assertEquals(expectedTags, affix.tags());
        assertEquals(expectedModifiers, affix.modifiers());
    }

    private static void assertCore(
            Identifier id,
            float damage,
            int cooldownTicks,
            double range,
            BasicAttackEffect effect,
            int effectDurationTicks,
            int maxTargets,
            double chainRange,
            double chainDamageRatio,
            Identifier expectedElement,
            Holder<Attribute> bonusAttribute,
            double bonusAmount,
            AttributeModifier.Operation bonusOperation) {
        WandCore core = MagicRegistries.WAND_CORES.getValue(id);
        WandBasicAttack attack = core.basicAttack();
        assertEquals(damage, attack.damage());
        assertEquals(cooldownTicks, attack.cooldownTicks());
        assertEquals(range, attack.range());
        assertEquals(effect, attack.effect());
        assertEquals(effectDurationTicks, attack.effectDurationTicks());
        assertEquals(maxTargets, attack.maxTargets());
        assertEquals(chainRange, attack.chainRange());
        assertEquals(chainDamageRatio, attack.chainDamageRatio());
        assertEquals(Optional.of(expectedElement), core.element());
        assertEquals(List.of(new AttributeBonus(bonusAttribute, bonusAmount, bonusOperation)), core.attributeBonuses());
    }

    private static double modifierAmount(ItemAttributeModifiers modifiers, Holder<Attribute> attribute) {
        return modifiers.modifiers().stream()
                .filter(entry -> entry.attribute().equals(attribute) && entry.slot() == EquipmentSlotGroup.MAINHAND)
                .mapToDouble(entry -> entry.modifier().amount())
                .sum();
    }

    private static double parsePercentCell(String cell) {
        String trimmed = cell.trim();
        if ("—".equals(trimmed) || "无".equals(trimmed)) {
            return 0.0;
        }
        Matcher matcher = PERCENT_PATTERN.matcher(trimmed);
        assertTrue(matcher.find(), "expected percentage in cell: " + cell);
        return Double.parseDouble(matcher.group(1)) / 100.0;
    }
}
