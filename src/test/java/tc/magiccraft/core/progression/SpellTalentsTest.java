package tc.magiccraft.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.arcana.ArcanaSpells;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.content.wizarding.spell.LevitationSpell;
import tc.magiccraft.core.network.SyncSpellTalentsPayload;
import tc.magiccraft.core.spell.AttributeFactors;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.StatModifier;

class SpellTalentsTest {
    private static final Set<Identifier> DECLARED_STATS = Set.of(
            SpellStat.COOLDOWN.id(),
            SpellStat.RANGE.id(),
            SpellStat.DURATION.id());
    private static final Set<Identifier> DECLARED_PERKS = Set.of(
            TcMagic.id("test/perk_3a"),
            TcMagic.id("test/perk_3b"),
            TcMagic.id("test/perk_6a"),
            TcMagic.id("test/perk_6b"),
            TcMagic.id("test/perk_10a"),
            TcMagic.id("test/perk_10b"));

    @Test
    void acceptsValidTenLevelDefinitionAndRoundTripsOverNetwork() {
        JsonObject valid = buildValidJson();
        DataResult<SpellTalents> result = SpellTalents.parseAndValidate(
                valid, DECLARED_STATS::contains, DECLARED_PERKS::contains, SpellTags::exists);

        assertTrue(result.isSuccess(), () -> result.error().map(DataResult.Error::message).orElse(""));
        SpellTalents talents = result.getOrThrow();
        assertEquals(10, talents.levels().size());
        assertEquals(List.of(SpellTags.COMBAT), talents.option(3, "opt_3a").orElseThrow().tags());
        assertEquals(TcMagic.id("test/perk_3a"), talents.option(3, "opt_3a").orElseThrow().perk().orElseThrow());

        ByteBuf buf = Unpooled.buffer();
        SpellTalents.STREAM_CODEC.encode(buf, talents);
        SpellTalents decoded = SpellTalents.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(talents, decoded);

        SyncSpellTalentsPayload payload = new SyncSpellTalentsPayload(Map.of(TcMagic.id("test_spell"), talents));
        ByteBuf payloadBuf = Unpooled.buffer();
        SyncSpellTalentsPayload.STREAM_CODEC.encode(payloadBuf, payload);
        SyncSpellTalentsPayload decodedPayload = SyncSpellTalentsPayload.STREAM_CODEC.decode(payloadBuf);
        assertEquals(0, payloadBuf.readableBytes());
        assertEquals(payload, decodedPayload);
    }

    @Test
    void rejectsNineLevels() {
        JsonObject json = buildValidJson();
        json.getAsJsonArray("levels").remove(9);

        assertRejected(json, "10 levels");
    }

    @Test
    void rejectsTwoOptionsOnSingleChoiceLevel() {
        JsonObject json = buildValidJson();
        JsonArray levelTwoOptions = json.getAsJsonArray("levels").get(1).getAsJsonObject().getAsJsonArray("options");
        levelTwoOptions.add(statOption("opt_2_extra", SpellStat.RANGE.id(), 2.0));

        assertRejected(json, "Level 2");
    }

    @Test
    void rejectsDuplicateOptionIdsWithinSpell() {
        JsonObject json = buildValidJson();
        JsonObject levelFourFirst = json.getAsJsonArray("levels").get(3).getAsJsonObject()
                .getAsJsonArray("options").get(0).getAsJsonObject();
        levelFourFirst.addProperty("id", "opt_1a");

        assertRejected(json, "Duplicate");
    }

    @Test
    void rejectsUndeclaredStat() {
        JsonObject json = buildValidJson();
        JsonArray stats = json.getAsJsonArray("levels").get(0).getAsJsonObject()
                .getAsJsonArray("options").get(0).getAsJsonObject()
                .getAsJsonArray("stats");
        stats.get(0).getAsJsonObject().addProperty("stat", SpellStat.POWER.id().toString());

        assertRejected(json, "undeclared stat");
    }

    @Test
    void rejectsUndeclaredPerk() {
        JsonObject json = buildValidJson();
        JsonObject levelThreeFirst = json.getAsJsonArray("levels").get(2).getAsJsonObject()
                .getAsJsonArray("options").get(0).getAsJsonObject();
        levelThreeFirst.addProperty("perk", "tcmagic:test/unknown_perk");

        assertRejected(json, "undeclared perk");
    }

    @Test
    void rejectsUnknownTag() {
        JsonObject json = buildValidJson();
        JsonArray tags = new JsonArray();
        tags.add("tcmagic:nonexistent_tag");
        JsonObject levelThreeFirst = json.getAsJsonArray("levels").get(2).getAsJsonObject()
                .getAsJsonArray("options").get(0).getAsJsonObject();
        levelThreeFirst.add("tags", tags);

        assertRejected(json, "unknown tag");
    }

    @Test
    void documentationExampleJsonPassesSpellValidation() throws IOException {
        String doc = Files.readString(Path.of(System.getProperty("tcmagic.projectDir"), "docs", "spell-talents.md"));
        Matcher matcher = Pattern.compile("```json\\s*(\\{.*?})\\s*```", Pattern.DOTALL).matcher(doc);
        assertTrue(matcher.find(), "example JSON block missing in docs/spell-talents.md");

        JsonElement json = JsonParser.parseString(matcher.group(1));
        DataResult<SpellTalents> parsed = SpellTalents.parseAndValidate(json, new LevitationSpell());
        assertTrue(parsed.isSuccess(), () -> parsed.error().map(DataResult.Error::message).orElse(""));
        assertEquals(SpellTalents.LEVEL_COUNT, parsed.getOrThrow().levels().size());
    }

    @Test
    void acceptsIconFieldWithOrWithoutTextureAndRoundTrips() {
        JsonObject valid = buildValidJson();
        JsonObject levelThreeFirst = valid.getAsJsonArray("levels").get(2).getAsJsonObject()
                .getAsJsonArray("options").get(0).getAsJsonObject();
        levelThreeFirst.addProperty("icon", "tcmagic:nonexistent_custom_icon");

        DataResult<SpellTalents> result = SpellTalents.parseAndValidate(
                valid, DECLARED_STATS::contains, DECLARED_PERKS::contains, SpellTags::exists);
        assertTrue(result.isSuccess(), () -> result.error().map(DataResult.Error::message).orElse(""));

        SpellTalents talents = result.getOrThrow();
        assertEquals(Optional.of(TcMagic.id("nonexistent_custom_icon")),
                talents.option(3, "opt_3a").orElseThrow().icon());
        assertEquals(Optional.empty(),
                talents.option(1, "opt_1a").orElseThrow().icon());

        ByteBuf buf = Unpooled.buffer();
        SpellTalents.STREAM_CODEC.encode(buf, talents);
        SpellTalents decoded = SpellTalents.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(talents, decoded);
    }

    @Test
    void everyPerkOptionHasExistingIconAndSameLevelPerksUseDistinctIcons() throws IOException {
        Path projectDir = Path.of(System.getProperty("tcmagic.projectDir"));
        Path iconDir = projectDir.resolve("src/main/resources/assets/tcmagic/textures/gui/talent");

        for (Map.Entry<Identifier, Spell> entry : allBuiltInSpells().entrySet()) {
            Identifier spellId = entry.getKey();
            SpellTalents talents = loadBuiltInTalents(projectDir, spellId, entry.getValue());
            for (int index = 0; index < talents.levels().size(); index++) {
                int levelNumber = index + 1;
                List<SpellTalents.Option> perkOptions = talents.levels().get(index).options().stream()
                        .filter(option -> option.perk().isPresent())
                        .toList();
                for (SpellTalents.Option option : perkOptions) {
                    Identifier iconId = option.icon().orElseThrow(
                            () -> new AssertionError(spellId + " lv " + levelNumber + " " + option.id() + " missing icon"));
                    Path iconPath = iconDir.resolve(iconId.getPath() + ".png");
                    assertTrue(Files.exists(iconPath),
                            () -> spellId + " lv " + levelNumber + " " + option.id() + " missing texture " + iconPath);
                }
                if (perkOptions.size() == 2) {
                    assertTrue(!perkOptions.get(0).icon().equals(perkOptions.get(1).icon()),
                            () -> spellId + " lv " + levelNumber + " shares identical icon for both perk options");
                }
            }
        }
    }

    @Test
    void allBuiltInPureStatTalentsMeetMinimumMagnitudeAndCooldownFloorRules() throws IOException {
        Path projectDir = Path.of(System.getProperty("tcmagic.projectDir"));
        for (Map.Entry<Identifier, Spell> entry : allBuiltInSpells().entrySet()) {
            Identifier spellId = entry.getKey();
            Spell spell = entry.getValue();
            SpellValues defaults = spell.defaults();
            SpellTalents talents = loadBuiltInTalents(projectDir, spellId, spell);
            List<StatModifier> allCooldownReductions = new ArrayList<>();

            for (int index = 0; index < talents.levels().size(); index++) {
                int levelNumber = index + 1;
                SpellTalents.Level level = talents.levels().get(index);
                List<SpellTalents.Option> pureStatOptions = level.options().stream()
                        .filter(option -> option.perk().isEmpty())
                        .toList();

                for (SpellTalents.Option option : pureStatOptions) {
                    assertTrue(!option.stats().isEmpty(),
                            () -> spellId + " lv " + levelNumber + " " + option.id() + " has no perk and no stats");
                    for (StatModifier modifier : option.stats()) {
                        SpellStat stat = declaredStat(defaults, modifier.stat());
                        double base = defaults.get(stat);
                        if (stat.format() == SpellStat.Format.COUNT) {
                            if (modifier.add() != 0.0) {
                                assertTrue(Math.abs(modifier.add()) >= 1.0 - 1.0E-9,
                                        () -> spellId + " lv " + levelNumber + " " + option.id() + " count add < 1");
                            }
                            if (modifier.multiply() != 0.0) {
                                assertTrue(Math.abs(modifier.multiply()) >= 0.15 - 1.0E-9,
                                        () -> spellId + " lv " + levelNumber + " " + option.id() + " count multiply < 0.15");
                            }
                        } else {
                            if (modifier.add() != 0.0) {
                                assertTrue(Math.abs(modifier.add()) >= base * 0.15 - 1.0E-9,
                                        () -> spellId + " lv " + levelNumber + " " + option.id()
                                                + " add " + modifier.add() + " < 15% of base " + base);
                            }
                            if (modifier.multiply() != 0.0) {
                                assertTrue(Math.abs(modifier.multiply()) >= 0.15 - 1.0E-9,
                                        () -> spellId + " lv " + levelNumber + " " + option.id()
                                                + " multiply " + modifier.multiply() + " < 0.15");
                            }
                        }
                    }
                }

                if (pureStatOptions.size() == 2) {
                    Set<Identifier> firstStats = new HashSet<>();
                    pureStatOptions.get(0).stats().forEach(mod -> firstStats.add(mod.stat()));
                    Set<Identifier> secondStats = new HashSet<>();
                    pureStatOptions.get(1).stats().forEach(mod -> secondStats.add(mod.stat()));
                    assertTrue(!firstStats.equals(secondStats),
                            () -> spellId + " lv " + levelNumber + " two options modify identical stats " + firstStats);
                }

                level.options().stream()
                        .flatMap(option -> option.stats().stream())
                        .filter(mod -> mod.stat().equals(SpellStat.COOLDOWN.id()) && (mod.add() < 0.0 || mod.multiply() < 0.0))
                        .forEach(allCooldownReductions::add);
            }

            double baseCooldown = defaults.get(SpellStat.COOLDOWN);
            double resolvedCooldown = defaults.resolve(allCooldownReductions, AttributeFactors.NEUTRAL).get(SpellStat.COOLDOWN);
            assertTrue(resolvedCooldown >= baseCooldown * 0.40 - 1.0E-9,
                    () -> spellId + " resolved cooldown " + resolvedCooldown + " < 40% of base " + baseCooldown);
            if (spellId.equals(WizardingSpells.INCENDIO)) {
                assertTrue(resolvedCooldown >= 1.6 - 1.0E-9,
                        () -> "incendio resolved cooldown " + resolvedCooldown + " < 1.6s");
            }
        }
    }

    @Test
    void builtInWizardingSpellTalentsAreValidAndLocalized() throws IOException {
        Path projectDir = Path.of(System.getProperty("tcmagic.projectDir"));
        JsonObject zhCn = JsonParser.parseString(Files.readString(
                projectDir.resolve("src/main/resources/assets/tcmagic/lang/zh_cn.json"))).getAsJsonObject();
        JsonObject enUs = JsonParser.parseString(Files.readString(
                projectDir.resolve("src/main/resources/assets/tcmagic/lang/en_us.json"))).getAsJsonObject();

        assertEquals(26, WizardingSpells.ALL.size() + ArcanaSpells.ALL.size());
        for (Identifier spellId : WizardingSpells.ALL) {
            assertSpellTalentValid(projectDir, zhCn, enUs, spellId, WizardingSpells.get(spellId));
        }
        for (Identifier spellId : ArcanaSpells.ALL) {
            assertSpellTalentValid(projectDir, zhCn, enUs, spellId, ArcanaSpells.get(spellId));
        }
    }

    private static void assertSpellTalentValid(
            Path projectDir,
            JsonObject zhCn,
            JsonObject enUs,
            Identifier spellId,
            Spell spell) throws IOException {
            Path talentPath = projectDir.resolve("src/main/resources/data")
                    .resolve(spellId.getNamespace())
                    .resolve("spell_talents")
                    .resolve(spellId.getPath() + ".json");
            assertTrue(Files.exists(talentPath), "missing talent definition " + talentPath);
            JsonElement json = JsonParser.parseString(Files.readString(talentPath));
            DataResult<SpellTalents> parsed = SpellTalents.parseAndValidate(json, spell);
            assertTrue(parsed.isSuccess(), () -> spellId + ": " + parsed.error().map(DataResult.Error::message).orElse(""));

            SpellTalents talents = parsed.getOrThrow();
            assertEquals(SpellTalents.LEVEL_COUNT, talents.levels().size(), () -> spellId + " must have 10 levels");
            Set<Identifier> referencedPerks = new java.util.HashSet<>();
            for (int index = 0; index < talents.levels().size(); index++) {
                int levelNumber = index + 1;
                SpellTalents.Level level = talents.levels().get(index);
                if (SpellTalents.isKeyNode(levelNumber)) {
                    assertEquals(2, level.options().size(), () -> spellId + " key node lv " + levelNumber);
                }
                for (SpellTalents.Option option : level.options()) {
                    if (option.perk().isPresent()) {
                        Identifier perkId = option.perk().get();
                        assertTrue(spell.perks().contains(perkId), () -> spellId + " missing perk impl " + perkId);
                        referencedPerks.add(perkId);
                        String nameKey = option.nameKey(spellId);
                        String descKey = option.descriptionKey(spellId);
                        assertTrue(zhCn.has(nameKey), "zh_cn missing " + nameKey);
                        assertTrue(zhCn.has(descKey), "zh_cn missing " + descKey);
                        assertTrue(enUs.has(nameKey), "en_us missing " + nameKey);
                        assertTrue(enUs.has(descKey), "en_us missing " + descKey);
                    }
                }
            }
            assertEquals(spell.perks(), referencedPerks, () -> spellId + " unreferenced perks");
    }

    private static Map<Identifier, Spell> allBuiltInSpells() {
        Map<Identifier, Spell> spells = new LinkedHashMap<>();
        for (Identifier id : WizardingSpells.ALL) {
            spells.put(id, WizardingSpells.get(id));
        }
        for (Identifier id : ArcanaSpells.ALL) {
            spells.put(id, ArcanaSpells.get(id));
        }
        return spells;
    }

    private static SpellTalents loadBuiltInTalents(Path projectDir, Identifier spellId, Spell spell) throws IOException {
        Path talentPath = projectDir.resolve("src/main/resources/data")
                .resolve(spellId.getNamespace())
                .resolve("spell_talents")
                .resolve(spellId.getPath() + ".json");
        return SpellTalents.parseAndValidate(JsonParser.parseString(Files.readString(talentPath)), spell).getOrThrow();
    }

    private static SpellStat declaredStat(SpellValues defaults, Identifier statId) {
        return defaults.stats().keySet().stream()
                .filter(stat -> stat.id().equals(statId))
                .findFirst()
                .orElseThrow();
    }

    private static void assertRejected(JsonObject json, String expectedReason) {
        DataResult<SpellTalents> result = SpellTalents.parseAndValidate(
                json, DECLARED_STATS::contains, DECLARED_PERKS::contains, SpellTags::exists);
        assertTrue(result.error().isPresent(), "expected rejection containing: " + expectedReason);
        String message = result.error().get().message();
        assertTrue(message.contains(expectedReason), "expected '" + expectedReason + "' in: " + message);
    }

    private static JsonObject buildValidJson() {
        JsonArray levels = new JsonArray();
        for (int level = 1; level <= SpellTalents.LEVEL_COUNT; level++) {
            JsonArray options = new JsonArray();
            if (SpellTalents.expectedOptions(level) == 1) {
                options.add(statOption("opt_" + level, SpellStat.RANGE.id(), 4.0));
            } else if (SpellTalents.isKeyNode(level)) {
                JsonObject optionA = perkOption("opt_" + level + "a", TcMagic.id("test/perk_" + level + "a"));
                if (level == 3) {
                    JsonArray tags = new JsonArray();
                    tags.add(SpellTags.COMBAT.toString());
                    optionA.add("tags", tags);
                }
                options.add(optionA);
                options.add(perkOption("opt_" + level + "b", TcMagic.id("test/perk_" + level + "b")));
            } else {
                options.add(statOption("opt_" + level + "a", SpellStat.DURATION.id(), 2.0));
                options.add(statOption("opt_" + level + "b", SpellStat.COOLDOWN.id(), -1.0));
            }
            JsonObject levelObj = new JsonObject();
            levelObj.add("options", options);
            levels.add(levelObj);
        }
        JsonObject root = new JsonObject();
        root.add("levels", levels);
        return root;
    }

    private static JsonObject statOption(String id, Identifier stat, double add) {
        JsonObject modifier = new JsonObject();
        modifier.addProperty("stat", stat.toString());
        modifier.addProperty("add", add);
        JsonArray stats = new JsonArray();
        stats.add(modifier);
        JsonObject option = new JsonObject();
        option.addProperty("id", id);
        option.add("stats", stats);
        return option;
    }

    private static JsonObject perkOption(String id, Identifier perk) {
        JsonObject option = new JsonObject();
        option.addProperty("id", id);
        option.addProperty("perk", perk.toString());
        return option;
    }
}
