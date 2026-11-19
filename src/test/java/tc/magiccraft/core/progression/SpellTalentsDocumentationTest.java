package tc.magiccraft.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.arcana.ArcanaSpells;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.StatModifier;

/** Keeps the 26 talent tables in {@code docs/spell-talents.md} aligned with built-in JSON data. */
class SpellTalentsDocumentationTest {
    private static final Pattern SECTION_HEADER = Pattern.compile("^###\\s+\\d+\\.\\s+.*`([^`]+)`");
    private static final Pattern TABLE_ROW = Pattern.compile("^\\|\\s*(\\d+)★?\\s*\\|\\s*(.*?)\\s*\\|\\s*(.*?)\\s*\\|$");

    private static final Map<Identifier, String> STAT_LABELS = Map.ofEntries(
            Map.entry(SpellStat.COOLDOWN.id(), "冷却"),
            Map.entry(SpellStat.RANGE.id(), "距离"),
            Map.entry(SpellStat.DURATION.id(), "持续"),
            Map.entry(SpellStat.POWER.id(), "威力"),
            Map.entry(SpellStat.RADIUS.id(), "范围"),
            Map.entry(SpellStat.PROJECTILE_SPEED.id(), "飞行速度"),
            Map.entry(SpellStat.DRAG_SPEED.id(), "拖拽速度"),
            Map.entry(SpellStat.HIT_RADIUS.id(), "命中判定半径"),
            Map.entry(SpellStat.BOUNCES.id(), "弹跳次数"),
            Map.entry(SpellStat.BOUNCE_DECAY.id(), "弹跳衰减"),
            Map.entry(SpellStat.FIRE_INTERVAL.id(), "发射间隔"),
            Map.entry(SpellStat.HEAL_RATIO.id(), "回复比例"),
            Map.entry(SpellStat.DIG_SPEED.id(), "掘进速度"),
            Map.entry(SpellStat.IMPACT_DAMAGE.id(), "冲击伤害"),
            Map.entry(SpellStat.WET_RADIUS.id(), "湿润半径"),
            Map.entry(SpellStat.MIN_REPAIR.id(), "最低修复量"),
            Map.entry(SpellStat.PULSE_INTERVAL.id(), "结算间隔"));

    @Test
    void documentedTalentTablesMatchBuiltInDefinitions() throws IOException {
        Path projectDir = Path.of(System.getProperty("tcmagic.projectDir"));
        JsonObject zhCn = JsonParser.parseString(Files.readString(
                projectDir.resolve("src/main/resources/assets/tcmagic/lang/zh_cn.json"))).getAsJsonObject();
        List<String> lines = Files.readAllLines(projectDir.resolve("docs/spell-talents.md"));

        Map<Identifier, List<String[]>> sections = new LinkedHashMap<>();
        Identifier currentSpell = null;
        for (String line : lines) {
            Matcher header = SECTION_HEADER.matcher(line);
            if (header.find()) {
                currentSpell = Identifier.parse(header.group(1));
                sections.put(currentSpell, new ArrayList<>());
                continue;
            }
            if (currentSpell != null) {
                Matcher row = TABLE_ROW.matcher(line);
                if (row.matches()) {
                    sections.get(currentSpell).add(new String[] { row.group(1), row.group(2), row.group(3) });
                }
            }
        }

        List<Identifier> allSpells = new ArrayList<>(WizardingSpells.ALL);
        allSpells.addAll(ArcanaSpells.ALL);
        assertEquals(26, allSpells.size());
        assertEquals(allSpells.size(), sections.size(), "docs/spell-talents.md must cover all 26 spells");

        for (Identifier spellId : allSpells) {
            Spell spell = WizardingSpells.ALL.contains(spellId) ? WizardingSpells.get(spellId) : ArcanaSpells.get(spellId);
            Path talentPath = projectDir.resolve("src/main/resources/data")
                    .resolve(spellId.getNamespace())
                    .resolve("spell_talents")
                    .resolve(spellId.getPath() + ".json");
            JsonElement json = JsonParser.parseString(Files.readString(talentPath));
            SpellTalents talents = SpellTalents.parseAndValidate(
                    json,
                    spell.defaults().stats().keySet().stream().map(SpellStat::id).collect(java.util.stream.Collectors.toSet())::contains,
                    spell.perks()::contains,
                    SpellTags.ALL::contains).getOrThrow();

            List<String[]> rows = sections.get(spellId);
            assertNotNull(rows, "missing talent table for " + spellId);
            assertEquals(SpellTalents.LEVEL_COUNT, rows.size(), () -> spellId + " must document 10 levels");

            for (int level = 1; level <= SpellTalents.LEVEL_COUNT; level++) {
                int levelNumber = level;
                String[] row = rows.get(level - 1);
                assertEquals(String.valueOf(level), row[0], () -> spellId + " row level order mismatch");
                List<SpellTalents.Option> options = talents.levels().get(level - 1).options();
                if (options.size() == 1) {
                    assertEquals("—", row[2], () -> spellId + " lv" + levelNumber + " option B should be —");
                }
                for (int optionIndex = 0; optionIndex < options.size(); optionIndex++) {
                    SpellTalents.Option option = options.get(optionIndex);
                    String cell = row[1 + optionIndex];
                    for (StatModifier modifier : option.stats()) {
                        assertStatDocumented(spellId, levelNumber, option.id(), modifier, cell);
                    }
                    if (option.perk().isPresent()) {
                        String perkName = zhCn.get(option.nameKey(spellId)).getAsString();
                        assertTrue(cell.contains("**" + perkName + "**"),
                                () -> spellId + " lv" + levelNumber + " " + option.id() + " missing perk name '" + perkName + "' in: " + cell);
                    }
                    for (Identifier tag : option.tags()) {
                        String tagName = zhCn.get("spell_tag." + tag.getNamespace() + "." + tag.getPath()).getAsString();
                        assertTrue(cell.contains("+" + tagName),
                                () -> spellId + " lv" + levelNumber + " " + option.id() + " missing tag '+" + tagName + "' in: " + cell);
                    }
                }
            }
        }
    }

    private static void assertStatDocumented(
            Identifier spellId,
            int level,
            String optionId,
            StatModifier modifier,
            String cell) {
        String label = STAT_LABELS.get(modifier.stat());
        assertNotNull(label, "unmapped stat " + modifier.stat());
        assertTrue(cell.contains(label), () -> spellId + " lv" + level + " " + optionId + " missing label '" + label + "' in: " + cell);
        if (Math.abs(modifier.add()) > 1e-9) {
            boolean isPercentStat = modifier.stat().equals(TcMagic.id("bounce_decay"))
                    || modifier.stat().equals(TcMagic.id("heal_ratio"))
                    || modifier.stat().equals(TcMagic.id("dig_speed"));
            double amount = isPercentStat ? modifier.add() * 100.0 : modifier.add();
            String number = formatNumber(Math.abs(amount)) + (isPercentStat ? "%" : "");
            String sign = amount > 0 ? "+" : "−";
            assertTrue(cell.contains(sign + number) || cell.contains((amount > 0 ? "+" : "-") + number),
                    () -> spellId + " lv" + level + " " + optionId + " missing delta '" + sign + number + "' in: " + cell);
        }
        if (Math.abs(modifier.multiply()) > 1e-9) {
            double pct = modifier.multiply() * 100.0;
            String sign = pct > 0 ? "+" : "−";
            String expected = formatNumber(Math.abs(pct)) + "%";
            assertTrue(cell.contains(sign + expected) || cell.contains((pct > 0 ? "+" : "-") + expected),
                    () -> spellId + " lv" + level + " " + optionId + " missing pct '" + sign + expected + "' in: " + cell);
        }
    }

    private static String formatNumber(double value) {
        return Math.abs(value - Math.round(value)) < 1e-9 ? String.valueOf((long) Math.round(value)) : String.valueOf(value);
    }
}
