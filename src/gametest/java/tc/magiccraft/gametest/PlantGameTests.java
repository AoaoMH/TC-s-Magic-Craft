package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import tc.magiccraft.content.wizarding.WizardingBlocks;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.content.wizarding.block.DittanyBlock;
import tc.magiccraft.content.wizarding.block.MandrakeBlock;
import tc.magiccraft.content.wizarding.block.MoondewBlock;
import tc.magiccraft.content.wizarding.block.VenomousTentaculaBlock;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.player.MagicData;

/** End-to-end tests for magical plants (Group 12). */
final class PlantGameTests {
    private PlantGameTests() {
    }

    static void register() {
        registerPlantingAndGrowth();
        registerMandrakeScream();
        registerDittanyHarvest();
        registerMoondewCycle();
        registerTentacula();
        registerWildMandrake();
    }

    private static void registerPlantingAndGrowth() {
        TcMagicGameTests.test("plants/planting_bonemeal_herbivicus_support_and_moondew_spread", helper -> {
            for (int x = -4; x <= 6; x++) {
                for (int z = -4; z <= 4; z++) {
                    helper.setBlock(new BlockPos(x, 0, z), Blocks.GRASS_BLOCK);
                }
            }
            BlockPos farmPos = new BlockPos(0, 0, 0);
            helper.setBlock(farmPos, Blocks.FARMLAND);

            ServerPlayer planter = TestPlayers.spawn(helper, -2.5, 1, 0.5);
            planter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.MANDRAKE_SEEDLING.get(), 3));
            BlockPos absFarm = helper.absolutePos(farmPos);
            InteractionResult planted = planter.getMainHandItem().useOn(new UseOnContext(
                    planter, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(absFarm), Direction.UP, absFarm, false)));
            helper.assertTrue(planted.consumesAction(), "mandrake seedling planted on farmland");
            helper.assertValueEqual(planter.getMainHandItem().getCount(), 2, "seedling count reduced by 1");
            BlockPos mandrakePos = new BlockPos(0, 1, 0);
            helper.assertBlockPresent(WizardingBlocks.MANDRAKE.get(), mandrakePos);
            helper.assertValueEqual(helper.getBlockState(mandrakePos).getValue(MandrakeBlock.AGE), 0, "mandrake starts at stage 0");

            // Bonemeal advances immature dittany
            BlockPos dittanyPos = new BlockPos(2, 1, 0);
            helper.setBlock(dittanyPos, WizardingBlocks.DITTANY.get().defaultBlockState());
            planter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE_MEAL, 4));
            BlockPos absDittany = helper.absolutePos(dittanyPos);
            planter.getMainHandItem().useOn(new UseOnContext(
                    planter, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(absDittany), Direction.UP, absDittany, false)));
            helper.assertTrue(helper.getBlockState(dittanyPos).getValue(DittanyBlock.AGE) >= 1, "bonemeal grew dittany");

            // Herbivicus grows immature mandrakes in range and spreads Moondew onto adjacent grass
            BlockPos mandrake2Pos = new BlockPos(0, 1, 2);
            helper.setBlock(new BlockPos(0, 0, 2), Blocks.FARMLAND);
            helper.setBlock(mandrake2Pos, WizardingBlocks.MANDRAKE.get().defaultBlockState());
            ServerPlayer caster = CastingGameTests.caster(helper, WizardingSpells.HERBIVICUS);
            caster.snapTo(helper.absoluteVec(new Vec3(-2.5, 1, 1.5)));
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(helper.absolutePos(mandrakePos)));
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.HERBIVICUS), CastResult.SUCCESS, "herbivicus grows mandrakes");
            helper.assertTrue(helper.getBlockState(mandrakePos).getValue(MandrakeBlock.AGE) >= 1, "mandrake 1 grew");
            helper.assertTrue(helper.getBlockState(mandrake2Pos).getValue(MandrakeBlock.AGE) >= 1, "mandrake 2 grew");

            BlockPos moondewPos = new BlockPos(5, 1, 0);
            helper.setBlock(moondewPos, WizardingBlocks.MOONDEW.get().defaultBlockState());
            MagicData.update(caster, data -> data.withCooldown(WizardingSpells.HERBIVICUS, 0L, 0L));
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(helper.absolutePos(moondewPos)));
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.HERBIVICUS), CastResult.SUCCESS, "herbivicus spreads moondew");
            int moondewCount = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (helper.getBlockState(moondewPos.offset(dx, 0, dz)).is(WizardingBlocks.MOONDEW.get())) {
                        moondewCount++;
                    }
                }
            }
            helper.assertTrue(moondewCount >= 2, "moondew propagated onto adjacent grass");

            // Breaking support drops the plant as item
            helper.getLevel().destroyBlock(absFarm, false);
            helper.assertBlockPresent(Blocks.AIR, mandrakePos);
            helper.assertTrue(countItems(helper, mandrakePos, 2.0, WizardingItems.MANDRAKE_SEEDLING.get()) >= 1,
                    "unsupported mandrake dropped as seedling");
            helper.succeed();
        });
    }

    private static void registerMandrakeScream() {
        TcMagicGameTests.test("plants/mandrake_scream_rules_and_diffindo_range", helper -> {
            for (int x = -1; x <= 14; x++) {
                for (int z = -4; z <= 4; z++) {
                    helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                }
            }
            ServerLevel level = helper.getLevel();
            BlockPos farmPos = new BlockPos(1, 0, 0);
            BlockPos mandrakePos = new BlockPos(1, 1, 0);
            helper.setBlock(farmPos, Blocks.FARMLAND);
            helper.setBlock(mandrakePos, WizardingBlocks.MANDRAKE.get().getStateForAge(MandrakeBlock.MAX_AGE));

            ServerPlayer unhelmeted = TestPlayers.spawn(helper, 3.5, 1, -1.5);
            TestPlayers.makeVulnerable(unhelmeted);
            unhelmeted.setHealth(2.0F);

            ServerPlayer pumpkinWearer = TestPlayers.spawn(helper, 3.5, 1, 2.0);
            TestPlayers.makeVulnerable(pumpkinWearer);
            pumpkinWearer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));

            ServerPlayer harvester = TestPlayers.spawn(helper, 1.5, 1, -2.0);
            TestPlayers.makeVulnerable(harvester);
            harvester.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
            harvester.gameMode.destroyBlock(helper.absolutePos(mandrakePos));

            helper.assertTrue(unhelmeted.hasEffect(MobEffects.NAUSEA), "unhelmeted player got nausea");
            helper.assertTrue(unhelmeted.hasEffect(MobEffects.SLOWNESS), "unhelmeted player got slowness");
            helper.assertValueEqual(unhelmeted.getHealth(), 1.0F, "scream damage never drops health below 1");
            helper.assertFalse(pumpkinWearer.hasEffect(MobEffects.NAUSEA), "pumpkin wearer immune to scream");
            helper.assertValueEqual(pumpkinWearer.getHealth(), pumpkinWearer.getMaxHealth(), "pumpkin wearer unharmed");
            helper.assertTrue(countItems(helper, mandrakePos, 2.5, WizardingItems.MANDRAKE_ROOT.get()) >= 1, "dropped mandrake root");
            helper.assertTrue(countItems(helper, mandrakePos, 2.5, WizardingItems.MANDRAKE_SEEDLING.get()) >= 1, "dropped seedling");

            // Far-range Diffindo harvest (>8 blocks) spares the caster
            helper.setBlock(mandrakePos, WizardingBlocks.MANDRAKE.get().getStateForAge(MandrakeBlock.MAX_AGE));
            ServerPlayer rangedCaster = CastingGameTests.caster(helper, WizardingSpells.DIFFINDO);
            TestPlayers.makeVulnerable(rangedCaster);
            rangedCaster.snapTo(helper.absoluteVec(new Vec3(11.5, 1, 0.5)));
            rangedCaster.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(helper.absolutePos(mandrakePos)));
            helper.assertValueEqual(SpellCasting.cast(rangedCaster, WizardingSpells.DIFFINDO), CastResult.SUCCESS, "diffindo harvests mature mandrake");
            helper.assertBlockPresent(Blocks.AIR, mandrakePos);
            helper.assertFalse(rangedCaster.hasEffect(MobEffects.NAUSEA), "caster beyond 8 blocks spared from scream");
            helper.assertValueEqual(rangedCaster.getHealth(), rangedCaster.getMaxHealth(), "ranged caster unharmed");

            // Immature mandrake does not scream and drops only 1 seedling
            BlockPos immaturePos = new BlockPos(6, 1, 2);
            helper.setBlock(new BlockPos(6, 0, 2), Blocks.FARMLAND);
            helper.setBlock(immaturePos, WizardingBlocks.MANDRAKE.get().getStateForAge(1));
            ServerPlayer bareHarvester = TestPlayers.spawn(helper, 6.5, 1, 3.0);
            TestPlayers.makeVulnerable(bareHarvester);
            bareHarvester.gameMode.destroyBlock(helper.absolutePos(immaturePos));
            helper.assertFalse(bareHarvester.hasEffect(MobEffects.NAUSEA), "immature mandrake does not scream");
            helper.assertValueEqual(countItems(helper, immaturePos, 2.0, WizardingItems.MANDRAKE_ROOT.get()), 0, "immature drops no root");
            helper.assertValueEqual(countItems(helper, immaturePos, 2.0, WizardingItems.MANDRAKE_SEEDLING.get()), 1, "immature drops 1 seedling");
            helper.succeed();
        });
    }

    private static void registerDittanyHarvest() {
        TcMagicGameTests.test("plants/dittany_repeated_harvest_and_immature_guard", helper -> {
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.DIRT);
            BlockPos bushPos = new BlockPos(1, 1, 1);
            helper.setBlock(bushPos, WizardingBlocks.DITTANY.get().defaultBlockState().setValue(DittanyBlock.AGE, 2));

            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 1, 1.5);
            BlockPos absPos = helper.absolutePos(bushPos);
            InteractionResult picked = player.gameMode.useItemOn(
                    player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(absPos), Direction.UP, absPos, false));
            helper.assertTrue(picked.consumesAction(), "mature dittany harvested");
            helper.assertValueEqual(helper.getBlockState(bushPos).getValue(DittanyBlock.AGE), 1, "dittany regresses to stage 1");
            int leaves = countItems(helper, bushPos, 2.0, WizardingItems.DITTANY_LEAF.get());
            helper.assertTrue(leaves >= 1 && leaves <= 2, "yielded 1..2 dittany leaves: " + leaves);

            InteractionResult immatureUse = player.gameMode.useItemOn(
                    player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(absPos), Direction.UP, absPos, false));
            helper.assertFalse(immatureUse.consumesAction(), "immature dittany cannot be picked");
            helper.assertValueEqual(helper.getBlockState(bushPos).getValue(DittanyBlock.AGE), 1, "immature dittany unchanged");
            helper.succeed();
        });
    }

    private static void registerMoondewCycle() {
        TcMagicGameTests.test("plants/moondew_nocturnal_open_close_roof_and_cooldown", helper -> {
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.GRASS_BLOCK);
            BlockPos flowerPos = new BlockPos(1, 1, 1);
            helper.setBlock(flowerPos, WizardingBlocks.MOONDEW.get().defaultBlockState());
            ServerLevel level = helper.getLevel();
            BlockPos absPos = helper.absolutePos(flowerPos);

            // Daytime stays closed and cannot harvest
            helper.setTime(6000L);
            randomTick(level, absPos);
            helper.assertFalse(helper.getBlockState(flowerPos).getValue(MoondewBlock.OPEN), "closed by day");
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 1, 1.5);
            InteractionResult dayPick = useBlock(player, level, absPos, ItemStack.EMPTY);
            helper.assertFalse(dayPick.consumesAction(), "cannot harvest closed moondew in daytime");
            helper.assertValueEqual(countItems(helper, flowerPos, 2.0, WizardingItems.MOONDEW_DROP.get()), 0, "no moondew by day");

            // Night under roof stays closed
            helper.setTime(18000L);
            BlockPos roofPos = new BlockPos(1, 4, 1);
            helper.setBlock(roofPos, Blocks.STONE);
            flushLightUpdates(level, absPos);
            randomTick(level, absPos);
            helper.assertFalse(helper.getBlockState(flowerPos).getValue(MoondewBlock.OPEN), "stays closed under solid roof");

            // Open sky at night opens with light 7 and allows one harvest per night
            helper.setBlock(roofPos, Blocks.AIR);
            flushLightUpdates(level, absPos);
            randomTick(level, absPos);
            BlockState openState = helper.getBlockState(flowerPos);
            helper.assertTrue(openState.getValue(MoondewBlock.OPEN), "opened under night sky");
            helper.assertValueEqual(openState.getLightEmission(level, absPos), 7, "open moondew emits light 7");

            InteractionResult nightPick = useBlock(player, level, absPos, ItemStack.EMPTY);
            helper.assertTrue(nightPick.consumesAction(), "harvested open moondew");
            int drops = countItems(helper, flowerPos, 2.0, WizardingItems.MOONDEW_DROP.get());
            helper.assertTrue(drops >= 1 && drops <= 2, "got 1..2 moondew drops: " + drops);
            helper.assertFalse(helper.getBlockState(flowerPos).getValue(MoondewBlock.OPEN), "closed after harvest");
            helper.assertTrue(helper.getBlockState(flowerPos).getValue(MoondewBlock.HARVESTED_TONIGHT), "marked harvested tonight");

            randomTick(level, absPos);
            helper.assertFalse(helper.getBlockState(flowerPos).getValue(MoondewBlock.OPEN), "stays closed same night");
            InteractionResult secondPick = useBlock(player, level, absPos, ItemStack.EMPTY);
            helper.assertFalse(secondPick.consumesAction(), "cannot harvest twice same night");

            // Daytime clears harvested_tonight so next night opens again
            helper.setTime(6000L);
            randomTick(level, absPos);
            helper.assertFalse(helper.getBlockState(flowerPos).getValue(MoondewBlock.HARVESTED_TONIGHT), "day clears harvested flag");
            helper.setTime(18000L);
            randomTick(level, absPos);
            helper.assertTrue(helper.getBlockState(flowerPos).getValue(MoondewBlock.OPEN), "opens again next night");
            helper.succeed();
        });
    }

    private static void registerTentacula() {
        TcMagicGameTests.test("plants/tentacula_bite_contact_poison_harvest_and_persistence", helper -> {
            for (int x = -1; x <= 10; x++) {
                for (int z = -3; z <= 3; z++) {
                    helper.setBlock(new BlockPos(x, 0, z), Blocks.GRASS_BLOCK);
                }
            }
            ServerLevel level = helper.getLevel();
            BlockPos plantPos = new BlockPos(2, 1, 0);
            helper.setBlock(plantPos, WizardingBlocks.VENOMOUS_TENTACULA.get()
                    .defaultBlockState().setValue(VenomousTentaculaBlock.AGE, VenomousTentaculaBlock.MAX_AGE));
            BlockPos absPlantPos = helper.absolutePos(plantPos);

            // Verify scheduled tick persists across chunk tick serialization
            helper.assertTrue(level.getBlockTicks().hasScheduledTick(absPlantPos, WizardingBlocks.VENOMOUS_TENTACULA.get()),
                    "mature tentacula scheduled tick");
            LevelChunk chunk = level.getChunkAt(absPlantPos);
            long now = level.getGameTime();
            var packed = chunk.getTicksForSerialization(now);
            var codec = SavedTick.codec(BuiltInRegistries.BLOCK.byNameCodec());
            List<SavedTick<Block>> reloaded = new ArrayList<>();
            for (SavedTick<Block> tick : packed.blocks()) {
                Tag tag = codec.encodeStart(NbtOps.INSTANCE, tick).getOrThrow();
                reloaded.add(codec.parse(NbtOps.INSTANCE, tag).getOrThrow());
            }
            LevelChunkTicks<Block> reloadedTicks = new LevelChunkTicks<>(reloaded);
            reloadedTicks.unpack(now);
            helper.assertTrue(reloadedTicks.hasScheduledTick(absPlantPos, WizardingBlocks.VENOMOUS_TENTACULA.get()),
                    "tentacula scheduled tick survives save/reload");

            net.minecraft.world.entity.monster.Creeper creeper = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.0, 1, 0.5));
            creeper.setNoGravity(true);
            Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(2.5, 1, 1.5));
            cow.setNoGravity(true);
            Villager villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(2.5, 1, -1.5));
            villager.setNoGravity(true);
            ServerPlayer bystander = TestPlayers.spawn(helper, 1.5, 1, 0.5);
            TestPlayers.makeVulnerable(bystander);

            helper.runAfterDelay(42, () -> {
                helper.assertTrue(creeper.getHealth() < creeper.getMaxHealth(), "tentacula bit nearby creeper");
                helper.assertTrue(creeper.hasEffect(MobEffects.POISON), "creeper poisoned by bite");
                helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "cow not bitten");
                helper.assertValueEqual(villager.getHealth(), villager.getMaxHealth(), "villager not bitten");
                helper.assertValueEqual(bystander.getHealth(), bystander.getMaxHealth(), "player bystander not bitten");

                // Stepping inside poisons player
                Vec3 prevPos = bystander.position();
                Vec3 insidePos = Vec3.atBottomCenterOf(absPlantPos);
                bystander.snapTo(insidePos);
                bystander.applyEffectsFromBlocks(prevPos, insidePos);
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(bystander.hasEffect(MobEffects.POISON), "stepping into tentacula poisons player");

                    // Empty hand fails; shears succeed with 1 durability loss and regress to stage 1
                    bystander.snapTo(helper.absoluteVec(new Vec3(0.5, 1, 0.5)));
                    InteractionResult emptyUse = useBlock(bystander, level, absPlantPos, ItemStack.EMPTY);
                    helper.assertFalse(emptyUse.consumesAction(), "empty hand cannot harvest tentacula");

                    ItemStack shears = new ItemStack(Items.SHEARS);
                    bystander.setItemInHand(InteractionHand.MAIN_HAND, shears);
                    InteractionResult shearUse = useBlock(bystander, level, absPlantPos, shears);
                    helper.assertTrue(shearUse.consumesAction(), "shears harvest mature tentacula");
                    helper.assertValueEqual(shears.getDamageValue(), 1, "shears took 1 durability damage");
                    helper.assertValueEqual(helper.getBlockState(plantPos).getValue(VenomousTentaculaBlock.AGE), 1, "regressed to stage 1");
                    helper.assertTrue(countItems(helper, plantPos, 2.0, WizardingItems.TENTACULA_LEAF.get()) >= 1, "shears dropped leaf");

                    // Diffindo cuts mature tentacula from >6 blocks away via SpellHarvestable
                    creeper.discard();
                    cow.discard();
                    villager.discard();
                    bystander.snapTo(helper.absoluteVec(new Vec3(0.5, 1, -2.5)));
                    helper.setBlock(plantPos, WizardingBlocks.VENOMOUS_TENTACULA.get()
                            .defaultBlockState().setValue(VenomousTentaculaBlock.AGE, VenomousTentaculaBlock.MAX_AGE));
                    int beforeDrops = countItems(helper, plantPos, 2.5, WizardingItems.TENTACULA_LEAF.get());
                    ServerPlayer cutter = CastingGameTests.caster(helper, WizardingSpells.DIFFINDO);
                    cutter.snapTo(helper.absoluteVec(new Vec3(9.5, 1, 0.5)));
                    cutter.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(absPlantPos));
                    helper.assertValueEqual(SpellCasting.cast(cutter, WizardingSpells.DIFFINDO), CastResult.SUCCESS, "diffindo harvests tentacula");
                    helper.assertValueEqual(helper.getBlockState(plantPos).getValue(VenomousTentaculaBlock.AGE), 1, "diffindo regressed tentacula");
                    helper.assertTrue(countItems(helper, plantPos, 2.5, WizardingItems.TENTACULA_LEAF.get()) > beforeDrops,
                            "diffindo dropped tentacula leaves");
                    helper.succeed();
                });
            });
        });
    }

    private static void registerWildMandrake() {
        TcMagicGameTests.test("plants/wild_mandrake_dark_survival_scream_loot_and_planting_guard", helper -> {
            ServerLevel level = helper.getLevel();
            for (int x = 0; x <= 6; x++) {
                for (int z = 0; z <= 4; z++) {
                    for (int y = 0; y <= 4; y++) {
                        boolean boundary = x == 0 || x == 6 || z == 0 || z == 4 || y == 0 || y == 4;
                        helper.setBlock(new BlockPos(x, y, z), boundary ? Blocks.STONE : Blocks.AIR);
                    }
                }
            }
            BlockPos mudSupport = new BlockPos(2, 0, 2);
            BlockPos mossSupport = new BlockPos(4, 0, 2);
            helper.setBlock(mudSupport, Blocks.MUD);
            helper.setBlock(mossSupport, Blocks.MOSS_BLOCK);

            BlockPos wildOnMud = new BlockPos(2, 1, 2);
            BlockPos wildOnMoss = new BlockPos(4, 1, 2);
            BlockState wildMature = WizardingBlocks.MANDRAKE.get().defaultBlockState()
                    .setValue(MandrakeBlock.AGE, MandrakeBlock.MAX_AGE)
                    .setValue(MandrakeBlock.WILD, true);
            helper.setBlock(wildOnMud, wildMature);
            helper.setBlock(wildOnMoss, wildMature);
            BlockPos absMud = helper.absolutePos(wildOnMud);
            BlockPos absMoss = helper.absolutePos(wildOnMoss);
            flushLightUpdates(level, absMud);
            flushLightUpdates(level, absMoss);
            helper.assertValueEqual(level.getRawBrightness(absMud, 0), 0, "wild mandrake chamber is completely dark");
            helper.assertTrue(wildMature.canSurvive(level, absMud), "wild mandrake survives on dark mud");
            helper.assertTrue(wildMature.canSurvive(level, absMoss), "wild mandrake survives on dark moss_block");
            level.updateNeighborsAt(absMud, Blocks.MUD);
            level.updateNeighborsAt(absMoss, Blocks.MOSS_BLOCK);
            helper.assertBlockPresent(WizardingBlocks.MANDRAKE.get(), wildOnMud);
            helper.assertBlockPresent(WizardingBlocks.MANDRAKE.get(), wildOnMoss);

            ServerPlayer harvester = TestPlayers.spawn(helper, 3.0, 1, 2.5);
            TestPlayers.makeVulnerable(harvester);
            harvester.gameMode.destroyBlock(absMud);
            helper.assertTrue(harvester.hasEffect(MobEffects.NAUSEA), "breaking wild mature mandrake triggers scream nausea");
            helper.assertTrue(harvester.hasEffect(MobEffects.SLOWNESS), "breaking wild mature mandrake triggers scream slowness");
            helper.assertValueEqual(
                    harvester.getHealth(),
                    harvester.getMaxHealth() - MandrakeBlock.SCREAM_DAMAGE,
                    "wild mandrake scream deals 4 damage");
            helper.assertTrue(countItems(helper, wildOnMud, 2.5, WizardingItems.MANDRAKE_ROOT.get()) >= 1, "wild mandrake drops root");
            helper.assertTrue(countItems(helper, wildOnMud, 2.5, WizardingItems.MANDRAKE_SEEDLING.get()) >= 1, "wild mandrake drops seedling");

            BlockPos dirtPos = new BlockPos(8, 0, 2);
            helper.setBlock(dirtPos, Blocks.DIRT);
            BlockPos absDirt = helper.absolutePos(dirtPos);
            harvester.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.MANDRAKE_SEEDLING.get(), 2));
            InteractionResult dirtPlant = useBlock(harvester, level, absDirt, harvester.getMainHandItem());
            helper.assertFalse(dirtPlant.consumesAction(), "player cannot plant mandrake seedling on dirt");
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(8, 1, 2));
            helper.assertValueEqual(harvester.getMainHandItem().getCount(), 2, "seedling not consumed on invalid soil");
            helper.succeed();
        });
    }

    private static void randomTick(ServerLevel level, BlockPos absPos) {
        BlockState state = level.getBlockState(absPos);
        state.randomTick(level, absPos, level.getRandom());
    }

    private static void flushLightUpdates(ServerLevel level, BlockPos absPos) {
        if (level.getChunkSource().getLightEngine() instanceof net.minecraft.server.level.ThreadedLevelLightEngine light) {
            net.minecraft.world.level.ChunkPos chunkPos = net.minecraft.world.level.ChunkPos.containing(absPos);
            java.util.concurrent.CompletableFuture<?> future = light.waitForPendingTasks(chunkPos.x(), chunkPos.z());
            while (!future.isDone()) {
                light.tryScheduleUpdate();
                Thread.onSpinWait();
            }
            future.join();
        }
    }

    private static InteractionResult useBlock(ServerPlayer player, ServerLevel level, BlockPos absPos, ItemStack stack) {
        return player.gameMode.useItemOn(
                player, level, stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absPos), Direction.UP, absPos, false));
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
}
