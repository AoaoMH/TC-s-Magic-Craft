package tc.magiccraft.content.wizarding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import tc.magiccraft.core.MagicItems;

/**
 * Validates Group 15 data-driven files: natural spawn modifiers, wild plant worldgen,
 * chest loot modifiers, source/usage completeness across the 10 materials and 6 affix wands,
 * and total recipe count (110).
 */
class WorldDataTest {
    private static final Path DATA_ROOT = Path.of(
            System.getProperty("tcmagic.projectDir"), "src", "main", "resources", "data");
    private static final Path TCMAGIC_DATA = DATA_ROOT.resolve("tcmagic");

    private record SpawnSpec(String file, String entity, int weight, int minCount, int maxCount, List<String> biomes) {
    }

    private record WildPlantSpec(
            String name,
            String blockId,
            Map<String, String> properties,
            List<String> biomes,
            boolean usesHeightRange) {
    }

    @Test
    void naturalSpawnModifiersMatchCatalogAndExcludeBosses() throws IOException {
        List<SpawnSpec> expected = List.of(
                new SpawnSpec(
                        "spawn_cornish_pixie.json",
                        "tcmagic:cornish_pixie",
                        40,
                        3,
                        5,
                        List.of(
                                "minecraft:forest",
                                "minecraft:birch_forest",
                                "minecraft:old_growth_birch_forest",
                                "minecraft:dark_forest",
                                "minecraft:flower_forest")),
                new SpawnSpec(
                        "spawn_niffler.json",
                        "tcmagic:niffler",
                        6,
                        1,
                        2,
                        List.of(
                                "minecraft:plains",
                                "minecraft:sunflower_plains",
                                "minecraft:meadow",
                                "minecraft:savanna",
                                "minecraft:savanna_plateau")),
                new SpawnSpec(
                        "spawn_dementor.json",
                        "tcmagic:dementor",
                        8,
                        1,
                        1,
                        List.of(
                                "minecraft:snowy_taiga",
                                "minecraft:frozen_peaks",
                                "minecraft:jagged_peaks",
                                "minecraft:snowy_slopes",
                                "minecraft:swamp",
                                "minecraft:mangrove_swamp",
                                "minecraft:dark_forest")));

        Path modifierDir = TCMAGIC_DATA.resolve("neoforge/biome_modifier");
        List<String> spawnFiles;
        try (Stream<Path> files = Files.list(modifierDir)) {
            spawnFiles = files
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.startsWith("spawn_"))
                    .sorted()
                    .toList();
        }
        assertEquals(
                expected.stream().map(SpawnSpec::file).sorted().toList(),
                spawnFiles,
                "no boss spawn biome modifiers should exist");

        for (SpawnSpec spec : expected) {
            JsonObject json = readJson(modifierDir.resolve(spec.file()));
            assertEquals("neoforge:add_spawns", json.get("type").getAsString(), spec.file());
            assertEquals(spec.biomes(), toStringList(json.getAsJsonArray("biomes")), spec.file());
            JsonArray spawners = json.getAsJsonArray("spawners");
            assertEquals(1, spawners.size(), spec.file());
            JsonObject spawner = spawners.get(0).getAsJsonObject();
            assertEquals(spec.entity(), spawner.get("type").getAsString(), spec.file());
            assertEquals(spec.weight(), spawner.get("weight").getAsInt(), spec.file());
            assertEquals(spec.minCount(), spawner.get("minCount").getAsInt(), spec.file());
            assertEquals(spec.maxCount(), spawner.get("maxCount").getAsInt(), spec.file());
        }
    }

    @Test
    void wildPlantFeaturesAndBiomeModifiersMatchCatalog() throws IOException {
        List<WildPlantSpec> expected = List.of(
                new WildPlantSpec(
                        "wild_mandrake",
                        "tcmagic:mandrake",
                        Map.of("age", "3", "wild", "true"),
                        List.of("minecraft:swamp", "minecraft:mangrove_swamp", "minecraft:dark_forest", "minecraft:lush_caves"),
                        true),
                new WildPlantSpec(
                        "wild_dittany",
                        "tcmagic:dittany",
                        Map.of("age", "2"),
                        List.of("minecraft:meadow", "minecraft:forest", "minecraft:flower_forest", "minecraft:cherry_grove", "minecraft:birch_forest"),
                        false),
                new WildPlantSpec(
                        "wild_venomous_tentacula",
                        "tcmagic:venomous_tentacula",
                        Map.of("age", "2"),
                        List.of("minecraft:jungle", "minecraft:sparse_jungle", "minecraft:bamboo_jungle"),
                        false),
                new WildPlantSpec(
                        "wild_moondew",
                        "tcmagic:moondew",
                        Map.of("open", "false", "harvested_tonight", "false"),
                        List.of("minecraft:plains", "minecraft:meadow", "minecraft:taiga", "minecraft:old_growth_pine_taiga", "minecraft:snowy_plains"),
                        false));

        int checkedFiles = 0;
        for (WildPlantSpec spec : expected) {
            Path configuredPath = TCMAGIC_DATA.resolve("worldgen/configured_feature/" + spec.name() + ".json");
            Path placedPath = TCMAGIC_DATA.resolve("worldgen/placed_feature/" + spec.name() + ".json");
            Path modifierPath = TCMAGIC_DATA.resolve("neoforge/biome_modifier/add_" + spec.name() + ".json");

            JsonObject configured = readJson(configuredPath);
            checkedFiles++;
            assertEquals("minecraft:simple_block", configured.get("type").getAsString(), spec.name());
            JsonObject state = configured.getAsJsonObject("config").getAsJsonObject("to_place").getAsJsonObject("state");
            assertEquals(spec.blockId(), state.get("Name").getAsString(), spec.name());
            JsonObject props = state.getAsJsonObject("Properties");
            assertEquals(spec.properties().size(), props.size(), spec.name());
            for (Map.Entry<String, String> entry : spec.properties().entrySet()) {
                assertEquals(entry.getValue(), props.get(entry.getKey()).getAsString(), spec.name() + " property " + entry.getKey());
            }

            JsonObject placed = readJson(placedPath);
            checkedFiles++;
            assertEquals("tcmagic:" + spec.name(), placed.get("feature").getAsString(), spec.name());
            List<String> placementTypes = placed.getAsJsonArray("placement").asList().stream()
                    .map(element -> element.getAsJsonObject().get("type").getAsString())
                    .toList();
            if (spec.usesHeightRange()) {
                assertTrue(placementTypes.contains("minecraft:height_range"), spec.name());
                assertTrue(placementTypes.contains("minecraft:environment_scan"), spec.name());
            } else {
                assertTrue(placementTypes.contains("minecraft:heightmap"), spec.name());
            }

            JsonObject modifier = readJson(modifierPath);
            checkedFiles++;
            assertEquals("neoforge:add_features", modifier.get("type").getAsString(), spec.name());
            assertEquals("vegetal_decoration", modifier.get("step").getAsString(), spec.name());
            assertEquals(List.of("tcmagic:" + spec.name()), toStringList(modifier.getAsJsonArray("features")), spec.name());
            assertEquals(spec.biomes(), toStringList(modifier.getAsJsonArray("biomes")), spec.name());
        }
        assertEquals(12, checkedFiles);
    }

    @Test
    void lootSourcesRecipeUsagesAndCountsAreComplete() throws IOException {
        assertFalse(
                Files.exists(DATA_ROOT.resolve("neoforge/loot_modifiers/global_loot_modifiers.json")),
                "NeoForge 26.1.2 auto-scans loot_modifiers/*.json; global_loot_modifiers.json must not exist");

        Set<String> lootSources = new HashSet<>();
        Set<String> activeChestTables = new HashSet<>();
        try (Stream<Path> modifiers = Files.list(TCMAGIC_DATA.resolve("loot_modifiers"))) {
            for (Path file : modifiers.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject json = readJson(file);
                assertEquals("neoforge:add_table", json.get("type").getAsString(), file.toString());
                String tableId = json.get("table").getAsString();
                assertTrue(tableId.startsWith("tcmagic:chests/"), tableId);
                String relative = tableId.substring("tcmagic:".length()) + ".json";
                Path tableFile = TCMAGIC_DATA.resolve("loot_table").resolve(relative);
                assertTrue(Files.isRegularFile(tableFile), "missing chest injection table: " + tableFile);
                activeChestTables.add(tableFile.toAbsolutePath().normalize().toString());
            }
        }
        assertEquals(11, activeChestTables.size(), "expected 11 chest loot modifiers");

        try (Stream<Path> tables = Files.walk(TCMAGIC_DATA.resolve("loot_table"))) {
            for (Path tableFile : tables.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".json")).toList()) {
                String normalized = tableFile.toAbsolutePath().normalize().toString();
                if (tableFile.toString().replace('\\', '/').contains("/loot_table/chests/")) {
                    assertTrue(activeChestTables.contains(normalized), "unreferenced chest injection table: " + tableFile);
                }
                collectLootItems(readJson(tableFile), lootSources);
            }
        }

        // Three materials are harvested directly by interacting/cutting grown magical plants whose
        // plant blocks exist in wild worldgen and whose planting items appear in chest injections.
        Map<String, String> plantHarvestSources = Map.of(
                "tcmagic:dittany_leaf", "wild_dittany",
                "tcmagic:moondew_drop", "wild_moondew",
                "tcmagic:tentacula_leaf", "wild_venomous_tentacula");
        for (Map.Entry<String, String> harvest : plantHarvestSources.entrySet()) {
            assertTrue(Files.isRegularFile(TCMAGIC_DATA.resolve("worldgen/configured_feature/" + harvest.getValue() + ".json")));
            lootSources.add(harvest.getKey());
        }

        Set<String> recipeInputs = new HashSet<>();
        Map<String, Integer> recipeOutputs = new HashMap<>();
        int recipeCount = 0;
        try (Stream<Path> recipes = Files.list(TCMAGIC_DATA.resolve("recipe"))) {
            for (Path recipeFile : recipes.filter(p -> p.toString().endsWith(".json")).toList()) {
                recipeCount++;
                JsonObject recipe = readJson(recipeFile);
                collectRecipeInputs(recipe, recipeInputs);
                String resultId = recipe.getAsJsonObject("result").get("id").getAsString();
                recipeOutputs.merge(resultId, 1, Integer::sum);
            }
        }
        assertEquals(110, recipeCount);

        assertEquals(10, WizardingItems.MATERIALS.size());
        for (var material : WizardingItems.MATERIALS) {
            String id = material.getId().toString();
            assertTrue(lootSources.contains(id), "material has no survival source: " + id);
            assertTrue(recipeInputs.contains(id), "material has no recipe usage: " + id);
        }

        assertEquals(6, WizardingItems.AFFIX_WANDS.size());
        for (var wand : WizardingItems.AFFIX_WANDS) {
            String id = wand.getId().toString();
            assertTrue(lootSources.contains(id), "affix wand has no chest/boss loot source: " + id);
        }

        String insightId = MagicItems.ARCANE_INSIGHT.getId().toString();
        assertTrue(lootSources.contains(insightId), "arcane_insight must have a loot source");
        assertFalse(recipeOutputs.containsKey(insightId), "arcane_insight must not be craftable");
        assertFalse(recipeInputs.contains(insightId), "arcane_insight should not be a crafting ingredient");
    }

    private static void collectLootItems(JsonElement element, Set<String> items) {
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("type") && "minecraft:item".equals(obj.get("type").getAsString()) && obj.has("name")) {
                items.add(obj.get("name").getAsString());
            }
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                collectLootItems(entry.getValue(), items);
            }
        } else if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectLootItems(child, items);
            }
        }
    }

    private static void collectRecipeInputs(JsonObject recipe, Set<String> inputs) {
        if (recipe.has("key")) {
            for (Map.Entry<String, JsonElement> entry : recipe.getAsJsonObject("key").entrySet()) {
                collectIngredientValue(entry.getValue(), inputs);
            }
        }
        if (recipe.has("ingredients")) {
            for (JsonElement entry : recipe.getAsJsonArray("ingredients")) {
                collectIngredientValue(entry, inputs);
            }
        }
        if (recipe.has("base")) {
            collectIngredientValue(recipe.get("base"), inputs);
        }
        if (recipe.has("addition")) {
            collectIngredientValue(recipe.get("addition"), inputs);
        }
    }

    private static void collectIngredientValue(JsonElement element, Set<String> inputs) {
        if (element.isJsonPrimitive()) {
            inputs.add(element.getAsString());
        } else if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectIngredientValue(child, inputs);
            }
        } else if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("item")) {
                inputs.add(obj.get("item").getAsString());
            }
        }
    }

    private static List<String> toStringList(JsonArray array) {
        return array.asList().stream().map(JsonElement::getAsString).toList();
    }

    private static JsonObject readJson(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
