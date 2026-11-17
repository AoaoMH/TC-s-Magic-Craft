package tc.magiccraft.content.wizarding;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.Identifier;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellValues;

/** Keeps the numbers in {@code docs/spells.md} equal to the defaults in code. */
class SpellDocumentationTest {
    private static final Map<String, CastForm> FORM_NAMES = Map.of(
            "开关", CastForm.TOGGLE,
            "持续引导", CastForm.CHANNEL,
            "投射", CastForm.PROJECTILE,
            "自身", CastForm.SELF,
            "射线", CastForm.RAY);

    @Test
    void documentedDefaultsMatchTheCode() throws IOException {
        Map<Identifier, String> documented = new LinkedHashMap<>();
        Map<Identifier, String> actual = new LinkedHashMap<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("tcmagic.projectDir"), "docs", "spells.md"))) {
            List<String> cells = List.of(line.split("\\|"));
            if (cells.size() < 8 || !cells.get(2).contains("`tcmagic:")) {
                continue;
            }
            Identifier id = Identifier.parse(cells.get(2).replace("`", "").trim());
            documented.put(id, FORM_NAMES.get(cells.get(3).trim()) + " " + number(cells.get(4)) + " " + number(cells.get(5)) + " " + number(cells.get(6)) + " " + number(cells.get(7)));
        }
        for (Identifier id : WizardingSpells.ALL) {
            Spell spell = WizardingSpells.get(id);
            SpellValues values = spell.defaults();
            actual.put(id, spell.form() + " " + SpellValues.toSeconds(values.cooldownTicks()) + " " + values.range() + " "
                    + SpellValues.toSeconds(values.durationTicks()) + " " + (double) values.proficiency());
        }

        assertEquals(actual, documented);
    }

    /** A dash stands for a value the spell does not use. */
    private static double number(String cell) {
        String text = cell.trim();
        return text.equals("—") ? 0.0 : Double.parseDouble(text);
    }
}
