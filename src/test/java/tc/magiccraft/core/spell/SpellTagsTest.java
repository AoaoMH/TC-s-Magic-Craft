package tc.magiccraft.core.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.resources.Identifier;
import tc.magiccraft.core.MagicRegistries;

class SpellTagsTest {
    @Test
    void registersSeventeenTagsInEightFunctionsAndNineElements() {
        assertEquals(17, SpellTags.ALL.size());
        assertEquals(17, MagicRegistries.SPELL_TAGS.keySet().size());
        assertEquals(Set.copyOf(SpellTags.ALL), MagicRegistries.SPELL_TAGS.keySet());

        long functions = SpellTags.ALL.stream()
                .map(id -> SpellTags.get(id).orElseThrow())
                .filter(SpellTag::isFunction)
                .count();
        long elements = SpellTags.ALL.stream()
                .map(id -> SpellTags.get(id).orElseThrow())
                .filter(SpellTag::isElement)
                .count();
        assertEquals(8, functions);
        assertEquals(9, elements);
    }

    @Test
    void everyRegisteredSpellHasAtLeastOneFunctionTag() {
        assertFalse(MagicRegistries.SPELLS.keySet().isEmpty());
        for (Identifier spellId : MagicRegistries.SPELLS.keySet()) {
            Spell spell = MagicRegistries.SPELLS.getValue(spellId);
            assertTrue(SpellTags.hasFunctionTag(spell.tags()), spellId + " must declare at least one function tag");
            for (Identifier tagId : spell.tags()) {
                assertTrue(SpellTags.exists(tagId), spellId + " references unregistered tag " + tagId);
            }
        }
    }

    @Test
    void everyTagHasNonBlankTranslationsInBothLanguages() throws IOException {
        JsonObject english = language("en_us");
        JsonObject chinese = language("zh_cn");
        for (Identifier tagId : SpellTags.ALL) {
            String key = SpellTag.translationKey(tagId);
            assertTrue(english.has(key) && !english.get(key).getAsString().isBlank(), "missing en_us " + key);
            assertTrue(chinese.has(key) && !chinese.get(key).getAsString().isBlank(), "missing zh_cn " + key);
        }
    }

    @Test
    void ordersFunctionsBeforeElementsByDisplayOrder() {
        List<Identifier> ordered = SpellTags.ordered(List.of(SpellTags.LIGHT, SpellTags.UTILITY, SpellTags.COMBAT, SpellTags.UTILITY));
        assertEquals(List.of(SpellTags.COMBAT, SpellTags.UTILITY, SpellTags.LIGHT), ordered);
    }

    @Test
    void eighteenEntityAffinityTagsExistAndParse() throws IOException {
        Path projectDir = Path.of(System.getProperty("tcmagic.projectDir"));
        Path entityTagRoot = projectDir.resolve("src/main/resources/data/tcmagic/tags/entity_type");
        Set<Identifier> emptyWeak = Set.of(SpellTags.EARTH, SpellTags.NATURE, SpellTags.ARCANE, SpellTags.SHADOW);
        Set<Identifier> emptyResist = Set.of(SpellTags.FIRE, SpellTags.LIGHTNING, SpellTags.NATURE, SpellTags.LIGHT);

        List<Identifier> elements = SpellTags.ALL.stream()
                .filter(id -> SpellTags.get(id).orElseThrow().isElement())
                .toList();
        assertEquals(9, elements.size());

        for (Identifier element : elements) {
            for (String kind : List.of("weak_to", "resists")) {
                Path tagPath = entityTagRoot.resolve(kind).resolve(element.getPath() + ".json");
                assertTrue(Files.exists(tagPath), "missing affinity tag " + tagPath);
                JsonObject json = JsonParser.parseString(Files.readString(tagPath)).getAsJsonObject();
                assertTrue(json.has("values") && json.get("values").isJsonArray(), "invalid values array in " + tagPath);
                int size = json.getAsJsonArray("values").size();
                boolean expectedEmpty = kind.equals("weak_to") ? emptyWeak.contains(element) : emptyResist.contains(element);
                if (expectedEmpty) {
                    assertEquals(0, size, "expected empty list in " + tagPath);
                } else {
                    assertTrue(size > 0, "expected non-empty entries in " + tagPath);
                }
            }
        }
    }

    private static JsonObject language(String code) throws IOException {
        try (InputStream stream = SpellTagsTest.class.getResourceAsStream("/assets/tcmagic/lang/" + code + ".json");
             Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
