package tc.magiccraft.gametest;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WandCores;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.core.MagicItems;
import tc.magiccraft.core.item.WandItem;

/** End-to-end tests for chest loot injections and worldgen/biome modifier loading (Group 15). */
final class LootGameTests {
    private static final ResourceKey<LootTable> ABANDONED_MINESHAFT = vanillaLoot("chests/abandoned_mineshaft");
    private static final ResourceKey<LootTable> NETHER_BRIDGE = vanillaLoot("chests/nether_bridge");
    private static final ResourceKey<LootTable> IGLOO_CHEST = vanillaLoot("chests/igloo_chest");
    private static final ResourceKey<LootTable> END_CITY_TREASURE = vanillaLoot("chests/end_city_treasure");

    private LootGameTests() {
    }

    static void register() {
        registerChestInjections();
        registerWorldgenAndBiomeModifiersLoaded();
    }

    private static void registerChestInjections() {
        TcMagicGameTests.test("loot/chest_injections_and_factory_cores", helper -> {
            ServerLevel level = helper.getLevel();

            var mineshaftState = new Object() {
                boolean vanillaItem;
                boolean moonstone;
                boolean mandrakeSeedling;
                boolean prospectorStaff;
                boolean prospectorCoreless = true;
            };
            rollUntil(level, ABANDONED_MINESHAFT, 500, 10000L, stack -> {
                Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if ("minecraft".equals(itemId.getNamespace())) {
                    mineshaftState.vanillaItem = true;
                }
                if (stack.is(WizardingItems.MOONSTONE.get())) {
                    mineshaftState.moonstone = true;
                }
                if (stack.is(WizardingItems.MANDRAKE_SEEDLING.get())) {
                    mineshaftState.mandrakeSeedling = true;
                }
                if (stack.is(WizardingItems.PROSPECTOR_STAFF.get())) {
                    mineshaftState.prospectorStaff = true;
                    if (WandItem.core(stack).isPresent()) {
                        mineshaftState.prospectorCoreless = false;
                    }
                }
            }, () -> mineshaftState.vanillaItem
                    && mineshaftState.moonstone
                    && mineshaftState.mandrakeSeedling
                    && mineshaftState.prospectorStaff);
            helper.assertTrue(mineshaftState.vanillaItem, "abandoned_mineshaft preserves vanilla loot");
            helper.assertTrue(mineshaftState.moonstone, "abandoned_mineshaft drops moonstone");
            helper.assertTrue(mineshaftState.mandrakeSeedling, "abandoned_mineshaft drops mandrake_seedling");
            helper.assertTrue(mineshaftState.prospectorStaff, "abandoned_mineshaft drops prospector_staff");
            helper.assertTrue(mineshaftState.prospectorCoreless, "prospector_staff spawns without wand core");

            assertChestWandWithCore(helper, level, NETHER_BRIDGE, 500, 20000L,
                    WizardingItems.EMBER_STAFF.get(), WandCores.PHOENIX_FEATHER, "nether_bridge");
            assertChestWandWithCore(helper, level, IGLOO_CHEST, 300, 30000L,
                    WizardingItems.FROSTWHISPER_STAFF.get(), WandCores.UNICORN_HAIR, "igloo_chest");

            var endCityState = new Object() {
                boolean elderWandWithCore;
                boolean arcaneInsight;
            };
            rollUntil(level, END_CITY_TREASURE, 800, 40000L, stack -> {
                if (stack.is(WizardingItems.ELDER_WAND.get())
                        && WandItem.core(stack).equals(Optional.of(WandCores.THESTRAL_TAIL_HAIR))) {
                    endCityState.elderWandWithCore = true;
                }
                if (stack.is(MagicItems.ARCANE_INSIGHT.get())) {
                    endCityState.arcaneInsight = true;
                }
            }, () -> endCityState.elderWandWithCore && endCityState.arcaneInsight);
            helper.assertTrue(endCityState.elderWandWithCore, "end_city_treasure drops elder_wand with thestral_tail_hair core");
            helper.assertTrue(endCityState.arcaneInsight, "end_city_treasure drops arcane_insight");
            helper.succeed();
        });
    }

    private static void registerWorldgenAndBiomeModifiersLoaded() {
        TcMagicGameTests.test("worldgen/features_and_biome_modifiers_loaded", helper -> {
            RegistryAccess access = helper.getLevel().registryAccess();
            HolderLookup.RegistryLookup<ConfiguredFeature<?, ?>> configured = access.lookupOrThrow(Registries.CONFIGURED_FEATURE);
            HolderLookup.RegistryLookup<PlacedFeature> placed = access.lookupOrThrow(Registries.PLACED_FEATURE);
            HolderLookup.RegistryLookup<BiomeModifier> modifiers = access.lookupOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS);
            HolderLookup.RegistryLookup<Biome> biomes = access.lookupOrThrow(Registries.BIOME);

            List<String> plants = List.of("wild_mandrake", "wild_dittany", "wild_venomous_tentacula", "wild_moondew");
            for (String plant : plants) {
                Identifier id = TcMagic.id(plant);
                helper.assertTrue(configured.get(ResourceKey.create(Registries.CONFIGURED_FEATURE, id)).isPresent(),
                        "missing configured_feature " + id);
                helper.assertTrue(placed.get(ResourceKey.create(Registries.PLACED_FEATURE, id)).isPresent(),
                        "missing placed_feature " + id);
                Identifier addId = TcMagic.id("add_" + plant);
                helper.assertTrue(modifiers.get(ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, addId)).isPresent(),
                        "missing biome_modifier " + addId);
            }

            for (String spawn : List.of("spawn_cornish_pixie", "spawn_niffler", "spawn_dementor")) {
                Identifier id = TcMagic.id(spawn);
                helper.assertTrue(modifiers.get(ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, id)).isPresent(),
                        "missing biome_modifier " + id);
            }

            assertBiomeHas(helper, biomes, Biomes.FOREST, MobCategory.MONSTER, WizardingEntities.CORNISH_PIXIE.get(), "wild_dittany");
            assertBiomeHas(helper, biomes, Biomes.PLAINS, MobCategory.CREATURE, WizardingEntities.NIFFLER.get(), "wild_moondew");
            assertBiomeHas(helper, biomes, Biomes.SWAMP, MobCategory.MONSTER, WizardingEntities.DEMENTOR.get(), "wild_mandrake");
            assertBiomeHasFeature(helper, biomes, Biomes.JUNGLE, "wild_venomous_tentacula");
            helper.succeed();
        });
    }

    private static void assertChestWandWithCore(
            GameTestHelper helper,
            ServerLevel level,
            ResourceKey<LootTable> tableKey,
            int maxRolls,
            long seedBase,
            Item expectedWand,
            Identifier expectedCore,
            String chestName) {
        var state = new Object() {
            boolean found;
        };
        rollUntil(level, tableKey, maxRolls, seedBase, stack -> {
            if (stack.is(expectedWand) && WandItem.core(stack).equals(Optional.of(expectedCore))) {
                state.found = true;
            }
        }, () -> state.found);
        helper.assertTrue(state.found, chestName + " drops " + BuiltInRegistries.ITEM.getKey(expectedWand) + " with core " + expectedCore);
    }

    private static void rollUntil(
            ServerLevel level,
            ResourceKey<LootTable> tableKey,
            int maxRolls,
            long seedBase,
            Consumer<ItemStack> observer,
            BooleanSupplier done) {
        LootTable table = level.getServer().reloadableRegistries().getLootTable(tableKey);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .create(LootContextParamSets.CHEST);
        for (int roll = 0; roll < maxRolls; roll++) {
            for (ItemStack stack : table.getRandomItems(params, seedBase + roll)) {
                observer.accept(stack);
            }
            if (done.getAsBoolean()) {
                return;
            }
        }
    }

    private static void assertBiomeHas(
            GameTestHelper helper,
            HolderLookup.RegistryLookup<Biome> biomes,
            ResourceKey<Biome> biomeKey,
            MobCategory category,
            EntityType<?> expectedEntity,
            String expectedFeaturePath) {
        Biome biome = biomes.getOrThrow(biomeKey).value();
        Set<EntityType<?>> spawns = biome.getMobSettings().getMobs(category).unwrap().stream()
                .map(Weighted::value)
                .map(MobSpawnSettings.SpawnerData::type)
                .collect(Collectors.toSet());
        helper.assertTrue(spawns.contains(expectedEntity),
                biomeKey.identifier() + " missing mob spawn " + BuiltInRegistries.ENTITY_TYPE.getKey(expectedEntity));
        helper.assertFalse(spawns.contains(WizardingEntities.TROLL.get()),
                biomeKey.identifier() + " must not naturally spawn troll");
        helper.assertFalse(spawns.contains(WizardingEntities.UMBRAL_ARCHMAGE.get()),
                biomeKey.identifier() + " must not naturally spawn umbral_archmage");
        assertBiomeHasFeature(helper, biomes, biomeKey, expectedFeaturePath);
    }

    private static void assertBiomeHasFeature(
            GameTestHelper helper,
            HolderLookup.RegistryLookup<Biome> biomes,
            ResourceKey<Biome> biomeKey,
            String expectedFeaturePath) {
        Biome biome = biomes.getOrThrow(biomeKey).value();
        List<HolderSet<PlacedFeature>> steps = biome.getGenerationSettings().features();
        int stepIndex = GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
        helper.assertTrue(steps.size() > stepIndex, biomeKey.identifier() + " missing vegetal_decoration step");
        Identifier expectedId = TcMagic.id(expectedFeaturePath);
        boolean present = steps.get(stepIndex).stream()
                .map(Holder::unwrapKey)
                .flatMap(Optional::stream)
                .anyMatch(key -> key.identifier().equals(expectedId));
        helper.assertTrue(present, biomeKey.identifier() + " missing placed_feature " + expectedId);
    }

    private static ResourceKey<LootTable> vanillaLoot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace(path));
    }
}
