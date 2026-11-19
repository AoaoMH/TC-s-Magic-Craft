package tc.magiccraft.gametest;

import java.util.List;
import java.util.Optional;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingBlocks;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.content.wizarding.creature.TrollEntity;
import tc.magiccraft.content.wizarding.creature.UmbralArchmageEntity;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.MagicItems;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.TalentProgress;

/** End-to-end tests for non-wand magic items. */
final class MagicItemGameTests {
    private MagicItemGameTests() {
    }

    static void register() {
        TcMagicGameTests.test("magic_items/arcane_insight_grants_bonus_points_up_to_cap", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            ItemStack insights = new ItemStack(MagicItems.ARCANE_INSIGHT.get(), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, insights);

            InteractionResult firstUse = player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertTrue(firstUse.consumesAction(), "first arcane insight succeeds: " + firstUse);
            helper.assertValueEqual(MagicData.of(player).bonusTalentPoints(), 1, "bonus points increased to 1");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 2, "remaining points became 2");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "consumed 1 arcane insight");

            int cap = MagicCore.SPELL_CONFIG.maxBonusTalentPoints();
            MagicData.update(player, data -> data.withBonusTalentPoints(cap));
            InteractionResult cappedUse = player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertValueEqual(cappedUse, InteractionResult.FAIL, "use at cap fails");
            helper.assertValueEqual(MagicData.of(player).bonusTalentPoints(), cap, "bonus points stay at cap");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "item not consumed when at cap");
            helper.succeed();
        });

        TcMagicGameTests.test("magic_items/essence_of_dittany_heals_clears_effects_and_returns_bottle", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            player.getFoodData().setFoodLevel(10);
            player.setHealth(6.0F);
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
            player.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 0));
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 200, 0));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.ESSENCE_OF_DITTANY.get(), 2));

            InteractionResult start = player.gameMode.useItem(
                    player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertTrue(start.consumesAction(), "should start drinking essence of dittany: " + start);
            helper.assertTrue(player.isUsingItem(), "player should be actively drinking");

            for (int tick = 0; tick < 33; tick++) {
                player.doTick();
            }

            helper.assertFalse(player.isUsingItem(), "drinking should finish after 1.6s (32 ticks)");
            helper.assertValueEqual(player.getHealth(), 14.0F, "health restored by 8");
            helper.assertFalse(player.hasEffect(MobEffects.POISON), "poison should be cleared");
            helper.assertFalse(player.hasEffect(MobEffects.WITHER), "wither should be cleared");
            helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "unrelated beneficial effect kept");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "one bottle consumed");
            helper.assertValueEqual(player.getInventory().countItem(Items.GLASS_BOTTLE), 1, "one glass bottle returned");
            helper.succeed();
        });

        TcMagicGameTests.test("magic_items/essence_of_dittany_respects_cooldown", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            player.setHealth(8.0F);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.ESSENCE_OF_DITTANY.get(), 2));

            InteractionResult firstStart = player.gameMode.useItem(
                    player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertTrue(firstStart.consumesAction(), "first drink starts");
            for (int tick = 0; tick < 33; tick++) {
                player.doTick();
            }
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "first drink consumed one");
            helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "10s cooldown applied");

            InteractionResult blockedUse = player.gameMode.useItem(
                    player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertValueEqual(blockedUse, InteractionResult.PASS, "drink blocked while on cooldown");
            helper.assertFalse(player.isUsingItem(), "player cannot start drinking during cooldown");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "count unchanged during cooldown");

            for (int tick = 0; tick < 200; tick++) {
                player.doTick();
            }
            helper.assertFalse(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "cooldown expired after 10s");
            InteractionResult secondStart = player.gameMode.useItem(
                    player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertTrue(secondStart.consumesAction(), "can drink again after cooldown");
            helper.succeed();
        });

        TcMagicGameTests.test("magic_items/screaming_mandrake_stuns_crowd_and_respects_immunity", helper -> {
            for (int x = -1; x <= 14; x++) {
                for (int z = -4; z <= 4; z++) {
                    helper.setBlock(new net.minecraft.core.BlockPos(x, -1, z), net.minecraft.world.level.block.Blocks.STONE);
                }
            }
            ServerPlayer thrower = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            TestPlayers.makeVulnerable(thrower);
            Zombie z1 = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(10.5, 0, 0.5));
            Zombie z2 = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(11.5, 0, 1.5));
            Zombie z3 = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(10.0, 0, -1.0));
            Armadillo immune = helper.spawnWithNoFreeWill(EntityType.ARMADILLO, new Vec3(10.5, 0, 2.0));
            for (var mob : List.of(z1, z2, z3, immune)) {
                mob.setNoGravity(true);
            }

            thrower.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.SCREAMING_MANDRAKE.get(), 2));
            thrower.lookAt(EntityAnchorArgument.Anchor.EYES, z1.getBoundingBox().getCenter());
            InteractionResult used = thrower.gameMode.useItem(
                    thrower, helper.getLevel(), thrower.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertTrue(used.consumesAction(), "screaming mandrake thrown");
            helper.assertValueEqual(thrower.getMainHandItem().getCount(), 1, "one screaming mandrake consumed");
            helper.assertTrue(thrower.getCooldowns().isOnCooldown(thrower.getMainHandItem()), "1s cooldown applied");

            helper.runAfterDelay(25, () -> {
                helper.assertTrue(z1.hasEffect(MagicEffects.STUNNED), "zombie 1 stunned");
                helper.assertTrue(z2.hasEffect(MagicEffects.STUNNED), "zombie 2 stunned");
                helper.assertTrue(z3.hasEffect(MagicEffects.STUNNED), "zombie 3 stunned");
                helper.assertFalse(thrower.hasEffect(MagicEffects.STUNNED), "thrower unaffected");
                helper.assertFalse(immune.hasEffect(MagicEffects.STUNNED), "control_immune entity unaffected");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("magic_items/screaming_mandrake_respects_pvp_off", TcMagicGameTests.Environment.PVP_OFF, helper -> {
            for (int x = -1; x <= 6; x++) {
                for (int z = -2; z <= 2; z++) {
                    helper.setBlock(new net.minecraft.core.BlockPos(x, -1, z), net.minecraft.world.level.block.Blocks.STONE);
                }
            }
            ServerPlayer thrower = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            ServerPlayer bystander = TestPlayers.spawn(helper, 4.5, 0, 0.5);
            TestPlayers.makeVulnerable(bystander);
            thrower.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.SCREAMING_MANDRAKE.get(), 1));
            thrower.lookAt(EntityAnchorArgument.Anchor.EYES, bystander.getBoundingBox().getCenter());
            thrower.gameMode.useItem(thrower, helper.getLevel(), thrower.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.runAfterDelay(15, () -> {
                helper.assertFalse(bystander.hasEffect(MagicEffects.STUNNED), "bystander player not stunned when PvP is off");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("magic_items/troll_bait_summons_and_checks_space_and_peaceful", TcMagicGameTests.Environment.BOSS_RITUAL, 120, helper -> {
            int floorY = 50;
            for (int x = -11; x <= 11; x++) {
                for (int z = -11; z <= 11; z++) {
                    helper.setBlock(new BlockPos(x, floorY, z), Blocks.STONE);
                }
            }
            BlockPos groundPos = new BlockPos(0, floorY, 0);
            BlockPos absGround = helper.absolutePos(groundPos);
            ServerPlayer summoner = TestPlayers.spawn(helper, 0.5, floorY + 1, 0.5);
            summoner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.TROLL_BAIT.get(), 3));

            MinecraftServer server = helper.getLevel().getServer();
            Difficulty previousDiff = server.getWorldData().getDifficulty();
            server.setDifficulty(Difficulty.PEACEFUL, true);
            try {
                InteractionResult peacefulUse = summoner.getMainHandItem().useOn(new UseOnContext(
                        summoner, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(absGround), Direction.UP, absGround, false)));
                helper.assertValueEqual(peacefulUse, InteractionResult.FAIL, "troll bait fails in peaceful");
                helper.assertValueEqual(summoner.getMainHandItem().getCount(), 3, "bait not consumed in peaceful");
            } finally {
                server.setDifficulty(previousDiff, true);
            }

            for (int x = -11; x <= 11; x++) {
                for (int z = -11; z <= 11; z++) {
                    for (int y = floorY + 3; y <= floorY + 8; y++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                    }
                }
            }
            InteractionResult crampedUse = summoner.getMainHandItem().useOn(new UseOnContext(
                    summoner, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(absGround), Direction.UP, absGround, false)));
            helper.assertValueEqual(crampedUse, InteractionResult.FAIL, "troll bait fails in 2-block-high tunnel");
            helper.assertValueEqual(summoner.getMainHandItem().getCount(), 3, "bait not consumed when space blocked");

            for (int x = -11; x <= 11; x++) {
                for (int z = -11; z <= 11; z++) {
                    for (int y = floorY + 3; y <= floorY + 8; y++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                    }
                }
            }
            InteractionResult openUse = summoner.getMainHandItem().useOn(new UseOnContext(
                    summoner, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(absGround), Direction.UP, absGround, false)));
            helper.assertTrue(openUse.consumesAction(), "troll bait succeeds in open overworld");
            helper.assertValueEqual(summoner.getMainHandItem().getCount(), 2, "bait count decreased by 1");

            helper.runAfterDelay(65, () -> {
                AABB scan = new AABB(Vec3.atCenterOf(absGround), Vec3.atCenterOf(absGround)).inflate(12.0);
                List<TrollEntity> trolls = helper.getLevel().getEntitiesOfClass(TrollEntity.class, scan);
                helper.assertValueEqual(trolls.size(), 1, "one troll spawned after 60-tick delay");
                double horizDist = Math.hypot(
                        trolls.get(0).getX() - (absGround.getX() + 0.5),
                        trolls.get(0).getZ() - (absGround.getZ() + 0.5));
                helper.assertTrue(horizDist >= 5.5 && horizDist <= 11.0, "troll spawned 6..10 blocks away: " + horizDist);
                trolls.forEach(TrollEntity::discard);
                helper.succeed();
            });
        });

        TcMagicGameTests.test("magic_items/eclipse_offering_summons_at_night_and_checks_conditions", TcMagicGameTests.Environment.BOSS_RITUAL, 120, helper -> {
            int floorY = 65;
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    helper.setBlock(new BlockPos(x, floorY, z), Blocks.STONE);
                }
            }
            BlockPos altarPos = new BlockPos(0, floorY + 1, 0);
            helper.setBlock(altarPos, WizardingBlocks.ECLIPSE_ALTAR.get().defaultBlockState());
            BlockPos absAltar = helper.absolutePos(altarPos);

            ServerPlayer summoner = TestPlayers.spawn(helper, -1.5, floorY + 1, 0.5);
            summoner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.ECLIPSE_OFFERING.get(), 4));

            helper.setTime(6000L);
            InteractionResult dayUse = summoner.getMainHandItem().useOn(new UseOnContext(
                    summoner, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(absAltar), Direction.UP, absAltar, false)));
            helper.assertValueEqual(dayUse, InteractionResult.FAIL, "eclipse offering fails during daytime");
            helper.assertValueEqual(summoner.getMainHandItem().getCount(), 4, "offering not consumed by day");

            helper.setTime(18000L);
            MinecraftServer server = helper.getLevel().getServer();
            Difficulty previousDiff = server.getWorldData().getDifficulty();
            server.setDifficulty(Difficulty.PEACEFUL, true);
            try {
                InteractionResult peacefulUse = summoner.getMainHandItem().useOn(new UseOnContext(
                        summoner, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(absAltar), Direction.UP, absAltar, false)));
                helper.assertValueEqual(peacefulUse, InteractionResult.FAIL, "eclipse offering fails in peaceful");
                helper.assertValueEqual(summoner.getMainHandItem().getCount(), 4, "offering not consumed in peaceful");
            } finally {
                server.setDifficulty(previousDiff, true);
            }

            helper.setBlock(altarPos.above(2), Blocks.STONE);
            InteractionResult obstructedUse = summoner.getMainHandItem().useOn(new UseOnContext(
                    summoner, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(absAltar), Direction.UP, absAltar, false)));
            helper.assertValueEqual(obstructedUse, InteractionResult.FAIL, "eclipse offering fails when obstructed");
            helper.assertValueEqual(summoner.getMainHandItem().getCount(), 4, "offering not consumed when obstructed");
            helper.setBlock(altarPos.above(2), Blocks.AIR);

            InteractionResult nightUse = summoner.getMainHandItem().useOn(new UseOnContext(
                    summoner, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(absAltar), Direction.UP, absAltar, false)));
            helper.assertTrue(nightUse.consumesAction(), "eclipse offering succeeds at night");
            helper.assertValueEqual(summoner.getMainHandItem().getCount(), 3, "offering count decreased by 1");

            helper.runAfterDelay(65, () -> {
                helper.assertBlockPresent(WizardingBlocks.ECLIPSE_ALTAR.get(), altarPos);
                AABB scan = new AABB(Vec3.atCenterOf(absAltar), Vec3.atCenterOf(absAltar)).inflate(20.0);
                List<UmbralArchmageEntity> bosses = helper.getLevel().getEntitiesOfClass(UmbralArchmageEntity.class, scan);
                helper.assertValueEqual(bosses.size(), 1, "one umbral archmage spawned above altar");

                ServerPlayer secondSummoner = TestPlayers.spawn(helper, 1.5, floorY + 1, 0.5);
                secondSummoner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.ECLIPSE_OFFERING.get(), 1));
                InteractionResult duplicateUse = secondSummoner.getMainHandItem().useOn(new UseOnContext(
                        secondSummoner, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(absAltar), Direction.UP, absAltar, false)));
                helper.assertValueEqual(duplicateUse, InteractionResult.FAIL, "eclipse offering rejects duplicate archmage within 48 blocks");
                helper.assertValueEqual(secondSummoner.getMainHandItem().getCount(), 1, "offering not consumed on duplicate check");

                bosses.forEach(UmbralArchmageEntity::discard);
                helper.succeed();
            });
        });

        TcMagicGameTests.test("magic_items/boss_summon_recipes_and_no_insight_recipe", helper -> {
            CraftingInput baitInput = CraftingInput.of(3, 3, List.of(
                    new ItemStack(Items.ROTTEN_FLESH), new ItemStack(Items.ROTTEN_FLESH), new ItemStack(Items.ROTTEN_FLESH),
                    new ItemStack(Items.BONE), new ItemStack(WizardingItems.MANDRAKE_ROOT.get()), new ItemStack(Items.PUMPKIN),
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
            Optional<ItemStack> baitResult = helper.getLevel().recipeAccess()
                    .getRecipeFor(RecipeType.CRAFTING, baitInput, helper.getLevel())
                    .map(r -> r.value().assemble(baitInput));
            helper.assertTrue(baitResult.isPresent() && baitResult.get().is(WizardingItems.TROLL_BAIT.get()),
                    "troll bait crafts from rotten flesh, bone, mandrake root, and pumpkin");

            CraftingInput altarInput = CraftingInput.of(3, 3, List.of(
                    new ItemStack(WizardingItems.DEMENTOR_SHROUD.get()), new ItemStack(WizardingItems.MOONSTONE.get()), new ItemStack(WizardingItems.DEMENTOR_SHROUD.get()),
                    new ItemStack(Items.OBSIDIAN), new ItemStack(WizardingItems.TROLL_TUSK.get()), new ItemStack(Items.OBSIDIAN),
                    new ItemStack(Items.OBSIDIAN), new ItemStack(Items.OBSIDIAN), new ItemStack(Items.OBSIDIAN)));
            Optional<ItemStack> altarResult = helper.getLevel().recipeAccess()
                    .getRecipeFor(RecipeType.CRAFTING, altarInput, helper.getLevel())
                    .map(r -> r.value().assemble(altarInput));
            helper.assertTrue(altarResult.isPresent() && altarResult.get().is(WizardingItems.ECLIPSE_ALTAR.get()),
                    "eclipse altar crafts with troll tusk");

            CraftingInput offeringInput = CraftingInput.of(3, 3, List.of(
                    new ItemStack(WizardingItems.MOONDEW_DROP.get()), new ItemStack(WizardingItems.MOONDEW_DROP.get()), new ItemStack(WizardingItems.DEMENTOR_SHROUD.get()),
                    new ItemStack(WizardingItems.PIXIE_WING.get()), new ItemStack(Items.AMETHYST_SHARD), ItemStack.EMPTY,
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
            Optional<ItemStack> offeringResult = helper.getLevel().recipeAccess()
                    .getRecipeFor(RecipeType.CRAFTING, offeringInput, helper.getLevel())
                    .map(r -> r.value().assemble(offeringInput));
            helper.assertTrue(offeringResult.isPresent() && offeringResult.get().is(WizardingItems.ECLIPSE_OFFERING.get()),
                    "eclipse offering crafts from moondew, shroud, pixie wing, and amethyst shard");

            long insightRecipes = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                    .map(RecipeHolder::id)
                    .filter(id -> id.identifier().getNamespace().equals("tcmagic")
                            && id.identifier().getPath().contains("arcane_insight"))
                    .count();
            helper.assertValueEqual(insightRecipes, 0L, "no arcane insight crafting recipe");
            helper.succeed();
        });
    }
}
