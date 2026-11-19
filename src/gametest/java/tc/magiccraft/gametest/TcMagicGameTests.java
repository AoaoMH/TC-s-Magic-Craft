package tc.magiccraft.gametest;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(TcMagicGameTests.MODID)
public final class TcMagicGameTests {
    public static final String MODID = "tcmagic_gametest";
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final int DEFAULT_MAX_TICKS = 100;
    /** Free space, in blocks, kept around every test so neighbouring tests cannot interfere. */
    private static final int PADDING = 8;
    private static final Duration AREA_LOAD_TIMEOUT = Duration.ofSeconds(20);

    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, MODID);
    private static final List<TestCase> CASES = new ArrayList<>();

    /** Tests that change world-wide state run in their own batch, with that state set for them. */
    public enum Environment {
        DEFAULT,
        PVP_OFF,
        DATAPACK_RELOAD,
        TALENT_OVERRIDE,
        WEATHER,
        PEACEFUL,
        BOSS_PEACEFUL,
        BOSS_RITUAL,
        DEMENTOR_COMBAT,
        DEMENTOR_LUMOS
    }

    public TcMagicGameTests(IEventBus modEventBus) {
        TestSpells.register(modEventBus);
        SmokeGameTests.register();
        PlayerDataGameTests.register();
        CastingGameTests.register();
        CastFormGameTests.register();
        DamageAndWorldGameTests.register();
        WandGameTests.register();
        SpellLearningGameTests.register();
        WizardingSpellGameTests.register();
        WizardingTalentGameTests.register();
        CombatSpellGameTests.register();
        SupportSpellGameTests.register();
        WorldSpellGameTests.register();
        ProgressionGameTests.register();
        SpellMarksGameTests.register();
        MagicItemGameTests.register();
        PlantGameTests.register();
        CreatureGameTests.register();
        BossGameTests.register();
        LootGameTests.register();
        FUNCTIONS.register(modEventBus);
        modEventBus.addListener(TcMagicGameTests::registerTests);
    }

    public static void test(String name, Consumer<GameTestHelper> body) {
        test(name, Environment.DEFAULT, DEFAULT_MAX_TICKS, body);
    }

    public static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        test(name, Environment.DEFAULT, maxTicks, body);
    }

    public static void test(String name, Environment environment, Consumer<GameTestHelper> body) {
        test(name, environment, DEFAULT_MAX_TICKS, body);
    }

    public static void test(String name, Environment environment, int maxTicks, Consumer<GameTestHelper> body) {
        Consumer<GameTestHelper> inOpenSpace = helper -> {
            TestInstanceBlockEntity instance = helper.testInfo.getTestInstanceBlockEntity();
            // The framework boxes the 1x1x1 structure in barriers; tests use the padded space around it instead.
            instance.removeBarriers();
            tickEntitiesInWholeArea(helper, instance);
            body.accept(helper);
        };
        CASES.add(new TestCase(name, environment, maxTicks, FUNCTIONS.register(name, () -> inOpenSpace)));
    }

    /**
     * The framework only makes sure entities tick in the structure's own chunk. Without this, a bolt
     * or a mob in the padded space may sit in a chunk that never ticks, and "nothing was hit" passes for the wrong reason.
     */
    private static void tickEntitiesInWholeArea(GameTestHelper helper, TestInstanceBlockEntity instance) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> chunks = instance.getTestBoundingBox().intersectingChunks().toList();
        chunks.forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), true));
        while (level.getChunkSource().pollTask()) {
            // Drain pending chunk promotions so forced chunks enter entity-ticking before waiting.
        }
        chunks.forEach(chunk -> {
            if (!level.areEntitiesActuallyLoadedAndTicking(chunk)) {
                level.waitForEntities(chunk, 0);
            }
        });
        BooleanSupplier ready = () -> chunks.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking);
        // Wall-clock, not ticks: the test server runs ticks back to back, faster than chunks load.
        long deadline = System.nanoTime() + AREA_LOAD_TIMEOUT.toNanos();
        level.getServer().managedBlock(() -> ready.getAsBoolean() || System.nanoTime() > deadline);
        if (!ready.getAsBoolean()) {
            helper.fail("The test area is not ticking entities after " + AREA_LOAD_TIMEOUT.toSeconds() + " seconds");
        }
    }
    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> defaultEnvironment = event.registerEnvironment(id("default"));
        Holder<TestEnvironmentDefinition<?>> pvpOff = event.registerEnvironment(id("pvp_off"),
                new TestEnvironmentDefinition.SetGameRules(new GameRuleMap.Builder().set(GameRules.PVP, false).build()));
        Holder<TestEnvironmentDefinition<?>> datapackReload = event.registerEnvironment(id("datapack_reload"));
        Holder<TestEnvironmentDefinition<?>> talentOverride = event.registerEnvironment(id("talent_override"));
        Holder<TestEnvironmentDefinition<?>> weather = event.registerEnvironment(id("weather"));
        Holder<TestEnvironmentDefinition<?>> peaceful = event.registerEnvironment(id("peaceful"));
        Holder<TestEnvironmentDefinition<?>> bossPeaceful = event.registerEnvironment(id("boss_peaceful"));
        Holder<TestEnvironmentDefinition<?>> bossRitual = event.registerEnvironment(id("boss_ritual"));
        Holder<TestEnvironmentDefinition<?>> dementorCombat = event.registerEnvironment(id("dementor_combat"));
        Holder<TestEnvironmentDefinition<?>> dementorLumos = event.registerEnvironment(id("dementor_lumos"));
        for (TestCase testCase : CASES) {
            Holder<TestEnvironmentDefinition<?>> environment = switch (testCase.environment()) {
                case DEFAULT -> defaultEnvironment;
                case PVP_OFF -> pvpOff;
                case DATAPACK_RELOAD -> datapackReload;
                case TALENT_OVERRIDE -> talentOverride;
                case WEATHER -> weather;
                case PEACEFUL -> peaceful;
                case BOSS_PEACEFUL -> bossPeaceful;
                case BOSS_RITUAL -> bossRitual;
                case DEMENTOR_COMBAT -> dementorCombat;
                case DEMENTOR_LUMOS -> dementorLumos;
            };
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(
                    environment, EMPTY_STRUCTURE, testCase.maxTicks(), 0, true, Rotation.NONE, false, 1, 1, false, PADDING);
            event.registerTest(id(testCase.name()), new FunctionGameTestInstance(testCase.function().getKey(), data));
        }
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    private record TestCase(
            String name,
            Environment environment,
            int maxTicks,
            DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> function) {
    }
}
