package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import tc.magiccraft.content.arcana.ArcanaSpells;
import tc.magiccraft.content.arcana.spell.OreSenseSpell;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.content.wizarding.spell.HerbivicusSpell;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicBlocks;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.block.ConjuredStoneBlock;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.network.OreSensePayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSelection;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;

/** End-to-end tests for all 6 world & resource spells (Group 11) and their talent options. */
final class WorldSpellGameTests {
    private WorldSpellGameTests() {
    }

    static void register() {
        registerDefodio();
        registerAguamenti();
        registerHerbivicus();
        registerConjureStone();
        registerSmelt();
        registerOreSense();

        Map<Identifier, Item> materials = Map.of(
                WizardingSpells.DEFODIO, Items.IRON_PICKAXE,
                WizardingSpells.AGUAMENTI, Items.WATER_BUCKET,
                WizardingSpells.HERBIVICUS, Items.BONE_BLOCK,
                ArcanaSpells.ORE_SENSE, Items.COMPASS,
                ArcanaSpells.SMELT, Items.FURNACE,
                ArcanaSpells.CONJURE_STONE, Items.STONE_BRICKS);
        SpellLearningGameTests.registerBookRecipes(materials);
    }

    private static void registerDefodio() {
        TcMagicGameTests.test("defodio/mines_stone_in_6_ticks_and_rejects_unmineable", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, WizardingSpells.DEFODIO);
            SpellSelection.select(caster, WizardingSpells.DEFODIO);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)));

            BlockPos obsidianPos = new BlockPos(4, 1, 1);
            helper.setBlock(obsidianPos, Blocks.OBSIDIAN);
            aimAtBlock(caster, helper, obsidianPos);
            helper.assertValueEqual(SpellCasting.pressUse(caster), CastResult.NO_TARGET, "iron tier cannot mine obsidian");
            assertBlock(helper, obsidianPos, Blocks.OBSIDIAN);
            helper.assertFalse(MagicData.of(caster).isOnCooldown(WizardingSpells.DEFODIO, helper.getLevel().getGameTime()), "no cooldown on failed cast");

            BlockPos bedrockPos = new BlockPos(4, 1, 2);
            helper.setBlock(bedrockPos, Blocks.BEDROCK);
            aimAtBlock(caster, helper, bedrockPos);
            helper.assertValueEqual(SpellCasting.pressUse(caster), CastResult.NO_TARGET, "cannot mine bedrock");
            assertBlock(helper, bedrockPos, Blocks.BEDROCK);

            BlockPos immunePos = new BlockPos(4, 1, 3);
            helper.setBlock(immunePos, Blocks.POLISHED_DIORITE);
            aimAtBlock(caster, helper, immunePos);
            helper.assertValueEqual(SpellCasting.pressUse(caster), CastResult.NO_TARGET, "cannot mine defodio_immune block");
            assertBlock(helper, immunePos, Blocks.POLISHED_DIORITE);

            BlockPos stonePos = new BlockPos(4, 1, 0);
            helper.setBlock(stonePos, Blocks.STONE);
            caster.setGameMode(GameType.ADVENTURE);
            aimAtBlock(caster, helper, stonePos);
            helper.assertValueEqual(SpellCasting.pressUse(caster), CastResult.NO_TARGET, "adventure mode does not mine");
            assertBlock(helper, stonePos, Blocks.STONE);

            caster.setGameMode(GameType.SURVIVAL);
            aimAtBlock(caster, helper, stonePos);
            helper.assertValueEqual(SpellCasting.pressUse(caster), CastResult.SUCCESS, "start channeling stone");
            helper.runAfterDelay(5, () -> assertBlock(helper, stonePos, Blocks.STONE));
            helper.runAfterDelay(6, () -> {
                assertBlock(helper, stonePos, Blocks.AIR);
                helper.assertTrue(countItems(helper, stonePos, 2.0, Items.COBBLESTONE) >= 1, "stone dropped cobblestone");
                SpellCasting.releaseUse(caster);
                helper.succeed();
            });
        });

        TcMagicGameTests.test("defodio/sustained_wall_mining_and_cancel_behaviors", helper -> {
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    helper.setBlock(new BlockPos(x, -1, z), Blocks.STONE);
                }
            }
            ServerPlayer wallMiner = caster(helper, WizardingSpells.DEFODIO);
            SpellSelection.select(wallMiner, WizardingSpells.DEFODIO);
            wallMiner.snapTo(helper.absoluteVec(new Vec3(-4.5, 0, 0.5)), -90.0F, 0.0F);
            for (int x = -4; x <= 3; x++) {
                helper.setBlock(new BlockPos(x, 1, 0), Blocks.STONE);
            }
            helper.assertValueEqual(SpellCasting.pressUse(wallMiner), CastResult.SUCCESS, "start wall channel");

            ServerPlayer releaseCaster = caster(helper, WizardingSpells.DEFODIO);
            SpellSelection.select(releaseCaster, WizardingSpells.DEFODIO);
            releaseCaster.snapTo(helper.absoluteVec(new Vec3(-4.5, 0, 3.5)));
            BlockPos releaseBlock = new BlockPos(-1, 1, 3);
            helper.setBlock(releaseBlock, Blocks.STONE);
            aimAtBlock(releaseCaster, helper, releaseBlock);
            helper.assertValueEqual(SpellCasting.pressUse(releaseCaster), CastResult.SUCCESS, "start release test");

            ServerPlayer reAimCaster = caster(helper, WizardingSpells.DEFODIO);
            SpellSelection.select(reAimCaster, WizardingSpells.DEFODIO);
            reAimCaster.snapTo(helper.absoluteVec(new Vec3(-4.5, 0, -3.5)));
            BlockPos blockA = new BlockPos(-1, 1, -3);
            BlockPos blockB = new BlockPos(-1, 1, -4);
            helper.setBlock(blockA, Blocks.STONE);
            helper.setBlock(blockB, Blocks.STONE);
            aimAtBlock(reAimCaster, helper, blockA);
            helper.assertValueEqual(SpellCasting.pressUse(reAimCaster), CastResult.SUCCESS, "start re-aim test");

            helper.runAfterDelay(3, () -> {
                SpellCasting.releaseUse(releaseCaster);
                helper.assertFalse(SpellCasting.isActive(releaseCaster, WizardingSpells.DEFODIO), "channel stopped on release");
                helper.assertTrue(MagicData.of(releaseCaster).isOnCooldown(WizardingSpells.DEFODIO, helper.getLevel().getGameTime()), "cooldown started on release");
                aimAtBlock(reAimCaster, helper, blockB);
            });

            helper.runAfterDelay(10, () -> {
                assertBlock(helper, releaseBlock, Blocks.STONE);
                assertBlock(helper, blockA, Blocks.STONE);
                assertBlock(helper, blockB, Blocks.AIR);
                SpellCasting.releaseUse(reAimCaster);
            });

            helper.runAfterDelay(55, () -> {
                int mined = 0;
                for (int x = -4; x <= 3; x++) {
                    if (helper.getBlockState(new BlockPos(x, 1, 0)).isAir()) {
                        mined++;
                    }
                }
                helper.assertValueEqual(mined, 8, "all 8 blocks in thick wall mined within 3s without releasing");
                SpellCasting.releaseUse(wallMiner);
                helper.succeed();
            });
        });
    }

    private static void registerAguamenti() {
        TcMagicGameTests.test("aguamenti/places_water_fills_cauldron_wets_farmland_and_douses_fire", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, WizardingSpells.AGUAMENTI);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)));

            BlockPos wallPos = new BlockPos(4, 0, 0);
            helper.setBlock(wallPos, Blocks.STONE);
            aimAtBlock(caster, helper, wallPos);
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.AGUAMENTI), CastResult.SUCCESS, "place water");
            assertBlock(helper, new BlockPos(3, 0, 0), Blocks.WATER);

            resetCooldown(caster, WizardingSpells.AGUAMENTI);
            BlockPos cauldronPos = new BlockPos(3, 0, 3);
            helper.setBlock(cauldronPos, Blocks.CAULDRON);
            aimAtBlock(caster, helper, cauldronPos);
            SpellCasting.cast(caster, WizardingSpells.AGUAMENTI);
            assertBlock(helper, cauldronPos, Blocks.WATER_CAULDRON);
            helper.assertValueEqual(helper.getBlockState(cauldronPos).getValue(LayeredCauldronBlock.LEVEL), LayeredCauldronBlock.MAX_FILL_LEVEL, "full cauldron");

            resetCooldown(caster, WizardingSpells.AGUAMENTI);
            BlockPos farmPos = new BlockPos(0, 0, 4);
            BlockPos outerFarmPos = new BlockPos(0, 0, 7);
            helper.setBlock(farmPos, Blocks.FARMLAND);
            helper.setBlock(outerFarmPos, Blocks.FARMLAND);
            aimAtBlock(caster, helper, farmPos);
            SpellCasting.cast(caster, WizardingSpells.AGUAMENTI);
            helper.assertValueEqual(helper.getBlockState(farmPos).getValue(FarmlandBlock.MOISTURE), FarmlandBlock.MAX_MOISTURE, "wet farmland");
            helper.assertValueEqual(helper.getBlockState(outerFarmPos).getValue(FarmlandBlock.MOISTURE), FarmlandBlock.MAX_MOISTURE, "base wet radius 4 wets farmland 3 blocks away");

            resetCooldown(caster, WizardingSpells.AGUAMENTI);
            Blaze baseBlaze = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(-4.5, 0, 4.5));
            baseBlaze.igniteForSeconds(5.0F);
            helper.setBlock(new BlockPos(-6, 0, 4), Blocks.STONE);
            aimAt(caster, baseBlaze);
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.AGUAMENTI), CastResult.SUCCESS, "base water bolt hits blaze");
            assertApprox(helper, baseBlaze.getMaxHealth() - baseBlaze.getHealth(), 7.5, "base water bolt deals 5.0 * 1.5 water weakness = 7.5");
            helper.assertFalse(baseBlaze.isOnFire(), "water bolt extinguished blaze");
            helper.assertTrue(baseBlaze.getDeltaMovement().lengthSqr() > 0.05, "water bolt pushed blaze");
            assertBlock(helper, new BlockPos(-5, 0, 4), Blocks.AIR);

            resetCooldown(caster, WizardingSpells.AGUAMENTI);
            BlockPos fireWall = new BlockPos(-4, 0, 0);
            BlockPos fireBase = new BlockPos(-3, -1, 1);
            BlockPos firePos = new BlockPos(-3, 0, 1);
            helper.setBlock(fireWall, Blocks.STONE);
            helper.setBlock(fireBase, Blocks.NETHERRACK);
            helper.setBlock(firePos, Blocks.FIRE);
            Zombie burning = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(-2.5, 0, 2.0));
            burning.igniteForSeconds(10.0F);
            aimAtBlock(caster, helper, fireWall);
            SpellCasting.cast(caster, WizardingSpells.AGUAMENTI);
            assertBlock(helper, new BlockPos(-3, 0, 0), Blocks.WATER);
            assertBlock(helper, firePos, Blocks.AIR);
            helper.assertFalse(burning.isOnFire(), "extinguished burning zombie");
            helper.succeed();
        });

        TcMagicGameTests.test("aguamenti/nether_evaporation_and_nether_water_talent", helper -> {
            ServerLevel overworld = helper.getLevel();
            ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
            helper.assertTrue(nether != null, "nether exists");
            ServerPlayer caster = caster(helper, WizardingSpells.AGUAMENTI);
            ServerPlayer netherCaster = talentedCaster(helper, WizardingSpells.AGUAMENTI,
                    "cooldown_1", "radius_2", "irrigate", "range_4", "power_5", "fire_brigade",
                    "radius_7", "range_8", "nether_water");
            BlockPos platform = new BlockPos(0, 64, 0);
            for (int dx = -2; dx <= 3; dx++) {
                for (int dy = 1; dy <= 3; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        nether.setBlockAndUpdate(platform.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                    }
                }
            }
            nether.setBlockAndUpdate(platform, Blocks.NETHERRACK.defaultBlockState());
            nether.setBlockAndUpdate(platform.above(), Blocks.FIRE.defaultBlockState());
            nether.setBlockAndUpdate(platform.east(2), Blocks.NETHERRACK.defaultBlockState());
            nether.setBlockAndUpdate(platform.east(2).above(), Blocks.AIR.defaultBlockState());
            nether.setBlockAndUpdate(platform.west(1), Blocks.NETHERRACK.defaultBlockState());
            nether.setBlockAndUpdate(platform.west(1).above(), Blocks.AIR.defaultBlockState());
            nether.setBlockAndUpdate(platform.west(1).above(2), Blocks.AIR.defaultBlockState());

            try {
                caster.teleportTo(nether, platform.west(1).getX() + 0.5, platform.getY() + 1.0, platform.getZ() + 0.5, Set.of(), 0.0F, 0.0F, false);
                caster.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(platform));
                helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.AGUAMENTI), CastResult.SUCCESS, "nether extinguish cast");
                helper.assertFalse(nether.getBlockState(platform.above()).is(Blocks.WATER), "no water placed in nether");
                helper.assertTrue(nether.getBlockState(platform.above()).isAir(), "fire still extinguished in nether");
                caster.teleportTo(overworld, 0.5, 0.0, 0.5, Set.of(), 0.0F, 0.0F, false);

                netherCaster.teleportTo(nether, platform.west(1).getX() + 0.5, platform.getY() + 1.0, platform.getZ() + 0.5, Set.of(), 0.0F, 0.0F, false);
                netherCaster.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(platform.east(2)).add(0.0, 0.45, 0.0));
                helper.assertValueEqual(SpellCasting.cast(netherCaster, WizardingSpells.AGUAMENTI), CastResult.SUCCESS, "nether_water cast");
                helper.assertTrue(nether.getBlockState(platform.east(2).above()).is(Blocks.WATER), "nether_water placed water in nether");
            } finally {
                caster.teleportTo(overworld, 0.5, 0.0, 0.5, Set.of(), 0.0F, 0.0F, false);
                netherCaster.teleportTo(overworld, 0.5, 0.0, 0.5, Set.of(), 0.0F, 0.0F, false);
                nether.setBlockAndUpdate(platform.above(), Blocks.AIR.defaultBlockState());
                nether.setBlockAndUpdate(platform.east(2).above(), Blocks.AIR.defaultBlockState());
            }
            helper.succeed();
        });

        TcMagicGameTests.test("aguamenti/talent_water_jet_irrigate_fire_brigade_siphon_and_water_prison", helper -> {
            floor(helper);
            ServerPlayer jetCaster = talentedCaster(helper, WizardingSpells.AGUAMENTI,
                    "cooldown_1", "radius_2", "water_jet");
            jetCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)));
            Blaze blaze = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(4.5, 0, 0.5));
            BlockPos backWall = new BlockPos(6, 0, 0);
            helper.setBlock(backWall, Blocks.STONE);
            aimAt(jetCaster, blaze);
            helper.assertValueEqual(SpellCasting.cast(jetCaster, WizardingSpells.AGUAMENTI), CastResult.SUCCESS, "water jet cast");
            assertApprox(helper, blaze.getMaxHealth() - blaze.getHealth(), 11.25, "water jet hurt blaze for 5.0 * 1.5 * 1.5 = 11.25");
            helper.assertTrue(blaze.getDeltaMovement().x > 0.3, "water jet pushed blaze");
            assertBlock(helper, new BlockPos(5, 0, 0), Blocks.AIR);

            ServerPlayer irrigateCaster = talentedCaster(helper, WizardingSpells.AGUAMENTI,
                    "cooldown_1", "radius_2", "irrigate", "range_4", "power_5", "fire_brigade");
            irrigateCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            BlockPos farm = new BlockPos(3, 0, 4);
            BlockPos crop = new BlockPos(3, 1, 4);
            BlockPos farFarm = new BlockPos(3, 0, -3);
            BlockPos farCrop = new BlockPos(3, 1, -3);
            helper.setBlock(farm, Blocks.FARMLAND);
            helper.setBlock(crop, Blocks.WHEAT);
            helper.setBlock(farFarm, Blocks.FARMLAND);
            helper.setBlock(farCrop, Blocks.WHEAT);
            aimAtBlock(irrigateCaster, helper, farm);
            SpellCasting.cast(irrigateCaster, WizardingSpells.AGUAMENTI);
            helper.assertValueEqual(helper.getBlockState(farm).getValue(FarmlandBlock.MOISTURE), FarmlandBlock.MAX_MOISTURE, "irrigated farmland");
            helper.assertValueEqual(((CropBlock) Blocks.WHEAT).getAge(helper.getBlockState(crop)), 1, "crop grew one stage");
            helper.assertValueEqual(helper.getBlockState(farFarm).getValue(FarmlandBlock.MOISTURE), FarmlandBlock.MAX_MOISTURE, "irrigate wet radius 7 wets 7 blocks away");
            helper.assertValueEqual(((CropBlock) Blocks.WHEAT).getAge(helper.getBlockState(farCrop)), 1, "irrigate grows crop 7 blocks away");
            helper.assertTrue(irrigateCaster.hasEffect(MobEffects.FIRE_RESISTANCE), "fire brigade granted fire resistance");

            ServerPlayer siphonCaster = talentedCaster(helper, WizardingSpells.AGUAMENTI,
                    "cooldown_1", "radius_2", "irrigate", "range_4", "power_5", "siphon");
            siphonCaster.snapTo(helper.absoluteVec(new Vec3(-4.5, 0, 0.5)));
            BlockPos lavaPos = new BlockPos(-2, 0, 0);
            helper.setBlock(lavaPos, Blocks.LAVA);
            aimAtBlock(siphonCaster, helper, lavaPos);
            helper.assertValueEqual(SpellCasting.cast(siphonCaster, WizardingSpells.AGUAMENTI), CastResult.SUCCESS, "siphon lava");
            assertBlock(helper, lavaPos, Blocks.AIR);

            ServerPlayer prisonCaster = talentedCaster(helper, WizardingSpells.AGUAMENTI,
                    "cooldown_1", "radius_2", "irrigate", "range_4", "power_5", "siphon",
                    "radius_7", "range_8", "cooldown_9", "water_prison");
            prisonCaster.snapTo(helper.absoluteVec(new Vec3(-4.5, 0, -4.5)));
            Creeper creeper = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(-1.5, 0, -4.5));
            aimAt(prisonCaster, creeper);
            SpellCasting.cast(prisonCaster, WizardingSpells.AGUAMENTI);
            helper.assertTrue(creeper.hasEffect(MagicEffects.ROOTED), "water prison rooted air-breathing creeper");

            resetCooldown(prisonCaster, WizardingSpells.AGUAMENTI);
            Drowned drowned = helper.spawnWithNoFreeWill(EntityType.DROWNED, new Vec3(-1.5, 0, -2.5));
            aimAt(prisonCaster, drowned);
            SpellCasting.cast(prisonCaster, WizardingSpells.AGUAMENTI);
            helper.assertFalse(drowned.hasEffect(MagicEffects.ROOTED), "underwater breather is immune to water prison");
            helper.succeed();
        });

        TcMagicGameTests.test("aguamenti/talent_rainmaker", TcMagicGameTests.Environment.WEATHER, helper -> {
            ServerLevel level = helper.getLevel();
            level.getServer().setWeatherParameters(6000, 0, false, false);
            level.setRainLevel(0.0F);
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.AGUAMENTI,
                    "cooldown_1", "radius_2", "irrigate", "range_4", "power_5", "siphon",
                    "radius_7", "range_8", "cooldown_9", "rainmaker");
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 40.0, 0.5)));
            caster.setXRot(-85.0F);
            boolean castOk = false;
            try {
                helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.AGUAMENTI), CastResult.SUCCESS, "rainmaker cast");
                long remaining = MagicData.of(caster).cooldownRemaining(WizardingSpells.AGUAMENTI, level.getGameTime());
                helper.assertTrue(remaining >= 11990L, "rainmaker cooldown is 10 minutes: " + remaining);
                castOk = true;
            } finally {
                if (!castOk) {
                    level.getServer().setWeatherParameters(6000, 0, false, false);
                    level.setRainLevel(0.0F);
                }
            }
            helper.runAfterDelay(25, () -> {
                try {
                    helper.assertTrue(level.isRaining(), "weather changed to rain");
                    helper.succeed();
                } finally {
                    level.getServer().setWeatherParameters(6000, 0, false, false);
                    level.setRainLevel(0.0F);
                }
            });
        });
    }

    private static void registerHerbivicus() {
        TcMagicGameTests.test("herbivicus/grows_crops_and_fails_when_mature", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, WizardingSpells.HERBIVICUS);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)));
            BlockPos farm = new BlockPos(3, 0, 0);
            BlockPos crop = new BlockPos(3, 1, 0);
            BlockPos edgeFarm = new BlockPos(6, 0, 0);
            BlockPos edgeCrop = new BlockPos(6, 1, 0);
            helper.setBlock(farm, Blocks.FARMLAND);
            helper.setBlock(crop, Blocks.WHEAT);
            helper.setBlock(edgeFarm, Blocks.FARMLAND);
            helper.setBlock(edgeCrop, Blocks.WHEAT);

            caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(3.5, 1.05, 0.5)));
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.HERBIVICUS), CastResult.SUCCESS, "grow young wheat");
            int centerAge = ((CropBlock) Blocks.WHEAT).getAge(helper.getBlockState(crop));
            int edgeAge = ((CropBlock) Blocks.WHEAT).getAge(helper.getBlockState(edgeCrop));
            helper.assertTrue(centerAge >= 4, "two bonemeal attempts grew center wheat at least 4 stages: " + centerAge);
            helper.assertTrue(edgeAge > 0, "radius 3 reached crop 3 blocks away: " + edgeAge);

            resetCooldown(caster, WizardingSpells.HERBIVICUS);
            helper.setBlock(crop, ((CropBlock) Blocks.WHEAT).getStateForAge(((CropBlock) Blocks.WHEAT).getMaxAge()));
            helper.setBlock(edgeCrop, ((CropBlock) Blocks.WHEAT).getStateForAge(((CropBlock) Blocks.WHEAT).getMaxAge()));
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.HERBIVICUS), CastResult.NO_TARGET, "mature wheat fails");
            helper.assertFalse(MagicData.of(caster).isOnCooldown(WizardingSpells.HERBIVICUS, helper.getLevel().getGameTime()), "no cooldown on mature crops");
            helper.succeed();
        });

        TcMagicGameTests.test("herbivicus/talent_harvest_and_lush", helper -> {
            floor(helper);
            ServerPlayer harvestCaster = talentedCaster(helper, WizardingSpells.HERBIVICUS,
                    "radius_1", "power_2", "harvest");
            harvestCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)));
            BlockPos farm = new BlockPos(3, 0, 0);
            BlockPos crop = new BlockPos(3, 1, 0);
            helper.setBlock(farm, Blocks.FARMLAND);
            helper.setBlock(crop, ((CropBlock) Blocks.WHEAT).getStateForAge(((CropBlock) Blocks.WHEAT).getMaxAge()));
            aimAtBlock(harvestCaster, helper, crop);
            helper.assertValueEqual(SpellCasting.cast(harvestCaster, WizardingSpells.HERBIVICUS), CastResult.SUCCESS, "harvest mature wheat");
            helper.assertValueEqual(((CropBlock) Blocks.WHEAT).getAge(helper.getBlockState(crop)), 0, "replanted at age 0");
            helper.assertTrue(countItems(helper, crop, 2.0, Items.WHEAT) >= 1, "dropped wheat");

            ServerPlayer lushCaster = talentedCaster(helper, WizardingSpells.HERBIVICUS,
                    "radius_1", "power_2", "lush");
            lushCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            BlockPos sand = new BlockPos(4, 0, 4);
            BlockPos cane = new BlockPos(4, 1, 4);
            BlockPos water = new BlockPos(5, 0, 4);
            BlockPos vineWall = new BlockPos(4, 2, 6);
            BlockPos vinePos = new BlockPos(4, 2, 5);
            helper.setBlock(water, Blocks.WATER);
            helper.setBlock(sand, Blocks.SAND);
            helper.setBlock(cane, Blocks.SUGAR_CANE);
            helper.setBlock(vineWall, Blocks.STONE);
            helper.setBlock(vinePos, Blocks.VINE.defaultBlockState().setValue(VineBlock.SOUTH, true));
            aimAtBlock(lushCaster, helper, cane);
            helper.assertValueEqual(SpellCasting.cast(lushCaster, WizardingSpells.HERBIVICUS), CastResult.SUCCESS, "lush cast");
            assertBlock(helper, cane.above(), Blocks.SUGAR_CANE);
            assertBlock(helper, vinePos.below(), Blocks.VINE);
            helper.succeed();
        });

        TcMagicGameTests.test("herbivicus/talent_entangle_fertile_thorns_and_vitality", helper -> {
            floor(helper);
            ServerPlayer entangleCaster = talentedCaster(helper, WizardingSpells.HERBIVICUS,
                    "radius_1", "power_2", "harvest", "cooldown_4", "power_5", "entangle",
                    "range_7", "radius_8", "power_9", "thorns");
            entangleCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)));
            BlockPos marker = new BlockPos(4, 0, 0);
            helper.setBlock(marker, Blocks.DIRT);
            Creeper hostile = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 1.0, 0.5));
            aimAtBlock(entangleCaster, helper, marker);
            helper.assertValueEqual(SpellCasting.cast(entangleCaster, WizardingSpells.HERBIVICUS), CastResult.SUCCESS, "entangle + thorns");
            helper.assertTrue(hostile.hasEffect(MagicEffects.ROOTED), "entangled creeper");
            helper.runAfterDelay(85, () -> {
                assertApprox(helper, hostile.getMaxHealth() - hostile.getHealth(), 10.0, "thorns dealt 2 dmg/s * 5 = 10");
            });

            ServerPlayer fertileVitalCaster = talentedCaster(helper, WizardingSpells.HERBIVICUS,
                    "radius_1", "power_2", "lush", "cooldown_4", "power_5", "fertile_soil",
                    "range_7", "radius_8", "power_9", "vitality");
            fertileVitalCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            BlockPos farm = new BlockPos(3, 0, 4);
            BlockPos crop = new BlockPos(3, 1, 4);
            helper.setBlock(farm, Blocks.FARMLAND);
            helper.setBlock(crop, Blocks.WHEAT);
            Cow babyCow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(3.5, 1.0, 4.5));
            babyCow.setBaby(true);
            aimAtBlock(fertileVitalCaster, helper, farm);
            helper.assertValueEqual(SpellCasting.cast(fertileVitalCaster, WizardingSpells.HERBIVICUS), CastResult.SUCCESS, "fertile + vitality");
            helper.assertTrue(babyCow.hasEffect(MobEffects.REGENERATION), "vitality regen");
            helper.assertFalse(babyCow.isBaby(), "baby animal matured immediately");
            helper.assertTrue(HerbivicusSpell.isFertileFarmland(helper.getLevel(), helper.absolutePos(farm)), "fertile farmland registered");
            helper.runAfterDelay(86, helper::succeed);
        });
    }

    private static void registerConjureStone() {
        TcMagicGameTests.test("conjure_stone/bridges_skips_chest_and_expires", TcMagicGameTests.Environment.TALENT_OVERRIDE, 100, helper -> {
            floor(helper);
            BlockPos cliff = new BlockPos(2, 0, 0);
            helper.setBlock(cliff, Blocks.STONE);
            helper.setBlock(new BlockPos(4, 0, 0), Blocks.CHEST);

            Map<Identifier, SpellTalents> backup = SpellTalentsManager.all();
            SpellTalentsManager.setAll(Map.of(ArcanaSpells.CONJURE_STONE, shortDurationConjureTrack(backup.get(ArcanaSpells.CONJURE_STONE))));
            try {
                ServerPlayer quickCaster = talentedCaster(helper, ArcanaSpells.CONJURE_STONE, "duration_1");
                quickCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 1.0, 0.5)), -90.0F, 0.0F);
                aimAtBlock(quickCaster, helper, cliff);
                helper.assertValueEqual(SpellCasting.cast(quickCaster, ArcanaSpells.CONJURE_STONE), CastResult.SUCCESS, "bridge cast");
                assertBlock(helper, new BlockPos(3, 0, 0), MagicBlocks.CONJURED_STONE.get());
                assertBlock(helper, new BlockPos(4, 0, 0), Blocks.CHEST);
                assertBlock(helper, new BlockPos(5, 0, 0), MagicBlocks.CONJURED_STONE.get());
                assertBlock(helper, new BlockPos(6, 0, 0), MagicBlocks.CONJURED_STONE.get());
                assertBlock(helper, new BlockPos(7, 0, 0), MagicBlocks.CONJURED_STONE.get());
                assertBlock(helper, new BlockPos(8, 0, 0), MagicBlocks.CONJURED_STONE.get());

                ServerPlayer groundCaster = caster(helper, ArcanaSpells.CONJURE_STONE);
                groundCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0.0, -3.5)), -90.0F, -45.0F);
                groundCaster.setOnGround(true);
                for (int x = 1; x <= 6; x++) {
                    helper.setBlock(new BlockPos(x, -1, -4), Blocks.AIR);
                }
                helper.assertValueEqual(SpellCasting.cast(groundCaster, ArcanaSpells.CONJURE_STONE), CastResult.SUCCESS, "ground miss bridge cast");
                for (int x = 1; x <= 6; x++) {
                    assertBlock(helper, new BlockPos(x, -1, -4), MagicBlocks.CONJURED_STONE.get());
                }

                helper.runAfterDelay(25, () -> {
                    assertBlock(helper, new BlockPos(3, 0, 0), Blocks.AIR);
                    assertBlock(helper, new BlockPos(4, 0, 0), Blocks.CHEST);
                    assertBlock(helper, new BlockPos(5, 0, 0), Blocks.AIR);
                    assertBlock(helper, new BlockPos(6, 0, 0), Blocks.AIR);
                    assertBlock(helper, new BlockPos(7, 0, 0), Blocks.AIR);
                    assertBlock(helper, new BlockPos(8, 0, 0), Blocks.AIR);
                    helper.succeed();
                });
            } finally {
                SpellTalentsManager.setAll(backup);
            }
        });

        TcMagicGameTests.test("conjure_stone/scheduled_expiry_survives_save_and_reload", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, ArcanaSpells.CONJURE_STONE);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 1.0, 0.5)), -90.0F, 0.0F);
            BlockPos cliff = new BlockPos(2, 0, 0);
            helper.setBlock(cliff, Blocks.STONE);
            aimAtBlock(caster, helper, cliff);
            helper.assertValueEqual(SpellCasting.cast(caster, ArcanaSpells.CONJURE_STONE), CastResult.SUCCESS, "conjure cast");

            ServerLevel level = helper.getLevel();
            BlockPos absPos = helper.absolutePos(new BlockPos(3, 0, 0));
            helper.assertTrue(level.getBlockTicks().hasScheduledTick(absPos, MagicBlocks.CONJURED_STONE.get()), "tick scheduled");
            LevelChunk chunk = level.getChunkAt(absPos);
            long now = level.getGameTime();
            var packed = chunk.getTicksForSerialization(now);
            var codec = SavedTick.codec(BuiltInRegistries.BLOCK.byNameCodec());
            List<SavedTick<Block>> reloadedList = new ArrayList<>();
            for (SavedTick<Block> tick : packed.blocks()) {
                Tag encoded = codec.encodeStart(NbtOps.INSTANCE, tick).getOrThrow();
                reloadedList.add(codec.parse(NbtOps.INSTANCE, encoded).getOrThrow());
            }
            LevelChunkTicks<Block> reloadedChunkTicks = new LevelChunkTicks<>(reloadedList);
            reloadedChunkTicks.unpack(now);
            helper.assertTrue(reloadedChunkTicks.hasScheduledTick(absPos, MagicBlocks.CONJURED_STONE.get()),
                    "conjured_stone tick survives chunk tick save/reload");
            helper.succeed();
        });

        TcMagicGameTests.test("conjure_stone/talent_wall_step_permanent_spiked_cage_and_fist", helper -> {
            floor(helper);
            ServerPlayer wallCaster = talentedCaster(helper, ArcanaSpells.CONJURE_STONE,
                    "power_1", "cooldown_2", "stone_wall", "duration_4", "range_5", "permanent");
            wallCaster.getInventory().add(new ItemStack(Items.COBBLESTONE, 3));
            wallCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)), -90.0F, 0.0F);
            BlockPos anchor = new BlockPos(3, 0, 0);
            helper.setBlock(anchor, Blocks.STONE);
            aimAtBlock(wallCaster, helper, anchor);
            helper.assertValueEqual(SpellCasting.cast(wallCaster, ArcanaSpells.CONJURE_STONE), CastResult.SUCCESS, "permanent wall");
            helper.assertValueEqual(wallCaster.getInventory().countItem(Items.COBBLESTONE), 0, "consumed 3 cobblestone");
            int cobbleCount = 0;
            for (int dz = -5; dz <= 5; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    if (helper.getBlockState(new BlockPos(2, dy, dz)).is(Blocks.COBBLESTONE)) {
                        cobbleCount++;
                    }
                }
            }
            helper.assertValueEqual(cobbleCount, 3, "placed only as many as cobblestone available");

            ServerPlayer stepCaster = talentedCaster(helper, ArcanaSpells.CONJURE_STONE,
                    "power_1", "cooldown_2", "stepping_stone", "duration_4", "range_5", "spiked_stone",
                    "power_7", "duration_8", "cooldown_9", "stone_fist");
            stepCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 3.0, 4.5)), -90.0F, -20.0F);
            stepCaster.fallDistance = 12.0F;
            helper.assertValueEqual(SpellCasting.cast(stepCaster, ArcanaSpells.CONJURE_STONE), CastResult.SUCCESS, "stepping stone in air");
            BlockPos underPos = new BlockPos(0, 2, 4);
            assertBlock(helper, underPos, MagicBlocks.CONJURED_STONE.get());
            helper.assertTrue(helper.getBlockState(underPos).getValue(ConjuredStoneBlock.SPIKED), "spiked property set");
            helper.assertValueEqual(stepCaster.fallDistance, 0.0, "fall distance reset");

            // Test spiked_stone stepOn and stone_fist
            Creeper victim = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(0.5, 3.0, 4.5));
            helper.getBlockState(underPos).getBlock().stepOn(helper.getLevel(), helper.absolutePos(underPos), helper.getBlockState(underPos), victim);
            assertApprox(helper, victim.getMaxHealth() - victim.getHealth(), 2.0, "spiked stone dealt 2 damage");
            helper.assertTrue(victim.hasEffect(MobEffects.SLOWNESS), "spiked stone slowed victim");

            resetCooldown(stepCaster, ArcanaSpells.CONJURE_STONE);
            BlockPos fistAnchor = new BlockPos(3, 0, -4);
            helper.setBlock(fistAnchor, Blocks.STONE);
            Creeper fistVictim = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 1.0, -4.5));
            stepCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)), -90.0F, 0.0F);
            aimAtBlock(stepCaster, helper, fistAnchor);
            double beforeHp = fistVictim.getHealth();
            SpellCasting.cast(stepCaster, ArcanaSpells.CONJURE_STONE);
            assertApprox(helper, beforeHp - fistVictim.getHealth(), 8.0, "stone fist dealt 8 damage");
            helper.assertTrue(fistVictim.getDeltaMovement().y > 0.4, "stone fist launched creature up");

            ServerPlayer cageCaster = talentedCaster(helper, ArcanaSpells.CONJURE_STONE,
                    "power_1", "cooldown_2", "stone_wall", "duration_4", "range_5", "spiked_stone",
                    "power_7", "duration_8", "cooldown_9", "stone_cage");
            cageCaster.snapTo(helper.absoluteVec(new Vec3(-5.5, 0, -4.5)));
            Creeper cageTarget = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(-2.5, 0, -4.5));
            aimAt(cageCaster, cageTarget);
            helper.assertValueEqual(SpellCasting.cast(cageCaster, ArcanaSpells.CONJURE_STONE), CastResult.SUCCESS, "stone cage cast");
            BlockPos cPos = new BlockPos(-3, 0, -5);
            assertBlock(helper, cPos.north(), MagicBlocks.CONJURED_STONE.get());
            assertBlock(helper, cPos.above(2), MagicBlocks.CONJURED_STONE.get());
            helper.succeed();
        });
    }

    private static void registerSmelt() {
        TcMagicGameTests.test("smelt/smelts_raw_iron_respects_limit_and_fails_on_unsmeltable", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, ArcanaSpells.SMELT);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)));
            ItemEntity fiveRaw = helper.spawnItem(Items.RAW_IRON, new Vec3(4.5, 0.5, 0.5));
            fiveRaw.setItem(new ItemStack(Items.RAW_IRON, 5));
            aimAt(caster, fiveRaw);
            helper.assertValueEqual(SpellCasting.cast(caster, ArcanaSpells.SMELT), CastResult.SUCCESS, "smelt 5 raw iron");
            helper.assertValueEqual(countItems(helper, new BlockPos(4, 0, 0), 2.0, Items.IRON_INGOT), 5, "5 iron ingots");

            resetCooldown(caster, ArcanaSpells.SMELT);
            ItemEntity twentyRaw = helper.spawnItem(Items.RAW_IRON, new Vec3(4.5, 0.5, 3.5));
            twentyRaw.setItem(new ItemStack(Items.RAW_IRON, 20));
            aimAt(caster, twentyRaw);
            helper.assertValueEqual(SpellCasting.cast(caster, ArcanaSpells.SMELT), CastResult.SUCCESS, "smelt max 16");
            helper.assertValueEqual(countItems(helper, new BlockPos(4, 0, 3), 2.0, Items.IRON_INGOT), 16, "16 smelted");
            helper.assertValueEqual(countItems(helper, new BlockPos(4, 0, 3), 2.0, Items.RAW_IRON), 4, "4 remaining");

            resetCooldown(caster, ArcanaSpells.SMELT);
            ItemEntity slab = helper.spawnItem(Items.COBBLESTONE_SLAB, new Vec3(4.5, 0.5, -3.5));
            aimAt(caster, slab);
            helper.assertValueEqual(SpellCasting.cast(caster, ArcanaSpells.SMELT), CastResult.NO_TARGET, "unsmeltable fails");
            helper.assertFalse(MagicData.of(caster).isOnCooldown(ArcanaSpells.SMELT, helper.getLevel().getGameTime()), "no cooldown");
            helper.succeed();
        });

        TcMagicGameTests.test("smelt/talent_lava_touch_cooking_enrich_residual_pocket_and_scorch", helper -> {
            floor(helper);
            ServerPlayer blockCaster = talentedCaster(helper, ArcanaSpells.SMELT,
                    "power_1", "power_2", "lava_touch", "cooldown_4", "range_5", "residual_heat");
            blockCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)));
            BlockPos sandPos = new BlockPos(4, 1, 0);
            helper.setBlock(sandPos, Blocks.SAND);
            aimAtBlock(blockCaster, helper, sandPos);
            helper.assertValueEqual(SpellCasting.cast(blockCaster, ArcanaSpells.SMELT), CastResult.SUCCESS, "lava touch sand -> glass");
            assertBlock(helper, sandPos, Blocks.GLASS);

            resetCooldown(blockCaster, ArcanaSpells.SMELT);
            BlockPos orePos = new BlockPos(4, 1, 1);
            helper.setBlock(orePos, Blocks.IRON_ORE);
            aimAtBlock(blockCaster, helper, orePos);
            SpellCasting.cast(blockCaster, ArcanaSpells.SMELT);
            assertBlock(helper, orePos, Blocks.AIR);
            helper.assertTrue(countItems(helper, orePos, 2.0, Items.IRON_INGOT) >= 1, "iron ore smelted to ingot");
            Vec3 oreVec = helper.absoluteVec(new Vec3(4.5, 1.5, 1.5));
            List<ExperienceOrb> orbs = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class,
                    new AABB(oreVec, oreVec).inflate(3.0));
            helper.assertFalse(orbs.isEmpty(), "residual heat spawned xp orb");

            ServerPlayer cookCaster = talentedCaster(helper, ArcanaSpells.SMELT,
                    "power_1", "power_2", "cooking", "cooldown_4", "range_5", "enrich",
                    "power_7", "power_8", "power_9", "pocket_furnace");
            cookCaster.snapTo(helper.absoluteVec(new Vec3(-4.5, 0, 0.5)));
            ItemEntity beef = helper.spawnItem(Items.BEEF, new Vec3(-1.5, 0.5, 0.5));
            beef.setItem(new ItemStack(Items.BEEF, 5));
            ItemEntity ores = helper.spawnItem(Items.RAW_IRON, new Vec3(-1.5, 0.5, 0.5));
            ores.setItem(new ItemStack(Items.RAW_IRON, 32));
            aimAt(cookCaster, ores);
            SpellCasting.cast(cookCaster, ArcanaSpells.SMELT);
            helper.assertValueEqual(countItems(helper, new BlockPos(-2, 0, 0), 2.5, Items.COOKED_BEEF), 5, "cooking smoked food for free");
            helper.assertTrue(countItems(helper, new BlockPos(-2, 0, 0), 2.5, Items.IRON_INGOT) >= 32, "enrich smelted ores");

            resetCooldown(cookCaster, ArcanaSpells.SMELT);
            cookCaster.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.RAW_GOLD, 16));
            cookCaster.setXRot(-85.0F);
            helper.assertValueEqual(SpellCasting.cast(cookCaster, ArcanaSpells.SMELT), CastResult.SUCCESS, "pocket furnace");
            helper.assertTrue(cookCaster.getOffhandItem().is(Items.GOLD_INGOT), "pocket furnace smelted offhand stack");
            helper.assertTrue(cookCaster.getOffhandItem().getCount() >= 16, "offhand stack converted");

            ServerPlayer scorchCaster = talentedCaster(helper, ArcanaSpells.SMELT,
                    "power_1", "power_2", "cooking", "cooldown_4", "range_5", "residual_heat",
                    "power_7", "power_8", "power_9", "scorch");
            scorchCaster.snapTo(helper.absoluteVec(new Vec3(-4.5, 0, -4.5)));
            Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(-1.5, 0, -4.5));
            cow.setHealth(4.0F);
            aimAt(scorchCaster, cow);
            SpellCasting.cast(scorchCaster, ArcanaSpells.SMELT);
            helper.runAfterDelay(5, () -> {
                helper.assertFalse(cow.isAlive(), "scorch killed low-hp cow");
                helper.assertTrue(countItems(helper, new BlockPos(-2, 0, -5), 3.0, Items.COOKED_BEEF) >= 1, "scorch dropped cooked beef");
                helper.succeed();
            });
        });
    }

    private static void registerOreSense() {
        TcMagicGameTests.test("ore_sense/sends_only_to_caster_respects_range_and_server_cap", helper -> {
            ServerLevel level = helper.getLevel();
            ServerPlayer caster = caster(helper, ArcanaSpells.ORE_SENSE);
            ServerPlayer bystander = TestPlayers.spawn(helper, 1.5, 45.0, 1.5);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 45.0, 0.5)));

            BlockPos nearOre = new BlockPos(0, 53, 0);
            BlockPos farOre = new BlockPos(0, 65, 0);
            BlockPos stoneBlock = new BlockPos(1, 47, 0);
            BlockPos nearDiamond = new BlockPos(2, 46, 0);
            helper.setBlock(nearOre, Blocks.IRON_ORE);
            helper.setBlock(farOre, Blocks.DIAMOND_ORE);
            helper.setBlock(stoneBlock, Blocks.STONE);
            helper.setBlock(nearDiamond, Blocks.DIAMOND_ORE);

            List<ServerPlayer> recipients = new ArrayList<>();
            List<OreSensePayload> received = new ArrayList<>();
            BiConsumer<ServerPlayer, OreSensePayload> observer = (player, payload) -> {
                recipients.add(player);
                received.add(payload);
            };
            OreSensePayload.setSendObserverForTest(observer);
            try {
                helper.assertValueEqual(SpellCasting.cast(caster, ArcanaSpells.ORE_SENSE), CastResult.SUCCESS, "ore sense cast");
                helper.assertValueEqual(recipients, List.of(caster), "payload sent only to caster");
                Map<BlockPos, OreSensePayload.BlockHighlight> byPos = new java.util.HashMap<>();
                for (OreSensePayload.BlockHighlight highlight : received.getFirst().blocks()) {
                    byPos.put(highlight.pos(), highlight);
                }
                helper.assertTrue(byPos.containsKey(helper.absolutePos(nearOre)), "found near ore within 12 blocks");
                helper.assertTrue(byPos.containsKey(helper.absolutePos(nearDiamond)), "found near diamond ore");
                helper.assertFalse(byPos.containsKey(helper.absolutePos(farOre)), "excluded ore 20 blocks away");
                helper.assertFalse(byPos.containsKey(helper.absolutePos(stoneBlock)), "excluded stone");
                helper.assertValueEqual(byPos.get(helper.absolutePos(nearOre)).blockId(), BuiltInRegistries.BLOCK.getKey(Blocks.IRON_ORE), "highlight carries blockId");
                helper.assertTrue(byPos.get(helper.absolutePos(nearOre)).color() != byPos.get(helper.absolutePos(nearDiamond)).color(),
                        "base ore_sense gives distinct colors by ore type");

                ServerPlayer maxCaster = talentedCaster(helper, ArcanaSpells.ORE_SENSE,
                        "radius_1", "cooldown_2", "treasure_hunt", "radius_4", "radius_5", "ore_filter");
                maxCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 45.0, 0.5)));
                maxCaster.getAttribute(MagicAttributes.EFFECT_AREA).setBaseValue(3.0);
                maxCaster.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.DIAMOND));
                // Raw radius = (12 + 3 + 3 + 3) * 3.0 * 2.0 = 126, must clamp at server config 32
                BlockPos insideCapOre = new BlockPos(0, 76, 0);
                BlockPos outsideCapOre = new BlockPos(0, 79, 0);
                helper.setBlock(insideCapOre, Blocks.DIAMOND_ORE);
                helper.setBlock(outsideCapOre, Blocks.DIAMOND_ORE);

                recipients.clear();
                received.clear();
                SpellCasting.cast(maxCaster, ArcanaSpells.ORE_SENSE);
                Set<BlockPos> capped = Set.copyOf(received.getFirst().blocks().stream().map(OreSensePayload.BlockHighlight::pos).toList());
                helper.assertTrue(capped.contains(helper.absolutePos(insideCapOre)), "found ore inside 32-block cap");
                helper.assertFalse(capped.contains(helper.absolutePos(outsideCapOre)), "clamped at server config 32 cap");
                helper.assertFalse(capped.contains(helper.absolutePos(nearOre)), "ore_filter excluded non-diamond ore");
                helper.succeed();
            } finally {
                OreSensePayload.setSendObserverForTest(null);
                helper.setBlock(nearOre, Blocks.AIR);
                helper.setBlock(farOre, Blocks.AIR);
                helper.setBlock(stoneBlock, Blocks.AIR);
                helper.setBlock(nearDiamond, Blocks.AIR);
                helper.setBlock(new BlockPos(0, 76, 0), Blocks.AIR);
                helper.setBlock(new BlockPos(0, 79, 0), Blocks.AIR);
            }
        });

        TcMagicGameTests.test("ore_sense/talent_treasure_life_color_shared_and_vein_bonus", helper -> {
            ServerPlayer caster = talentedCaster(helper, ArcanaSpells.ORE_SENSE,
                    "radius_1", "cooldown_2", "treasure_hunt", "duration_4", "radius_5", "tally",
                    "cooldown_7", "cooldown_8", "radius_9", "shared_vision");
            ServerPlayer nearAlly = TestPlayers.spawn(helper, 4.5, 45.0, 0.5);
            ServerPlayer farAlly = TestPlayers.spawn(helper, 14.5, 45.0, 0.5);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 45.0, 0.5)));

            BlockPos ironOre = new BlockPos(2, 46, 0);
            BlockPos diamondOre = new BlockPos(2, 47, 0);
            BlockPos chest = new BlockPos(2, 48, 0);
            helper.setBlock(ironOre, Blocks.IRON_ORE);
            helper.setBlock(diamondOre, Blocks.DIAMOND_ORE);
            helper.setBlock(chest, Blocks.CHEST);
            Creeper mob = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 45.0, 0.5));
            mob.setNoGravity(true);

            List<ServerPlayer> recipients = new ArrayList<>();
            List<OreSensePayload> received = new ArrayList<>();
            List<net.minecraft.network.chat.Component> overlays = new ArrayList<>();
            OreSensePayload.setSendObserverForTest((player, payload) -> {
                recipients.add(player);
                received.add(payload);
            });
            OreSenseSpell.setOverlayObserverForTest((player, msg) -> overlays.add(msg));
            try {
                SpellCasting.cast(caster, ArcanaSpells.ORE_SENSE);
                helper.assertTrue(recipients.contains(caster), "caster received");
                helper.assertTrue(recipients.contains(nearAlly), "near ally within 8 blocks received");
                helper.assertFalse(recipients.contains(farAlly), "far ally at 14 blocks excluded");
                Map<BlockPos, Integer> colors = new java.util.HashMap<>();
                for (OreSensePayload.BlockHighlight h : received.getFirst().blocks()) {
                    colors.put(h.pos(), h.color());
                }
                helper.assertTrue(colors.containsKey(helper.absolutePos(chest)), "treasure_hunt included chest");
                helper.assertTrue(colors.containsKey(helper.absolutePos(ironOre)), "iron ore highlighted");
                helper.assertTrue(colors.containsKey(helper.absolutePos(diamondOre)), "diamond ore highlighted");
                helper.assertTrue(!colors.get(helper.absolutePos(ironOre)).equals(colors.get(helper.absolutePos(diamondOre))),
                        "base distinct colors");
                helper.assertFalse(overlays.isEmpty(), "tally sent action bar message");
                String tallyText = overlays.getFirst().getString();
                helper.assertTrue(tallyText.contains("1") && (tallyText.contains("2") || tallyText.contains("3")),
                        "tally includes counts and nearest distance: " + tallyText);

                ServerPlayer lifeCaster = talentedCaster(helper, ArcanaSpells.ORE_SENSE,
                        "radius_1", "cooldown_2", "life_sense", "duration_4", "radius_5", "tally",
                        "cooldown_7", "cooldown_8", "radius_9", "vein_bonus");
                lifeCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 45.0, 0.5)));
                recipients.clear();
                received.clear();
                SpellCasting.cast(lifeCaster, ArcanaSpells.ORE_SENSE);
                helper.assertTrue(received.getFirst().entityIds().contains(mob.getId()), "life_sense highlighted creature");

                // Verify vein_bonus drops extra items across a batch of ore breaks
                ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
                AtomicInteger rawCount = new AtomicInteger();
                for (int index = 0; index < 30; index++) {
                    BlockPos p = new BlockPos(0, 44, (index % 5) - 2);
                    helper.setBlock(p, Blocks.IRON_ORE);
                    net.minecraft.world.level.block.Block.dropResources(
                            helper.getBlockState(p),
                            helper.getLevel(),
                            helper.absolutePos(p),
                            null,
                            lifeCaster,
                            pick);
                }
                Vec3 dropCenter = helper.absoluteVec(new Vec3(0.5, 44.0, 0.5));
                for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                        new AABB(dropCenter, dropCenter).inflate(5.0))) {
                    if (item.getItem().is(Items.RAW_IRON)) {
                        rawCount.addAndGet(item.getItem().getCount());
                    }
                }
                helper.assertTrue(rawCount.get() > 30, "vein_bonus yielded extra raw iron across 30 breaks: " + rawCount.get());
                helper.succeed();
            } finally {
                OreSensePayload.setSendObserverForTest(null);
                OreSenseSpell.setOverlayObserverForTest(null);
                helper.setBlock(ironOre, Blocks.AIR);
                helper.setBlock(diamondOre, Blocks.AIR);
                helper.setBlock(chest, Blocks.AIR);
                for (int z = -2; z <= 2; z++) {
                    helper.setBlock(new BlockPos(0, 44, z), Blocks.AIR);
                }
            }
        });
    }

    private static SpellTalents shortDurationConjureTrack(SpellTalents original) {
        List<SpellTalents.Level> levels = new ArrayList<>(original.levels());
        levels.set(0, new SpellTalents.Level(List.of(
                new SpellTalents.Option("power_1", List.of(new tc.magiccraft.core.spell.StatModifier(tc.magiccraft.core.spell.SpellStat.POWER.id(), 1.0, 0.0)), java.util.Optional.empty(), List.of()),
                new SpellTalents.Option("duration_1", List.of(new tc.magiccraft.core.spell.StatModifier(tc.magiccraft.core.spell.SpellStat.DURATION.id(), -29.0, 0.0)), java.util.Optional.empty(), List.of()))));
        return new SpellTalents(levels);
    }

    private static ServerPlayer caster(GameTestHelper helper, Identifier... spells) {
        ServerPlayer player = CastingGameTests.caster(helper, spells);
        player.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
        return player;
    }

    private static ServerPlayer talentedCaster(GameTestHelper helper, Identifier spellId, String... optionIds) {
        ServerPlayer player = caster(helper, spellId);
        TalentProgress.setLevel(player, 40);
        SpellTalents track = SpellTalentsManager.get(spellId).orElseThrow();
        for (int index = 0; index < optionIds.length; index++) {
            int level = index + 1;
            helper.assertTrue(TalentProgress.unlock(player, spellId, level, optionIds[index]),
                    "failed to unlock " + spellId + " lv" + level + " -> " + optionIds[index]);
            helper.assertTrue(track.option(level, optionIds[index]).isPresent(), "option present");
        }
        return player;
    }

    private static void resetCooldown(ServerPlayer player, Identifier spellId) {
        MagicData.update(player, data -> data.withCooldown(spellId, 0L, 0L));
    }

    private static void floor(GameTestHelper helper) {
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, -1, z), Blocks.STONE);
            }
        }
    }

    private static void aimAt(ServerPlayer player, Entity target) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
    }

    private static void aimAtBlock(ServerPlayer player, GameTestHelper helper, BlockPos relativePos) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(helper.absolutePos(relativePos)));
    }

    private static int countItems(GameTestHelper helper, BlockPos relativeCenter, double radius, Item item) {
        Vec3 absCenter = Vec3.atCenterOf(helper.absolutePos(relativeCenter));
        int total = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(absCenter, absCenter).inflate(radius))) {
            if (entity.getItem().is(item)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    private static void assertApprox(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.001, what + " expected " + expected + " but was " + actual);
    }

    private static void assertBlock(GameTestHelper helper, BlockPos pos, Block expected) {
        helper.assertBlockPresent(expected, pos);
    }
}
