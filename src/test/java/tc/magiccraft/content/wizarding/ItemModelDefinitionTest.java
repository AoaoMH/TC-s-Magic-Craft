package tc.magiccraft.content.wizarding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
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
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.progression.TalentTree;
import tc.magiccraft.core.spell.SpellText;

/**
 * The item model definitions and language files are data that only the client reads, so a typo
 * would otherwise show up as a missing model or a raw key in game. These read them the way the game does.
 */
class ItemModelDefinitionTest {
    private static final String[] LANGUAGES = {"en_us", "zh_cn"};

    @BeforeAll
    static void registerItemModelTypes() {
        ClientBootstrap.bootstrap();
    }

    @ParameterizedTest
    @ValueSource(strings = {"holly_wand", "vine_wand", "hawthorn_wand", "spell_book"})
    void definitionIsReadByTheGame(String item) throws IOException {
        DataResult<ClientItem> result = ClientItem.CODEC.parse(JsonOps.INSTANCE, definition(item));

        assertTrue(result.isSuccess(), () -> item + ": " + result.error().map(DataResult.Error::message).orElse(""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"holly_wand", "vine_wand", "hawthorn_wand"})
    void wandHasACaseForEveryCore(String item) throws IOException {
        assertEquals(Set.copyOf(WandCores.ALL), cases(item, "tcmagic:wand_core"));
    }

    @Test
    void spellBookHasACaseForEverySpell() throws IOException {
        assertEquals(Set.copyOf(WizardingSpells.ALL), cases("spell_book", "tcmagic:spell"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en_us", "zh_cn"})
    void everyCoreAndSpellHasItsTexts(String language) throws IOException {
        JsonObject texts = language(language);

        List<String> missing = Stream.of(
                WandCores.ALL.stream().map(WandItem::coreNameKey),
                WizardingSpells.ALL.stream().map(SpellText::nameKey),
                WizardingSpells.ALL.stream().map(spell -> SpellText.nameKey(spell) + ".description"))
                .flatMap(keys -> keys)
                .filter(key -> !texts.has(key))
                .toList();
        assertEquals(List.of(), missing);
    }

    @Test
    void languagesHaveTheSameKeys() throws IOException {
        Set<String> english = language(LANGUAGES[0]).keySet();
        Set<String> chinese = language(LANGUAGES[1]).keySet();

        assertEquals(english, chinese);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en_us", "zh_cn"})
    void defaultTalentTreeNodesHaveTranslations(String language) throws IOException {
        JsonObject texts = language(language);
        JsonElement treeJson = read("/data/tcmagic/talent_trees/default.json");
        TalentTree tree = TalentTree.parseAndValidate(treeJson, id -> true).getOrThrow();

        List<String> missing = tree.nodes().stream()
                .flatMap(node -> Stream.of(node.name(), node.description()))
                .filter(key -> !key.isBlank() && !texts.has(key))
                .toList();
        assertEquals(List.of(), missing);
    }

    @Test
    void wandBasicAttacksAvoidGreenReservedForAvada() {
        for (var wand : WizardingItems.WANDS) {
            int rgb = wand.get().basicAttack().color() & 0x00FFFFFF;
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            assertTrue(!(g > r + 25 && g > b + 25), "wand " + wand.getId() + " uses green-dominant color: #" + Integer.toHexString(rgb));
        }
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
}
