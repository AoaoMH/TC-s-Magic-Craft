package tc.magiccraft.content.wizarding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.resources.Identifier;
import tc.magiccraft.content.arcana.ArcanaSpells;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Keeps the numbers, tags, and recipe materials in {@code docs/spells.md} equal to code and data. */
class SpellDocumentationTest {
    private static final Pattern LEADING_NUMBER = Pattern.compile("^(\\d+(?:\\.\\d+)?)");
    private static final Map<String, CastForm> FORM_NAMES = Map.of(
            "开关", CastForm.TOGGLE,
            "持续引导", CastForm.CHANNEL,
            "投射", CastForm.PROJECTILE,
            "自身", CastForm.SELF,
            "射线", CastForm.RAY);

    @Test
    void documentedDefaultsMatchTheCode() throws IOException {
        Path projectDir = Path.of(System.getProperty("tcmagic.projectDir"));
        JsonObject zhCn = JsonParser.parseString(Files.readString(
                projectDir.resolve("src/main/resources/assets/tcmagic/lang/zh_cn.json"))).getAsJsonObject();

        Map<Identifier, String> documented = new LinkedHashMap<>();
        Map<Identifier, String> actual = new LinkedHashMap<>();
        Map<Identifier, String> documentedMaterials = new LinkedHashMap<>();
        for (String line : Files.readAllLines(projectDir.resolve("docs/spells.md"))) {
            List<String> cells = List.of(line.split("\\|"));
            if (cells.size() < 14 || !cells.get(3).contains("`tcmagic:")) {
                continue;
            }
            Identifier id = Identifier.parse(cells.get(3).replace("`", "").trim());
            String pack = cells.get(4).trim();
            CastForm form = FORM_NAMES.get(cells.get(5).trim());
            double cooldown = number(cells.get(6));
            double range = number(cells.get(7));
            double duration = number(cells.get(8));
            double power = leadingNumber(cells.get(9));
            double radius = number(cells.get(10));
            double proficiency = number(cells.get(11));
            String tags = cells.get(12).trim();
            String material = cells.get(13).trim();
            documented.put(id, summary(pack, form, cooldown, range, duration, power, radius, proficiency, tags));
            documentedMaterials.put(id, material);
        }
        for (Identifier id : WizardingSpells.ALL) {
            actual.put(id, actualSummary("巫师", WizardingSpells.get(id), zhCn));
        }
        for (Identifier id : ArcanaSpells.ALL) {
            actual.put(id, actualSummary("奥术", ArcanaSpells.get(id), zhCn));
        }

        assertEquals(26, actual.size());
        assertEquals(actual, documented);

        for (Identifier id : actual.keySet()) {
            String material = documentedMaterials.get(id);
            assertFalse(material == null || material.isBlank() || material.equals("—"), "missing recipe material for " + id);
            Path recipePath = projectDir.resolve("src/main/resources/data")
                    .resolve(id.getNamespace())
                    .resolve("recipe")
                    .resolve("spell_book_" + id.getPath() + ".json");
            assertTrue(Files.exists(recipePath), "missing spell book recipe " + recipePath);
            JsonObject recipe = JsonParser.parseString(Files.readString(recipePath)).getAsJsonObject();
            JsonArray ingredients = recipe.getAsJsonArray("ingredients");
            assertEquals(2, ingredients.size(), "spell book recipe must have 2 ingredients: " + id);
        }
    }

    private static String actualSummary(String pack, Spell spell, JsonObject zhCn) {
        SpellValues values = spell.defaults();
        String tags = spell.tags().stream()
                .sorted(Comparator.comparingInt(SpellTags.ALL::indexOf))
                .map(tag -> zhCn.get("spell_tag." + tag.getNamespace() + "." + tag.getPath()).getAsString())
                .reduce((a, b) -> a + "、" + b)
                .orElse("");
        return summary(
                pack,
                spell.form(),
                SpellValues.toSeconds(values.cooldownTicks()),
                values.range(),
                SpellValues.toSeconds(values.durationTicks()),
                values.power(),
                values.radius(),
                values.proficiency(),
                tags);
    }

    private static String summary(
            String pack,
            CastForm form,
            double cooldown,
            double range,
            double duration,
            double power,
            double radius,
            double proficiency,
            String tags) {
        return pack + " " + form + " " + cooldown + " " + range + " " + duration + " " + power + " " + radius + " " + proficiency + " " + tags;
    }

    /** A dash stands for a value the spell does not use. */
    private static double number(String cell) {
        String text = cell.trim();
        return text.equals("—") ? 0.0 : Double.parseDouble(text);
    }

    private static double leadingNumber(String cell) {
        String text = cell.trim();
        if (text.equals("—")) {
            return 0.0;
        }
        Matcher matcher = LEADING_NUMBER.matcher(text);
        assertTrue(matcher.find(), "expected leading number in power cell: " + text);
        return Double.parseDouble(matcher.group(1));
    }
}
