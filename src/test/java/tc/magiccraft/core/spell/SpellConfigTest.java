package tc.magiccraft.core.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;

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

class SpellConfigTest {
    private static final Identifier SPELL_ID = TcMagic.id("config_test");
    private static final SpellValues DEFAULTS = new SpellValues(200, 16.0, 60, 10);
    private static final SelfSpell SPELL = new SelfSpell() {
        @Override
        public SpellValues defaults() {
            return DEFAULTS;
        }

        @Override
        public void apply(CastContext context) {
        }
    };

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

    /**
     * Registers the spec as a startup config, which FML loads on the spot from a freshly written
     * file of defaults. Returns the loaded file contents so a test can edit them.
     */
    private static CommentedConfig load(ModConfigSpec spec, String name) throws IOException {
        String fileName = "tcmagic-test-" + name + ".toml";
        Files.deleteIfExists(FMLPaths.CONFIGDIR.get().resolve(fileName));
        ModContainer mod = ModList.get().getModContainerById(TcMagic.MODID).orElseThrow();
        ModConfig config = ConfigTracker.INSTANCE.registerConfig(ModConfig.Type.STARTUP, spec, mod, fileName);
        return config.getLoadedConfig().config();
    }
}