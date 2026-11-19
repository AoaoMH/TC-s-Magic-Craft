package tc.magiccraft.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import tc.magiccraft.client.gui.MagicAttributeView;
import tc.magiccraft.client.gui.panel.AttributePage;
import tc.magiccraft.client.gui.panel.PanelLayout;
import tc.magiccraft.client.gui.panel.PanelTheme;
import tc.magiccraft.client.gui.panel.TalentIcons;
import tc.magiccraft.client.gui.panel.TalentPage;
import tc.magiccraft.content.arcana.ArcanaSpells;
import tc.magiccraft.content.arcana.spell.ArcaneMissilesSpell;
import tc.magiccraft.content.arcana.spell.LifeDrainSpell;
import tc.magiccraft.content.arcana.spell.StoneSkinSpell;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.content.wizarding.spell.ArrestoMomentumSpell;
import tc.magiccraft.content.wizarding.spell.GlaciusSpell;
import tc.magiccraft.content.wizarding.spell.IncendioSpell;
import tc.magiccraft.content.wizarding.spell.LevitationSpell;
import tc.magiccraft.content.wizarding.spell.StupefySpell;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.item.WandAffix;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.AttributeFactors;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.StatModifier;

class ClientUiTest {
    private static final int MAX_DESCRIPTION_LENGTH = 25;

    @Test
    void sixAttributesHaveNamesAndShortDescriptionsInBothLanguages() throws IOException {
        JsonObject chinese = language("zh_cn");
        JsonObject english = language("en_us");

        assertEquals(MagicAttributes.ALL, MagicAttributeView.all().stream().map(MagicAttributeView::attribute).toList());
        assertEquals(6, MagicAttributeView.all().size());
        for (MagicAttributeView view : MagicAttributeView.all()) {
            for (JsonObject language : List.of(chinese, english)) {
                assertTrue(language.has(view.nameKey()), "missing " + view.nameKey());
                assertTrue(language.has(view.descriptionKey()), "missing " + view.descriptionKey());
            }
            assertEquals(view.attribute().get().getDescriptionId(), view.nameKey());
            String description = chinese.get(view.descriptionKey()).getAsString();
            assertTrue(description.length() <= MAX_DESCRIPTION_LENGTH, "too long: " + description);
        }
        assertEquals("提高咒语和攻击的伤害与治疗量", chinese.get("screen.tcmagic.attributes.spell_power.desc").getAsString());
    }

    @Test
    void basicAttackHasWheelIconAndAttackNamingWithoutLegacyPingA() throws IOException {
        JsonObject chinese = language("zh_cn");
        JsonObject english = language("en_us");
        for (var entry : chinese.entrySet()) {
            assertFalse(entry.getValue().getAsString().contains("平A"), "zh_cn still mentions 平A at " + entry.getKey());
        }
        assertEquals("攻击", chinese.get("spell.tcmagic.basic_attack").getAsString());
        assertEquals("Attack", english.get("spell.tcmagic.basic_attack").getAsString());
        assertTrue(chinese.has("spell.tcmagic.basic_attack.description"));
        assertTrue(english.has("spell.tcmagic.basic_attack.description"));

        String iconPath = "/assets/" + WandBasicAttack.ID.getNamespace() + "/textures/gui/spell/" + WandBasicAttack.ID.getPath() + ".png";
        BufferedImage icon = readPng(iconPath);
        assertEquals(16, icon.getWidth());
        assertEquals(16, icon.getHeight());
    }

    @Test
    void languagesNoLongerMentionProficiencyGain() throws IOException {
        for (String code : List.of("zh_cn", "en_us")) {
            for (String key : language(code).keySet()) {
                assertFalse(key.contains("proficiency_gain"), code + " still has " + key);
            }
        }
    }

    @Test
    void attributeValuesAreShownAsPercentages() {
        MagicAttributeView spellPower = MagicAttributeView.all().get(0);
        MagicAttributeView cooldownReduction = MagicAttributeView.all().get(1);

        assertEquals("+0%", spellPower.format(1.0));
        assertEquals("+25%", spellPower.format(1.25));
        assertEquals("+120%", spellPower.format(2.2));
        assertEquals("-10%", spellPower.format(0.9));
        assertEquals("0%", cooldownReduction.format(0.0));
        assertEquals("15%", cooldownReduction.format(0.15));
        assertEquals("2.5%", cooldownReduction.format(0.025));
        assertEquals(0.05, MagicAttributeView.all().get(5).valueOf(null), 1.0E-9);
    }

    @Test
    void everyWizardingSpellHasAnIconTexture() throws IOException {
        assertEquals(26, WizardingSpells.ALL.size() + ArcanaSpells.ALL.size());
        for (Identifier spellId : WizardingSpells.ALL) {
            String path = "/assets/" + spellId.getNamespace() + "/textures/gui/spell/" + spellId.getPath() + ".png";
            BufferedImage image = readPng(path);
            assertEquals(16, image.getWidth(), path + " width");
            assertEquals(16, image.getHeight(), path + " height");
        }
        for (Identifier spellId : ArcanaSpells.ALL) {
            String path = "/assets/" + spellId.getNamespace() + "/textures/gui/spell/" + spellId.getPath() + ".png";
            BufferedImage image = readPng(path);
            assertEquals(16, image.getWidth(), path + " width");
            assertEquals(16, image.getHeight(), path + " height");
        }
    }

    @Test
    void panelTexturesExistWithExpectedDimensions() throws IOException {
        Map<String, int[]> expected = Map.of(
                "panel_tabs", new int[] {PanelTheme.TABS_TEX_W, PanelTheme.TABS_TEX_H},
                "list_rows", new int[] {PanelTheme.ROWS_TEX_W, PanelTheme.ROWS_TEX_H},
                "icon_frames", new int[] {PanelTheme.ICON_FRAMES_TEX_W, PanelTheme.ICON_FRAMES_TEX_H},
                "talent_nodes", new int[] {PanelTheme.NODES_TEX_W, PanelTheme.NODES_TEX_H},
                "widgets", new int[] {PanelTheme.WIDGETS_TEX_W, PanelTheme.WIDGETS_TEX_H});
        for (Map.Entry<String, int[]> entry : expected.entrySet()) {
            String path = "/assets/tcmagic/textures/gui/panel/" + entry.getKey() + ".png";
            BufferedImage image = readPng(path);
            assertEquals(entry.getValue()[0], image.getWidth(), path + " width");
            assertEquals(entry.getValue()[1], image.getHeight(), path + " height");
        }
    }

    @Test
    void panelNineSliceSpritesHaveValidMetadata() throws IOException {
        List<String> sprites = List.of(
                "frame",
                "list_row",
                "list_row_hovered",
                "list_row_selected",
                "card",
                "card_hovered",
                "card_locked");
        for (String name : sprites) {
            String basePath = "/assets/tcmagic/textures/gui/sprites/panel/" + name;
            BufferedImage image = readPng(basePath + ".png");
            String metaPath = basePath + ".png.mcmeta";
            JsonObject meta;
            try (InputStream stream = ClientUiTest.class.getResourceAsStream(metaPath)) {
                assertNotNull(stream, "missing " + metaPath);
                try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    meta = JsonParser.parseReader(reader).getAsJsonObject();
                }
            }
            JsonObject scaling = meta.getAsJsonObject("gui").getAsJsonObject("scaling");
            assertEquals("nine_slice", scaling.get("type").getAsString(), metaPath);
            int width = scaling.get("width").getAsInt();
            int height = scaling.get("height").getAsInt();
            assertEquals(image.getWidth(), width, metaPath + " width");
            assertEquals(image.getHeight(), height, metaPath + " height");
            var borderElement = scaling.get("border");
            int left;
            int top;
            int right;
            int bottom;
            if (borderElement.isJsonPrimitive()) {
                int border = borderElement.getAsInt();
                left = border;
                top = border;
                right = border;
                bottom = border;
            } else {
                JsonObject borderObj = borderElement.getAsJsonObject();
                left = borderObj.get("left").getAsInt();
                top = borderObj.get("top").getAsInt();
                right = borderObj.get("right").getAsInt();
                bottom = borderObj.get("bottom").getAsInt();
            }
            assertTrue(left + right < width, metaPath + " horizontal slice");
            assertTrue(top + bottom < height, metaPath + " vertical slice");
        }
    }

    @Test
    void panelLayoutScalesWithWindowAndKeepsRegionsNonOverlapping() {
        PanelLayout large = PanelLayout.of(640, 360);
        assertEquals(520, large.panel().width());
        assertEquals(300, large.panel().height());
        assertEquals(150, large.leftList().width());
        assertEquals(24, large.nodeSize());
        assertFalse(large.compactCards());

        PanelLayout mid = PanelLayout.of(440, 260);
        assertEquals(374, mid.panel().width());
        assertEquals(221, mid.panel().height());

        PanelLayout laptop = PanelLayout.of(426, 240);
        assertEquals(220, laptop.panel().height());
        assertTrue(laptop.panel().width() >= 360);

        PanelLayout tiny = PanelLayout.of(320, 200);
        assertEquals(360, tiny.panel().width());
        assertEquals(220, tiny.panel().height());
        assertEquals(118, tiny.leftList().width());
        assertEquals(20, tiny.nodeSize());
        assertTrue(tiny.compactCards());

        for (int[] size : List.of(new int[] {360, 220}, new int[] {374, 221}, new int[] {520, 300})) {
            PanelLayout layout = PanelLayout.forPanelSize(size[0], size[1]);
            PanelLayout.Rect panel = layout.panel();
            assertTrue(panel.containsRect(layout.tabBar()));
            assertTrue(panel.containsRect(layout.body()));
            assertTrue(layout.body().containsRect(layout.leftList()));
            assertTrue(layout.body().containsRect(layout.detail()));
            assertTrue(layout.detail().containsRect(layout.talentTrack()));
            assertTrue(layout.detail().containsRect(layout.talentCards()));
            assertFalse(layout.tabBar().intersects(layout.body()));
            assertFalse(layout.leftList().intersects(layout.detail()));
            assertFalse(layout.talentTrack().intersects(layout.talentCards()));
        }
    }

    @Test
    void sixAttributesHaveSixteenPixelIconTextures() throws IOException {
        assertEquals(6, MagicAttributes.ALL.size());
        for (var holder : MagicAttributes.ALL) {
            Identifier id = holder.getId();
            String path = "/assets/" + id.getNamespace() + "/textures/gui/attribute/" + id.getPath() + ".png";
            BufferedImage image = readPng(path);
            assertEquals(16, image.getWidth(), path + " width");
            assertEquals(16, image.getHeight(), path + " height");
        }
    }

    @Test
    void allTalentIconsExistWithSixteenPixelDimensions() throws IOException {
        assertEquals(38, TalentIcons.ALL_ICON_NAMES.size());
        for (String name : TalentIcons.ALL_ICON_NAMES) {
            String path = "/assets/tcmagic/textures/gui/talent/" + name + ".png";
            BufferedImage image = readPng(path);
            assertEquals(16, image.getWidth(), path + " width");
            assertEquals(16, image.getHeight(), path + " height");
        }
    }

    @Test
    void talentOptionIconResolutionCoversStatDefaultDeclaredAndMissingFallback() throws IOException {
        SpellTalents levitationTalents = loadTalents(WizardingSpells.WINGARDIUM_LEVIOSA, new LevitationSpell());
        var existing = (java.util.function.Predicate<Identifier>) loc ->
                ClientUiTest.class.getResource("/assets/" + loc.getNamespace() + "/" + loc.getPath()) != null;

        SpellTalents.Option durationOpt = levitationTalents.option(1, "duration_1").orElseThrow();
        SpellTalents.Option cooldownOpt = levitationTalents.option(1, "cooldown_1").orElseThrow();
        assertEquals(tc.magiccraft.TcMagic.id("stat_duration"), TalentIcons.resolveOptionIcon(durationOpt, existing));
        assertEquals(tc.magiccraft.TcMagic.id("stat_cooldown"), TalentIcons.resolveOptionIcon(cooldownOpt, existing));

        SpellTalents.Option flingOpt = levitationTalents.option(6, "fling").orElseThrow();
        SpellTalents.Option tetherOpt = levitationTalents.option(6, "tether").orElseThrow();
        assertTrue(flingOpt.icon().isPresent() && tetherOpt.icon().isPresent());
        Identifier flingResolved = TalentIcons.resolveOptionIcon(flingOpt, existing);
        Identifier tetherResolved = TalentIcons.resolveOptionIcon(tetherOpt, existing);
        assertFalse(flingResolved.equals(tetherResolved));
        assertEquals(flingOpt.icon().get(), flingResolved);

        SpellTalents.Option missingIconOpt = new SpellTalents.Option(
                "custom_missing",
                List.of(StatModifier.add(SpellStat.POWER, 2.0)),
                Optional.empty(),
                List.of(),
                Optional.of(tc.magiccraft.TcMagic.id("does_not_exist")));
        assertEquals(TalentIcons.GENERIC_ICON, TalentIcons.resolveOptionIcon(missingIconOpt, existing));

        SpellTalents.Option unannotatedPerk = new SpellTalents.Option(
                "plain_perk",
                List.of(),
                Optional.of(tc.magiccraft.TcMagic.id("test/perk")),
                List.of());
        assertEquals(TalentIcons.GENERIC_ICON, TalentIcons.resolveOptionIcon(unannotatedPerk, existing));
    }

    @Test
    void formatsCooldownCompactly() {
        assertEquals("", ClientMagicState.formatCooldown(0));
        assertEquals("0.5", ClientMagicState.formatCooldown(10));
        assertEquals("4.2", ClientMagicState.formatCooldown(84));
        assertEquals("10", ClientMagicState.formatCooldown(200));
        assertEquals("15", ClientMagicState.formatCooldown(290));
    }

    @Test
    void compressesLongKeyLabels() {
        assertEquals("R", ClientMagicState.compactKeyLabel("r"));
        assertEquals("M4", ClientMagicState.compactKeyLabel("Button 4"));
        assertEquals("LEF", ClientMagicState.compactKeyLabel("Left Shift"));
    }

    @Test
    void spellBookEntryHidesDetailsWhenUnlearned() {
        Identifier lumos = WizardingSpells.LUMOS;
        ClientMagicState.SpellBookEntry locked = ClientMagicState.spellEntry(lumos, MagicData.EMPTY);
        assertFalse(locked.learned());
        assertTrue(locked.form().isEmpty());
        assertTrue(locked.values().isEmpty());

        // Also verify formatting helper path when learned
        assertEquals(CastForm.TOGGLE, WizardingSpells.get(lumos).form());
    }

    @Test
    void spellBookEntryReflectsAttributesAndTalentsAndOmitsUndeclaredStats() throws IOException {
        IncendioSpell incendio = new IncendioSpell();
        SpellTalents incendioTalents = loadTalents(WizardingSpells.INCENDIO, incendio);
        MagicData data = MagicData.EMPTY
                .withLearned(WizardingSpells.INCENDIO)
                .withLearned(WizardingSpells.STUPEFY)
                .withLearned(WizardingSpells.APPARATE)
                .withProgress(5, 0)
                .withSpellTalents(WizardingSpells.INCENDIO, List.of("power_1", "duration_2", "ignite_block"));
        AttributeFactors factors = new AttributeFactors(1.5, 0.2, 1.25, 1.5, 1.4);
        Map<Identifier, SpellTalents> defs = Map.of(WizardingSpells.INCENDIO, incendioTalents);

        ClientMagicState.SpellBookEntry entry = ClientMagicState.spellEntry(
                WizardingSpells.INCENDIO, incendio, data, factors, defs);
        assertTrue(entry.learned());
        assertEquals(CastForm.PROJECTILE, entry.form().orElseThrow());
        assertEquals(14.25, entry.values().orElseThrow().power(), 1.0E-6);
        assertEquals(64, entry.values().orElseThrow().cooldownTicks());
        assertEquals(30.0, entry.values().orElseThrow().range(), 1.0E-6);
        assertEquals(180, entry.values().orElseThrow().durationTicks());
        assertTrue(entry.tags().contains(SpellTags.ENVIRONMENT));

        List<Identifier> incendioStats = entry.displayedStats().stream()
                .map(display -> display.stat().id())
                .toList();
        assertTrue(incendioStats.contains(SpellStat.POWER.id()));
        assertFalse(incendioStats.contains(SpellStat.RADIUS.id()));
        assertFalse(incendioStats.contains(SpellStat.HEAL_RATIO.id()));

        ClientMagicState.SpellBookEntry stupefy = ClientMagicState.spellEntry(
                WizardingSpells.STUPEFY, new StupefySpell(), data, AttributeFactors.NEUTRAL, defs);
        List<Identifier> stupefyStats = stupefy.displayedStats().stream()
                .map(display -> display.stat().id())
                .toList();
        assertTrue(stupefyStats.contains(SpellStat.COOLDOWN.id()));
        assertTrue(stupefyStats.contains(SpellStat.POWER.id()));
        assertFalse(stupefyStats.contains(SpellStat.RADIUS.id()));

        ClientMagicState.SpellBookEntry apparate = ClientMagicState.spellEntry(
                WizardingSpells.APPARATE, WizardingSpells.get(WizardingSpells.APPARATE), data, AttributeFactors.NEUTRAL, defs);
        List<Identifier> apparateStats = apparate.displayedStats().stream()
                .map(display -> display.stat().id())
                .toList();
        assertFalse(apparateStats.contains(SpellStat.POWER.id()));
        assertFalse(apparateStats.contains(SpellStat.DURATION.id()));

        ClientMagicState.SpellBookEntry arresto = ClientMagicState.spellEntry(
                WizardingSpells.ARRESTO_MOMENTUM, new ArrestoMomentumSpell(),
                MagicData.EMPTY.withLearned(WizardingSpells.ARRESTO_MOMENTUM),
                AttributeFactors.NEUTRAL, Map.of());
        List<Identifier> arrestoStats = arresto.displayedStats().stream()
                .map(display -> display.stat().id())
                .toList();
        assertFalse(arrestoStats.contains(SpellStat.POWER.id()));
        assertFalse(arrestoStats.contains(SpellStat.RADIUS.id()));

        ClientMagicState.SpellBookEntry scaledIncendio = ClientMagicState.spellEntry(
                WizardingSpells.INCENDIO, incendio,
                MagicData.EMPTY.withLearned(WizardingSpells.INCENDIO),
                new AttributeFactors(1.5, 0.0, 1.0, 1.0, 1.0),
                Map.of(WizardingSpells.INCENDIO, incendioTalents));
        assertEquals(12.0, scaledIncendio.values().orElseThrow().power(), 1.0E-6);

        WandAffix firePowerAffix = new WandAffix(Set.of(SpellTags.FIRE), List.of(StatModifier.multiply(SpellStat.POWER, 0.30)));
        ClientMagicState.SpellBookEntry emberIncendio = ClientMagicState.spellEntry(
                WizardingSpells.INCENDIO, incendio,
                MagicData.EMPTY.withLearned(WizardingSpells.INCENDIO),
                new AttributeFactors(1.5, 0.0, 1.0, 1.0, 1.0),
                Map.of(WizardingSpells.INCENDIO, incendioTalents),
                Optional.of(firePowerAffix));
        assertEquals(15.6, emberIncendio.values().orElseThrow().power(), 1.0E-6);

        GlaciusSpell glacius = new GlaciusSpell();
        ClientMagicState.SpellBookEntry emberGlacius = ClientMagicState.spellEntry(
                WizardingSpells.GLACIUS, glacius,
                MagicData.EMPTY.withLearned(WizardingSpells.GLACIUS),
                new AttributeFactors(1.5, 0.0, 1.0, 1.0, 1.0),
                Map.of(),
                Optional.of(firePowerAffix));
        assertEquals(10.5, emberGlacius.values().orElseThrow().power(), 1.0E-6);
    }

    @Test
    void talentCardStatComparisonsReflectCurrentTalentsAndAttributes() throws IOException {
        LevitationSpell levitation = new LevitationSpell();
        SpellTalents levitationTalents = loadTalents(WizardingSpells.WINGARDIUM_LEVIOSA, levitation);
        Map<Identifier, SpellTalents> defs = Map.of(WizardingSpells.WINGARDIUM_LEVIOSA, levitationTalents);
        MagicData learnedOnly = MagicData.EMPTY.withLearned(WizardingSpells.WINGARDIUM_LEVIOSA).withProgress(3, 0);

        SpellTalents.Option duration1 = levitationTalents.option(1, "duration_1").orElseThrow();
        SpellTalents.Option cooldown1 = levitationTalents.option(1, "cooldown_1").orElseThrow();

        List<TalentPage.StatComparison> durationNeutral = TalentPage.statComparisons(
                WizardingSpells.WINGARDIUM_LEVIOSA, levitation, duration1, learnedOnly, AttributeFactors.NEUTRAL, defs);
        assertEquals(1, durationNeutral.size());
        assertEquals("8 → 10", durationNeutral.get(0).arrowText());

        List<TalentPage.StatComparison> cooldownNeutral = TalentPage.statComparisons(
                WizardingSpells.WINGARDIUM_LEVIOSA, levitation, cooldown1, learnedOnly, AttributeFactors.NEUTRAL, defs);
        assertEquals(1, cooldownNeutral.size());
        assertEquals("6 → 5", cooldownNeutral.get(0).arrowText());

        AttributeFactors longDuration = new AttributeFactors(1.0, 0.0, 1.0, 1.5, 1.0);
        List<TalentPage.StatComparison> durationScaled = TalentPage.statComparisons(
                WizardingSpells.WINGARDIUM_LEVIOSA, levitation, duration1, learnedOnly, longDuration, defs);
        assertEquals(1, durationScaled.size());
        assertEquals("12 → 15", durationScaled.get(0).arrowText());
    }

    @Test
    void attributePageFormatsBonusPoints() {
        assertEquals("3 / 10", AttributePage.formatBonusPoints(3, 10));
    }

    @Test
    void talentTrackStatesAndModifierFormattingFollowProgressionRules() throws IOException {
        IncendioSpell incendio = new IncendioSpell();
        SpellTalents incendioTalents = loadTalents(WizardingSpells.INCENDIO, incendio);
        Map<Identifier, SpellTalents> defs = Map.of(WizardingSpells.INCENDIO, incendioTalents);

        MagicData unlearned = MagicData.EMPTY.withProgress(5, 0);
        assertEquals(TalentProgress.OptionState.UNAVAILABLE,
                TalentProgress.stateOf(WizardingSpells.INCENDIO, 1, "power_1", unlearned, defs));

        MagicData levelThree = MagicData.EMPTY
                .withLearned(WizardingSpells.INCENDIO)
                .withProgress(3, 0)
                .withSpellTalents(WizardingSpells.INCENDIO, List.of("power_1"));
        assertEquals(TalentProgress.OptionState.SELECTED,
                TalentProgress.stateOf(WizardingSpells.INCENDIO, 1, "power_1", levelThree, defs));
        assertEquals(TalentProgress.OptionState.EXCLUDED,
                TalentProgress.stateOf(WizardingSpells.INCENDIO, 1, "cooldown_1", levelThree, defs));
        assertEquals(TalentProgress.OptionState.AVAILABLE,
                TalentProgress.stateOf(WizardingSpells.INCENDIO, 2, "duration_2", levelThree, defs));
        assertEquals(TalentProgress.OptionState.UNAVAILABLE,
                TalentProgress.stateOf(WizardingSpells.INCENDIO, 3, "combust", levelThree, defs));

        MagicData noPointsLeft = levelThree.withProgress(1, 0);
        assertEquals(TalentProgress.OptionState.UNAVAILABLE,
                TalentProgress.stateOf(WizardingSpells.INCENDIO, 2, "duration_2", noPointsLeft, defs));

        assertEquals(20, PanelTheme.talentNodeSprite(1, TalentProgress.OptionState.AVAILABLE).srcW());
        assertEquals(26, PanelTheme.talentNodeSprite(3, TalentProgress.OptionState.SELECTED).srcW());
        assertEquals(26, PanelTheme.talentNodeSprite(6, TalentProgress.OptionState.UNAVAILABLE).srcW());
        assertEquals(30, PanelTheme.talentNodeSprite(10, TalentProgress.OptionState.SELECTED).srcW());

        Component stoneSkinPower = TalentPage.formatStatModifier(new StoneSkinSpell(), StatModifier.add(SpellStat.POWER, 5.0));
        assertEquals("+5", translatableArg(stoneSkinPower, 1));
        Component lifeDrainRatio = TalentPage.formatStatModifier(new LifeDrainSpell(), StatModifier.add(SpellStat.HEAL_RATIO, 0.10));
        assertEquals("+10", translatableArg(lifeDrainRatio, 1));
        Component missilesInterval = TalentPage.formatStatModifier(new ArcaneMissilesSpell(), StatModifier.multiply(SpellStat.FIRE_INTERVAL, -0.15));
        assertEquals("-15", translatableArg(missilesInterval, 1));

        SpellTalents.Option igniteBlock = incendioTalents.option(3, "ignite_block").orElseThrow();
        List<Component> lines = TalentPage.optionEffectLines(WizardingSpells.INCENDIO, incendio, igniteBlock);
        assertEquals(2, lines.size());
        assertEquals("talent.tcmagic.incendio.ignite_block.desc",
                ((TranslatableContents) lines.get(0).getContents()).getKey());
        assertEquals("screen.tcmagic.talents.tags_added",
                ((TranslatableContents) lines.get(1).getContents()).getKey());
    }

    @Test
    void clientMagicStateTracksMultipleConcurrentActiveSpells() {
        ClientMagicState.reset();
        ClientMagicState.setActiveSpells(List.of(WizardingSpells.LUMOS, WizardingSpells.PROTEGO));
        assertTrue(ClientMagicState.isSpellActive(WizardingSpells.LUMOS));
        assertTrue(ClientMagicState.isSpellActive(WizardingSpells.PROTEGO));
        assertFalse(ClientMagicState.isSpellActive(WizardingSpells.STUPEFY));

        ClientMagicState.setActiveSpells(List.of(WizardingSpells.LUMOS));
        assertTrue(ClientMagicState.isSpellActive(WizardingSpells.LUMOS));
        assertFalse(ClientMagicState.isSpellActive(WizardingSpells.PROTEGO));
        ClientMagicState.reset();
    }

    private static JsonObject language(String code) throws IOException {
        String path = "/assets/tcmagic/lang/" + code + ".json";
        try (InputStream stream = ClientUiTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "missing " + path);
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    private static BufferedImage readPng(String resourcePath) throws IOException {
        try (InputStream stream = ClientUiTest.class.getResourceAsStream(resourcePath)) {
            assertNotNull(stream, "missing image " + resourcePath);
            BufferedImage image = ImageIO.read(stream);
            assertNotNull(image, "unreadable image " + resourcePath);
            return image;
        }
    }

    private static SpellTalents loadTalents(Identifier spellId, Spell spell) throws IOException {
        String path = "/data/" + spellId.getNamespace() + "/spell_talents/" + spellId.getPath() + ".json";
        try (InputStream stream = ClientUiTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "missing talents " + path);
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return SpellTalents.parseAndValidate(JsonParser.parseReader(reader), spell).getOrThrow();
            }
        }
    }

    private static String translatableArg(Component component, int siblingIndex) {
        Component target = siblingIndex == 0 ? component : component.getSiblings().get(siblingIndex);
        TranslatableContents contents = (TranslatableContents) target.getContents();
        return String.valueOf(contents.getArgs()[0]);
    }
}
