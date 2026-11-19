package tc.magiccraft.content.wizarding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import net.minecraft.client.ClientBootstrap;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.resources.Identifier;
import tc.magiccraft.content.arcana.ArcanaSpells;
import tc.magiccraft.core.MagicItems;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.spell.SpellText;

/**
 * The item model definitions and language files are data that only the client reads, so a typo
 * would otherwise show up as a missing model or a raw key in game. These read them the way the game does.
 */
class ItemModelDefinitionTest {
    private static final String[] LANGUAGES = {"en_us", "zh_cn"};
    private static final List<String> LEGACY_WAND_KEYS = List.of(
            "item.tcmagic.holly_wand",
            "item.tcmagic.vine_wand",
            "item.tcmagic.hawthorn_wand");

    @BeforeAll
    static void registerItemModelTypes() {
        ClientBootstrap.bootstrap();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "novice_wand", "apprentice_staff", "runed_staff", "umbral_staff", "archmage_staff",
            "prospector_staff", "ember_staff", "frostwhisper_staff", "trollbone_staff", "eclipse_staff", "elder_wand",
            "apprentice_staff_blank", "runed_staff_blank", "umbral_staff_blank", "archmage_staff_blank",
            "spell_book", "arcane_insight",
            "moondew_drop", "dittany_leaf", "mandrake_root", "tentacula_leaf", "pixie_wing",
            "moonstone", "dementor_shroud", "troll_tusk", "troll_whisker", "eclipse_core",
            "essence_of_dittany",
            "screaming_mandrake", "mandrake_seedling", "dittany", "tentacula_seeds", "moondew",
            "troll_bait", "eclipse_offering", "eclipse_altar",
            "cornish_pixie_spawn_egg", "niffler_spawn_egg", "dementor_spawn_egg",
            "troll_spawn_egg", "umbral_archmage_spawn_egg"})
    void definitionIsReadByTheGame(String item) throws IOException {
        DataResult<ClientItem> result = ClientItem.CODEC.parse(JsonOps.INSTANCE, definition(item));

        assertTrue(result.isSuccess(), () -> item + ": " + result.error().map(DataResult.Error::message).orElse(""));
    }

    @Test
    void everyBlockStateVariantPointsToExistingModelAndTexture() throws IOException {
        Path assetsRoot = Path.of(System.getProperty("tcmagic.projectDir"), "src", "main", "resources", "assets", "tcmagic");
        Path blockstatesDir = assetsRoot.resolve("blockstates");
        List<Path> blockstateFiles;
        try (Stream<Path> stream = Files.list(blockstatesDir)) {
            blockstateFiles = stream.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
        assertTrue(blockstateFiles.size() >= 5, "expected conjured_stone plus 4 plants");
        for (Path blockstateFile : blockstateFiles) {
            JsonObject root = readFile(blockstateFile).getAsJsonObject();
            JsonObject variants = root.getAsJsonObject("variants");
            assertNotNull(variants, blockstateFile.getFileName().toString());
            assertTrue(!variants.isEmpty(), "empty variants in " + blockstateFile);
            for (Map.Entry<String, JsonElement> variant : variants.entrySet()) {
                String modelRef = variant.getValue().getAsJsonObject().get("model").getAsString();
                assertTrue(modelRef.startsWith("tcmagic:block/"), "unexpected block model ref: " + modelRef);
                String modelPath = modelRef.substring("tcmagic:".length()) + ".json";
                Path modelFile = assetsRoot.resolve("models").resolve(modelPath);
                assertTrue(Files.isRegularFile(modelFile), "missing block model " + modelFile + " referenced by " + blockstateFile);
                JsonObject modelJson = readFile(modelFile).getAsJsonObject();
                JsonObject textures = modelJson.getAsJsonObject("textures");
                if (textures != null) {
                    for (Map.Entry<String, JsonElement> tex : textures.entrySet()) {
                        String texRef = tex.getValue().getAsString();
                        if (texRef.startsWith("tcmagic:")) {
                            String texRel = texRef.substring("tcmagic:".length()) + ".png";
                            Path texFile = assetsRoot.resolve("textures").resolve(texRel);
                            assertTrue(Files.isRegularFile(texFile), "missing texture " + texFile + " referenced by " + modelFile);
                        }
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "novice_wand", "apprentice_staff", "runed_staff", "umbral_staff", "archmage_staff",
            "prospector_staff", "ember_staff", "frostwhisper_staff", "trollbone_staff", "eclipse_staff", "elder_wand"})
    void wandHasACaseForEveryCore(String item) throws IOException {
        assertEquals(Set.copyOf(WandCores.ALL), cases(item, "tcmagic:wand_core"));
    }

    @Test
    void sixtySixWandAndCoreCombinationsLookDistinct() throws IOException {
        Set<String> appearances = new HashSet<>();
        for (var wand : WizardingItems.ALL_WANDS) {
            String itemName = wand.getId().getPath();
            JsonObject select = definition(itemName).getAsJsonObject().getAsJsonObject("model");
            for (JsonElement entryElement : select.getAsJsonArray("cases")) {
                JsonObject entry = entryElement.getAsJsonObject();
                String core = entry.get("when").getAsString();
                JsonObject unlit = entry.getAsJsonObject("model").getAsJsonObject("on_false");
                JsonObject lit = entry.getAsJsonObject("model").getAsJsonObject("on_true");
                assertEquals(2, unlit.getAsJsonArray("tints").size(), itemName + " " + core + " unlit tints");
                assertEquals(2, lit.getAsJsonArray("tints").size(), itemName + " " + core + " lit tints");
                assertEquals("tcmagic:item/" + itemName, unlit.get("model").getAsString());
                assertEquals("tcmagic:item/" + itemName + "_lit", lit.get("model").getAsString());
                assertTrue(appearances.add(unlit.toString()), "duplicate unlit appearance: " + itemName + " " + core);
            }
        }
        assertEquals(66, appearances.size());
    }

    @Test
    void staffBlanksReuseUnlitTierModelsWithGreyTints() throws IOException {
        for (var blank : WizardingItems.STAFF_BLANKS) {
            String blankName = blank.getId().getPath();
            String tierModel = blankName.substring(0, blankName.length() - "_blank".length());
            JsonObject model = definition(blankName).getAsJsonObject().getAsJsonObject("model");
            assertEquals("minecraft:model", model.get("type").getAsString());
            assertEquals("tcmagic:item/" + tierModel, model.get("model").getAsString());
            assertEquals(2, model.getAsJsonArray("tints").size());
            for (JsonElement tint : model.getAsJsonArray("tints")) {
                int color = tint.getAsJsonObject().get("value").getAsInt();
                int r = (color >> 16) & 0xFF;
                int g = (color >> 8) & 0xFF;
                int b = color & 0xFF;
                assertTrue(Math.abs(r - g) <= 16 && Math.abs(g - b) <= 16, blankName + " tint must be neutral grey");
            }
        }
    }

    @Test
    void spellBookHasACaseForEverySpell() throws IOException {
        Set<Identifier> allSpells = new LinkedHashSet<>(WizardingSpells.ALL);
        allSpells.addAll(ArcanaSpells.ALL);
        assertEquals(allSpells, cases("spell_book", "tcmagic:spell"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en_us", "zh_cn"})
    void everyCoreAndSpellHasItsTexts(String language) throws IOException {
        JsonObject texts = language(language);

        List<String> missing = Stream.of(
                WizardingItems.ALL_WANDS.stream().map(wand -> wand.get().getDescriptionId()),
                WizardingItems.STAFF_BLANKS.stream().map(blank -> blank.get().getDescriptionId()),
                WizardingItems.STAFF_BLANKS.stream().map(blank -> "tooltip.tcmagic." + blank.getId().getPath()),
                WizardingItems.MATERIALS.stream().map(item -> item.get().getDescriptionId()),
                WizardingItems.MATERIALS.stream().map(item -> "tooltip.tcmagic." + item.getId().getPath()),
                Stream.of(WizardingItems.ESSENCE_OF_DITTANY.get().getDescriptionId(), "tooltip.tcmagic.essence_of_dittany"),
                Stream.of(WizardingItems.SCREAMING_MANDRAKE.get().getDescriptionId(), "tooltip.tcmagic.screaming_mandrake"),
                Stream.of(
                        WizardingItems.TROLL_BAIT.get().getDescriptionId(),
                        "tooltip.tcmagic.troll_bait",
                        "message.tcmagic.troll_bait.wrong_dimension",
                        "message.tcmagic.troll_bait.peaceful",
                        "message.tcmagic.troll_bait.no_space",
                        WizardingItems.ECLIPSE_OFFERING.get().getDescriptionId(),
                        "tooltip.tcmagic.eclipse_offering",
                        "message.tcmagic.eclipse_offering.peaceful",
                        "message.tcmagic.eclipse_offering.not_night",
                        "message.tcmagic.eclipse_offering.obstructed",
                        "message.tcmagic.eclipse_offering.already_active",
                        WizardingBlocks.ECLIPSE_ALTAR.get().getDescriptionId(),
                        "tooltip.tcmagic.eclipse_altar"),
                WizardingItems.PLANT_SEEDS.stream().map(seed -> seed.get().getDescriptionId()),
                Stream.of(
                        WizardingBlocks.MANDRAKE.get().getDescriptionId(),
                        WizardingBlocks.DITTANY.get().getDescriptionId(),
                        WizardingBlocks.VENOMOUS_TENTACULA.get().getDescriptionId(),
                        WizardingBlocks.MOONDEW.get().getDescriptionId(),
                        "tooltip.tcmagic.mandrake_seedling",
                        "tooltip.tcmagic.dittany",
                        "tooltip.tcmagic.tentacula_seeds",
                        "tooltip.tcmagic.moondew"),
                Stream.of(MagicItems.ARCANE_INSIGHT.get().getDescriptionId(), "tooltip.tcmagic.arcane_insight"),
                WizardingItems.SPAWN_EGGS.stream().map(egg -> egg.get().getDescriptionId()),
                Stream.of(
                        WizardingEntities.CORNISH_PIXIE.get().getDescriptionId(),
                        WizardingEntities.NIFFLER.get().getDescriptionId(),
                        WizardingEntities.DEMENTOR.get().getDescriptionId(),
                        WizardingEntities.TROLL.get().getDescriptionId(),
                        WizardingEntities.UMBRAL_ARCHMAGE.get().getDescriptionId(),
                        "entity.tcmagic.umbral_archmage.shielded"),
                WandCores.ALL.stream().map(WandItem::coreNameKey),
                WizardingSpells.ALL.stream().map(SpellText::nameKey),
                WizardingSpells.ALL.stream().map(spell -> SpellText.nameKey(spell) + ".description"),
                ArcanaSpells.ALL.stream().map(SpellText::nameKey),
                ArcanaSpells.ALL.stream().map(spell -> SpellText.nameKey(spell) + ".description"))
                .flatMap(keys -> keys)
                .filter(key -> !texts.has(key))
                .toList();
        assertEquals(List.of(), missing);

        for (String legacyKey : LEGACY_WAND_KEYS) {
            assertTrue(!texts.has(legacyKey), language + " still contains legacy key " + legacyKey);
        }
    }

    @Test
    void tenMaterialsHaveNameAndTooltipKeysInBothLanguages() throws IOException {
        assertEquals(10, WizardingItems.MATERIALS.size());
        for (String language : LANGUAGES) {
            JsonObject texts = language(language);
            for (var material : WizardingItems.MATERIALS) {
                String nameKey = material.get().getDescriptionId();
                String tooltipKey = "tooltip.tcmagic." + material.getId().getPath();
                assertTrue(texts.has(nameKey), language + " missing " + nameKey);
                assertTrue(texts.has(tooltipKey), language + " missing " + tooltipKey);
            }
        }
    }

    @Test
    void languagesHaveTheSameKeys() throws IOException {
        Set<String> english = language(LANGUAGES[0]).keySet();
        Set<String> chinese = language(LANGUAGES[1]).keySet();

        assertEquals(english, chinese);
    }

    @Test
    void wandBasicAttacksAvoidGreenReservedForAvada() {
        for (Identifier coreId : WandCores.ALL) {
            assertNotGreen(coreId.toString(), WandCores.get(coreId).basicAttack().color());
        }
        assertNotGreen("default", WandBasicAttack.DEFAULT.color());
    }

    private static void assertNotGreen(String owner, int color) {
        int rgb = color & 0x00FFFFFF;
        int red = (rgb >> 16) & 0xFF;
        int green = (rgb >> 8) & 0xFF;
        int blue = rgb & 0xFF;
        assertTrue(!(green > red + 25 && green > blue + 25), owner + " uses green-dominant color: #" + Integer.toHexString(rgb));
    }

    /** The values the definition switches on; also checks that it switches on the expected component. */
    private static Set<Identifier> cases(String item, String component) throws IOException {
        JsonObject model = definition(item).getAsJsonObject().getAsJsonObject("model");
        assertEquals(component, model.get("component").getAsString());
        return model.getAsJsonArray("cases").asList().stream()
                .map(entry -> Identifier.parse(entry.getAsJsonObject().get("when").getAsString()))
                .collect(Collectors.toSet());
    }

    private static JsonElement definition(String item) throws IOException {
        return read("/assets/tcmagic/items/" + item + ".json");
    }

    private static JsonObject language(String language) throws IOException {
        return read("/assets/tcmagic/lang/" + language + ".json").getAsJsonObject();
    }

    private static JsonElement read(String path) throws IOException {
        InputStream stream = ItemModelDefinitionTest.class.getResourceAsStream(path);
        assertNotNull(stream, path);
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        }
    }

    private static JsonElement readFile(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        }
    }
}
