package tc.magiccraft.core.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.electronwill.nightconfig.core.CommentedConfig;

import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.item.WandBasicAttack;

class SpellConfigTest {
    private static final Identifier SPELL_ID = TcMagic.id("config_test");
    private static final SpellValues DEFAULTS = new SpellValues(200, 16.0, 60, 10);
    private static final SelfSpell SPELL = spellWith(DEFAULTS);

    @Test
    void usesDefaultsWhileConfigIsNotLoaded() {
        SpellConfig config = new SpellConfig();
        config.define(SPELL_ID, DEFAULTS);
        config.build();

        assertEquals(DEFAULTS, config.values(SPELL_ID, SPELL));
    }

    @Test
    void loadedConfigStartsAtDefaults() throws IOException {
        SpellConfig config = new SpellConfig();
        config.define(SPELL_ID, DEFAULTS);
        load(config.build(), "defaults");

        assertEquals(DEFAULTS, config.values(SPELL_ID, SPELL));
    }

    @Test
    void readsChangedValues() throws IOException {
        SpellConfig config = new SpellConfig();
        config.define(SPELL_ID, DEFAULTS);
        ModConfigSpec spec = config.build();
        CommentedConfig file = load(spec, "changed");

        String section = "spells." + SPELL_ID.getNamespace() + "." + SPELL_ID.getPath() + ".";
        file.set(section + "cooldown_seconds", 4.0);
        file.set(section + "range", 24.5);
        file.set(section + "duration_seconds", 1.5);
        file.set(section + "proficiency", 25);
        spec.afterReload();

        assertEquals(new SpellValues(80, 24.5, 30, 25), config.values(SPELL_ID, SPELL));
    }

    @Test
    void undefinedSpellUsesDefaults() throws IOException {
        SpellConfig config = new SpellConfig();
        load(config.build(), "undefined");

        assertEquals(DEFAULTS, config.values(SPELL_ID, SPELL));
    }

    @Test
    void definesOneEntryPerDeclaredStat() throws IOException {
        Identifier damagingId = TcMagic.id("config_test_damaging");
        SpellStat bounces = new SpellStat(TcMagic.id("bounces"), SpellStat.Scaling.NONE, SpellStat.Format.COUNT);
        SpellValues damaging = SpellValues.builder().cooldown(8.0).range(20.0).scaledPower(5.0).stat(bounces, 2.0).proficiency(10).build();
        SpellConfig config = new SpellConfig();
        config.define(SPELL_ID, DEFAULTS);
        config.define(damagingId, damaging);
        CommentedConfig file = load(config.build(), "declared");

        String plain = "spells." + SPELL_ID.getNamespace() + "." + SPELL_ID.getPath() + ".";
        String withPower = "spells." + damagingId.getNamespace() + "." + damagingId.getPath() + ".";
        assertTrue(file.contains(withPower + "power"), "declared power has an entry");
        assertTrue(file.contains(withPower + "bounces"), "declared extra stat has an entry");
        assertFalse(file.contains(withPower + "duration_seconds"), "undeclared duration has no entry");
        assertFalse(file.contains(withPower + "radius"), "undeclared radius has no entry");
        assertFalse(file.contains(plain + "power"), "spell without power has no power entry");
        assertTrue(file.contains(plain + "cooldown_seconds"));
        assertTrue(file.contains(plain + "range"));
        assertTrue(file.contains(plain + "duration_seconds"));
        assertTrue(file.contains(plain + "proficiency"));
    }

    @Test
    void readsChangedPowerAndKeepsItsScaling() throws IOException {
        Identifier damagingId = TcMagic.id("config_test_power");
        SpellValues damaging = SpellValues.builder().cooldown(4.0).scaledPower(5.0).proficiency(10).build();
        SpellConfig config = new SpellConfig();
        config.define(damagingId, damaging);
        ModConfigSpec spec = config.build();
        CommentedConfig file = load(spec, "power");

        file.set("spells." + damagingId.getNamespace() + "." + damagingId.getPath() + ".power", 7.0);
        spec.afterReload();

        SpellValues loaded = config.values(damagingId, spellWith(damaging));
        assertEquals(7.0, loaded.power());
        assertEquals(14.0, loaded.resolve(List.of(), new AttributeFactors(2.0, 0.0, 1.0, 1.0, 1.0)).power());
    }

    @Test
    void readsTalentsResetXpLevelsDefaultAndOverride() throws IOException {
        SpellConfig config = new SpellConfig();
        ModConfigSpec spec = config.build();
        assertEquals(SpellConfig.DEFAULT_RESET_XP_LEVELS, config.resetXpLevels());

        CommentedConfig file = load(spec, "talents_reset");
        assertEquals(3, config.resetXpLevels());

        file.set("talents.reset_xp_levels", 0);
        spec.afterReload();
        assertEquals(0, config.resetXpLevels());

        file.set("talents.reset_xp_levels", 5);
        spec.afterReload();
        assertEquals(5, config.resetXpLevels());
    }

    @Test
    void definesAndReloadsBasicAttackEntries() throws IOException {
        Identifier coreId = TcMagic.id("test_core");
        WandBasicAttack defaults = new WandBasicAttack(
                0xFFD447, 24.0, 2.5F, 0.15, 10, WandBasicAttack.BasicAttackEffect.CHAIN, 0, 1, 4.0, 0.60, 1.30F);
        SpellConfig config = new SpellConfig();
        config.defineBasicAttack(coreId, defaults);
        ModConfigSpec spec = config.build();
        CommentedConfig file = load(spec, "basic_attacks");

        String section = "basic_attacks." + coreId.getNamespace() + "." + coreId.getPath() + ".";
        assertTrue(file.contains(section + "damage"));
        assertTrue(file.contains(section + "cooldown_ticks"));
        assertTrue(file.contains(section + "chain_range"));

        file.set(section + "damage", 4.0);
        file.set(section + "cooldown_ticks", 8);
        file.set(section + "range", 30.0);
        file.set(section + "chain_range", 6.0);
        file.set(section + "chain_damage_ratio", 0.75);
        spec.afterReload();

        WandBasicAttack loaded = config.basicAttack(coreId, defaults);
        assertEquals(4.0F, loaded.damage());
        assertEquals(8, loaded.cooldownTicks());
        assertEquals(30.0, loaded.range());
        assertEquals(6.0, loaded.chainRange());
        assertEquals(0.75, loaded.chainDamageRatio());
        assertEquals(WandBasicAttack.BasicAttackEffect.CHAIN, loaded.effect());
    }

    @Test
    void resetsCustomValuesAndWritesRevisionWhenRevisionKeyIsMissing() throws IOException {
        Identifier coreId = TcMagic.id("rev_test_core");
        WandBasicAttack coreDefaults = new WandBasicAttack(
                0x7CE8FF, 24.0, 3.0F, 0.15, 10, WandBasicAttack.BasicAttackEffect.NONE, 0, 1, 0.0, 0.0, 1.2F);
        String fileName = "tcmagic-test-missing-revision.toml";
        Path configFile = FMLPaths.CONFIGDIR.get().resolve(fileName);
        Files.createDirectories(configFile.getParent());
        Files.writeString(configFile, """
                [spells.tcmagic.config_test]
                cooldown_seconds = 42.0
                range = 99.0
                duration_seconds = 12.0
                proficiency = 77

                [basic_attacks.tcmagic.rev_test_core]
                damage = 88.0
                cooldown_ticks = 30
                """);

        SpellConfig config = new SpellConfig();
        config.define(SPELL_ID, DEFAULTS);
        config.defineBasicAttack(coreId, coreDefaults);
        ModConfigSpec spec = config.build();
        CommentedConfig loaded = loadExisting(spec, fileName);

        assertEquals(SpellConfig.RevisionUpdate.RESET, config.applyDefaultsRevision());
        assertEquals(SpellConfig.RevisionUpdate.CURRENT, config.applyDefaultsRevision());
        assertEquals(DEFAULTS, config.values(SPELL_ID, SPELL));
        assertEquals(coreDefaults.damage(), config.basicAttack(coreId, coreDefaults).damage());
        assertEquals(coreDefaults.cooldownTicks(), config.basicAttack(coreId, coreDefaults).cooldownTicks());
        assertEquals(SpellConfig.DEFAULTS_REVISION, loaded.<Integer>get("defaults_revision"));
        assertTrue(Files.readString(configFile).contains("defaults_revision = " + SpellConfig.DEFAULTS_REVISION));
    }

    @Test
    void preservesCustomValuesWhenRevisionMatchesCurrent() throws IOException {
        Identifier coreId = TcMagic.id("rev_keep_core");
        WandBasicAttack coreDefaults = new WandBasicAttack(
                0x7CE8FF, 24.0, 3.0F, 0.15, 10, WandBasicAttack.BasicAttackEffect.NONE, 0, 1, 0.0, 0.0, 1.2F);
        String fileName = "tcmagic-test-current-revision.toml";
        Path configFile = FMLPaths.CONFIGDIR.get().resolve(fileName);
        Files.createDirectories(configFile.getParent());
        Files.writeString(configFile, """
                defaults_revision = %d

                [spells.tcmagic.config_test]
                cooldown_seconds = 4.0
                range = 24.5
                duration_seconds = 1.5
                proficiency = 25

                [basic_attacks.tcmagic.rev_keep_core]
                damage = 7.5
                cooldown_ticks = 8
                """.formatted(SpellConfig.DEFAULTS_REVISION));

        SpellConfig config = new SpellConfig();
        config.define(SPELL_ID, DEFAULTS);
        config.defineBasicAttack(coreId, coreDefaults);
        ModConfigSpec spec = config.build();
        loadExisting(spec, fileName);

        assertEquals(SpellConfig.RevisionUpdate.CURRENT, config.applyDefaultsRevision());
        assertEquals(new SpellValues(80, 24.5, 30, 25), config.values(SPELL_ID, SPELL));
        assertEquals(7.5F, config.basicAttack(coreId, coreDefaults).damage());
        assertEquals(8, config.basicAttack(coreId, coreDefaults).cooldownTicks());
    }

    private static SelfSpell spellWith(SpellValues defaults) {
        return new SelfSpell() {
            @Override
            public SpellValues defaults() {
                return defaults;
            }

            @Override
            public boolean apply(CastContext context) {
                return true;
            }
        };
    }

    /**
     * Registers the spec as a startup config, which FML loads on the spot from a freshly written
     * file of defaults. Returns the loaded file contents so a test can edit them.
     */
    private static CommentedConfig load(ModConfigSpec spec, String name) throws IOException {
        String fileName = "tcmagic-test-" + name + ".toml";
        Files.deleteIfExists(FMLPaths.CONFIGDIR.get().resolve(fileName));
        return loadExisting(spec, fileName);
    }

    private static CommentedConfig loadExisting(ModConfigSpec spec, String fileName) {
        ModContainer mod = ModList.get().getModContainerById(TcMagic.MODID).orElseThrow();
        ModConfig config = ConfigTracker.INSTANCE.registerConfig(ModConfig.Type.STARTUP, spec, mod, fileName);
        return config.getLoadedConfig().config();
    }
}
