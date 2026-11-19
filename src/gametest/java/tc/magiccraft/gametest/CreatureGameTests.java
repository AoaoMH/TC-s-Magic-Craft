package tc.magiccraft.gametest;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.content.wizarding.creature.CornishPixieEntity;
import tc.magiccraft.content.wizarding.creature.DementorEntity;
import tc.magiccraft.content.wizarding.creature.NifflerEntity;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.spell.SpellTags;

/** End-to-end tests for ordinary wizarding creatures (Group 13). */
final class CreatureGameTests {
    private static final ResourceKey<LootTable> PIXIE_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, TcMagic.id("entities/cornish_pixie"));
    private static final ResourceKey<LootTable> DEMENTOR_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, TcMagic.id("entities/dementor"));

    private CreatureGameTests() {
    }

    static void register() {
        registerNifflerPocketAndDeath();
        registerNifflerDig();
        registerNifflerLevitation();
        registerCornishPixie();
        registerDementorBehavior();
        registerDementorLumosRepel();
        registerSpawnEggsAndPeaceful();
    }

    private static void registerNifflerPocketAndDeath() {
        TcMagicGameTests.test("creatures/niffler_pocket_pickup_save_and_death_drop", 180, helper -> {
            floor(helper, -5, 11, -5, 5, Blocks.GRASS_BLOCK);
            NifflerEntity niffler = helper.spawn(WizardingEntities.NIFFLER.get(), new Vec3(0.5, 1, 0.5));
            helper.assertFalse(niffler.isFood(new ItemStack(Items.GOLD_NUGGET)), "niffler cannot eat to breed");
            helper.assertFalse(niffler.canFallInLove(), "niffler cannot fall in love");
            helper.assertTrue(niffler.getBreedOffspring(helper.getLevel(), niffler) == null, "niffler has no offspring");

            ItemEntity goldIngot = helper.spawnItem(Items.GOLD_INGOT, new Vec3(4.5, 1.2, 0.5));
            ItemEntity cobble = helper.spawnItem(Items.COBBLESTONE, new Vec3(-1.5, 1.2, 0.5));

            waitUntil(helper, 80, () -> !goldIngot.isAlive(), "niffler picks up nearby gold ingot", () -> {
                helper.assertTrue(cobble.isAlive(), "niffler ignores cobblestone");
                helper.assertValueEqual(pocketCount(niffler, Items.GOLD_INGOT), 1, "pocket stores 1 gold ingot");

                // Verify pocket survives entity save & load
                TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, niffler.registryAccess());
                niffler.saveWithoutId(saved);
                NifflerEntity reloaded = WizardingEntities.NIFFLER.get().create(
                        helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD);
                helper.assertTrue(reloaded != null, "reloaded niffler created");
                reloaded.load(TagValueInput.create(ProblemReporter.DISCARDING, reloaded.registryAccess(), saved.buildResult()));
                helper.assertValueEqual(pocketCount(reloaded, Items.GOLD_INGOT), 1, "pocket persists across save/reload");
                reloaded.discard();

                // Pick up 2 more gold ingots (total 3) and verify death drops all 3
                ItemEntity extraGold = helper.spawnItem(Items.GOLD_INGOT, niffler.position().subtract(helper.absoluteVec(Vec3.ZERO)));
                extraGold.setItem(new ItemStack(Items.GOLD_INGOT, 2));
                waitUntil(helper, 40, () -> pocketCount(niffler, Items.GOLD_INGOT) == 3, "niffler collects 3 gold ingots", () -> {
                    Vec3 deathPos = niffler.position();
                    niffler.kill(helper.getLevel());
                    helper.runAfterDelay(2, () -> {
                        int dropped = countItemsAround(helper.getLevel(), deathPos, 2.5, Items.GOLD_INGOT);
                        helper.assertValueEqual(dropped, 3, "killed niffler drops all 3 pocketed gold ingots");
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void registerNifflerDig() {
        TcMagicGameTests.test("creatures/niffler_dig_rest_and_moonstone_loot", 140, helper -> {
            floor(helper, -4, 4, -4, 4, Blocks.GRASS_BLOCK);
            NifflerEntity niffler = helper.spawn(WizardingEntities.NIFFLER.get(), new Vec3(0.5, 1, 0.5));
            ServerPlayer player = TestPlayers.spawn(helper, -1.0, 1, 0.5);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_NUGGET, 2));

            InteractionResult startDig = player.interactOn(niffler, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(startDig.consumesAction(), "feeding gold nugget starts digging");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "one gold nugget consumed");
            helper.assertTrue(niffler.isDigging(), "niffler enters digging state");

            InteractionResult whileDigging = player.interactOn(niffler, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertFalse(whileDigging.consumesAction(), "cannot re-feed while digging");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "second nugget preserved while digging");

            helper.runAfterDelay(65, () -> {
                helper.assertFalse(niffler.isDigging(), "digging finished after 3 seconds");
                helper.assertTrue(niffler.isResting(), "niffler enters rest cooldown");

                List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(
                        ItemEntity.class, niffler.getBoundingBox().inflate(3.5));
                helper.assertTrue(drops.size() == 1, "niffler produced 1 dig drop, got " + drops.size());

                InteractionResult whileResting = player.interactOn(niffler, InteractionHand.MAIN_HAND, Vec3.ZERO);
                helper.assertFalse(whileResting.consumesAction(), "niffler refuses gold nugget while resting");
                helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "nugget not consumed during rest");

                // Deterministic multi-roll verification that niffler_dig can yield moonstone
                LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(NifflerEntity.DIG_LOOT_TABLE);
                boolean foundMoonstone = false;
                for (int roll = 0; roll < 100; roll++) {
                    LootParams params = new LootParams.Builder(helper.getLevel())
                            .withParameter(LootContextParams.ORIGIN, niffler.position())
                            .withParameter(LootContextParams.THIS_ENTITY, niffler)
                            .create(LootContextParamSets.GIFT);
                    List<ItemStack> items = table.getRandomItems(params, 1000L + roll);
                    if (items.stream().anyMatch(stack -> stack.is(WizardingItems.MOONSTONE.get()))) {
                        foundMoonstone = true;
                        break;
                    }
                }
                helper.assertTrue(foundMoonstone, "niffler_dig loot table yields moonstone across deterministic rolls");
                helper.succeed();
            });
        });
    }

    private static void registerNifflerLevitation() {
        TcMagicGameTests.test("creatures/niffler_levitation_shakes_pocket", 140, helper -> {
            floor(helper, -4, 6, -4, 4, Blocks.GRASS_BLOCK);
            NifflerEntity niffler = helper.spawn(WizardingEntities.NIFFLER.get(), new Vec3(2.5, 1, 0.5));
            niffler.setNoAi(false);
            ItemEntity emeralds = helper.spawnItem(Items.EMERALD, new Vec3(2.5, 1.2, 0.5));
            emeralds.setItem(new ItemStack(Items.EMERALD, 2));

            waitUntil(helper, 40, () -> pocketCount(niffler, Items.EMERALD) == 2, "niffler pockets 2 emeralds", () -> {
                ServerPlayer caster = CastingGameTests.caster(helper, WizardingSpells.WINGARDIUM_LEVIOSA);
                caster.snapTo(helper.absoluteVec(new Vec3(-1.5, 1, 0.5)));
                caster.lookAt(EntityAnchorArgument.Anchor.EYES, niffler.getBoundingBox().getCenter());
                double startY = niffler.getY();

                helper.assertValueEqual(SpellCasting.pressUse(caster), CastResult.SUCCESS, "levitation hits niffler");
                helper.assertValueEqual(pocketCount(niffler, Items.EMERALD), 0, "pocket emptied on levitation");
                int dropped = countItemsAround(helper.getLevel(), niffler.position(), 2.5, Items.EMERALD);
                helper.assertValueEqual(dropped, 2, "both emeralds dropped on ground");
                helper.assertTrue(niffler.isNoGravity(), "niffler is levitated as normal");

                helper.runAfterDelay(12, () -> {
                    helper.assertTrue(niffler.getY() > startY + 0.3, "niffler rose off the ground while levitated");
                    SpellCasting.releaseUse(caster);
                    helper.succeed();
                });
            });
        });
    }

    private static void registerCornishPixie() {
        TcMagicGameTests.test("creatures/cornish_pixie_combat_levitation_retreat_loot_and_ice", 180, helper -> {
            floor(helper, -6, 10, -6, 6, Blocks.STONE);
            ServerPlayer victim = TestPlayers.spawn(helper, 0.5, 1, 0.5);
            TestPlayers.makeVulnerable(victim);
            CornishPixieEntity pixie = helper.spawn(WizardingEntities.CORNISH_PIXIE.get(), new Vec3(2.5, 1.5, 0.5));
            float startHp = victim.getHealth();

            waitUntil(helper, 100, () -> victim.getHealth() < startHp, "pixie flies in and hits player", () -> {
                helper.assertValueEqual(startHp - victim.getHealth(), 2.0F, "pixie deals 2 melee damage");

                // Hurting the pixie causes it to fly away briefly
                double hitDist = pixie.distanceTo(victim);
                pixie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 2.0F);
                helper.runAfterDelay(8, () -> {
                    helper.assertTrue(pixie.distanceTo(victim) > hitDist + 0.3,
                            "hurt pixie retreats briefly (was " + hitDist + ", now " + pixie.distanceTo(victim) + ")");

                    // Verify melee hits have a chance to apply 1s levitation
                    victim.setHealth(victim.getMaxHealth());
                    victim.removeEffect(MobEffects.LEVITATION);
                    for (int attempt = 0; attempt < 60 && !victim.hasEffect(MobEffects.LEVITATION); attempt++) {
                        victim.invulnerableTime = 0;
                        victim.setHealth(victim.getMaxHealth());
                        pixie.doHurtTarget(helper.getLevel(), victim);
                    }
                    helper.assertTrue(victim.hasEffect(MobEffects.LEVITATION), "pixie melee hit applies levitation");

                    // Verify Ice weakness (1.5x damage) and Glacius one-shotting 8-HP pixie
                    CornishPixieEntity iceDummy = helper.spawnWithNoFreeWill(WizardingEntities.CORNISH_PIXIE.get(), new Vec3(6.5, 1.5, 2.5));
                    iceDummy.setNoGravity(true);
                    ServerPlayer caster = CastingGameTests.caster(helper, WizardingSpells.GLACIUS);
                    var critAttr = caster.getAttribute(MagicAttributes.CRIT_CHANCE);
                    if (critAttr != null) {
                        critAttr.setBaseValue(0.0);
                    }
                    SpellDamage.Result iceResult = SpellDamage.hurt(
                            caster, caster, iceDummy, 4.0, MagicDamageTypes.SPELL, 0x8BE9FF,
                            SpellDamage.Options.DEFAULT, Set.of(SpellTags.COMBAT, SpellTags.ICE));
                    helper.assertValueEqual(iceResult.affinity(), SpellDamage.Affinity.WEAK, "pixie weak to ice");
                    helper.assertTrue(Math.abs((iceDummy.getMaxHealth() - iceDummy.getHealth()) - 6.0F) < 0.01F,
                            "4.0 ice damage deals 1.5x (6.0)");

                    // Loot table yields pixie wing
                    LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(PIXIE_LOOT);
                    boolean droppedWing = false;
                    for (int roll = 0; roll < 40; roll++) {
                        LootParams params = new LootParams.Builder(helper.getLevel())
                                .withParameter(LootContextParams.ORIGIN, pixie.position())
                                .withParameter(LootContextParams.THIS_ENTITY, pixie)
                                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().playerAttack(caster))
                                .create(LootContextParamSets.ENTITY);
                        if (table.getRandomItems(params, 2000L + roll).stream()
                                .anyMatch(stack -> stack.is(WizardingItems.PIXIE_WING.get()))) {
                            droppedWing = true;
                            break;
                        }
                    }
                    helper.assertTrue(droppedWing, "cornish_pixie loot table drops pixie wing");
                    helper.succeed();
                });
            });
        });
    }

    private static void registerDementorBehavior() {
        TcMagicGameTests.test("creatures/dementor_chill_drain_interrupt_and_affinities",
                TcMagicGameTests.Environment.DEMENTOR_COMBAT, 200, helper -> {
            floor(helper, -6, 16, -6, 6, Blocks.STONE);
            ServerPlayer victim = TestPlayers.spawn(helper, 0.5, 1, 0.5);
            TestPlayers.makeVulnerable(victim);
            victim.giveExperienceLevels(5);

            DementorEntity dementor = helper.spawn(WizardingEntities.DEMENTOR.get(), new Vec3(4.5, 1.5, 0.5));
            dementor.setHealth(20.0F);

            // Chill aura applies Darkness and Slowness within 8 blocks, then clears after moving away
            helper.runAfterDelay(25, () -> {
                helper.assertTrue(victim.hasEffect(MobEffects.DARKNESS), "dementor chill applies darkness");
                helper.assertTrue(victim.hasEffect(MobEffects.SLOWNESS), "dementor chill applies slowness");
                victim.snapTo(helper.absoluteVec(new Vec3(-5.0, 1, 0.5)));
                for (int t = 0; t < 50; t++) {
                    victim.doTick();
                }
                helper.assertFalse(victim.hasEffect(MobEffects.DARKNESS), "darkness clears outside 8 blocks");
                helper.assertFalse(victim.hasEffect(MobEffects.SLOWNESS), "slowness clears outside 8 blocks");

                // Move victim close to trigger soul drain (40 ticks): 6 damage, -1 XP level, +6 heal
                victim.setHealth(victim.getMaxHealth());
                Vec3 drainPos = dementor.position().add(1.1, 0.0, 0.0);
                victim.snapTo(drainPos.x, drainPos.y, drainPos.z);
                dementor.setTarget(victim);

                waitUntil(helper, 25, dementor::isDraining, "dementor begins soul drain channel", () -> {
                    float hpBeforeDrain = victim.getHealth();
                    float dementorHpBeforeDrain = dementor.getHealth();
                    helper.runAfterDelay(45, () -> {
                        helper.assertValueEqual(hpBeforeDrain - victim.getHealth(), 6.0F, "soul drain deals 6 magic damage");
                        helper.assertValueEqual(victim.experienceLevel, 4, "soul drain steals 1 XP level");
                        helper.assertValueEqual(dementor.getHealth(), dementorHpBeforeDrain + 6.0F, "soul drain heals dementor 6 HP");

                        // Interruptible drain when receiving >= 6 damage
                        dementor.discard();
                        DementorEntity interruptorTarget = helper.spawn(WizardingEntities.DEMENTOR.get(), new Vec3(4.5, 1.5, 0.5));
                        victim.snapTo(helper.absoluteVec(new Vec3(5.5, 1, 0.5)));
                        helper.getLevel().getChunkSource().move(victim);
                        interruptorTarget.setTarget(victim);
                        waitUntil(helper, 25, interruptorTarget::isDraining, "second dementor begins draining", () -> {
                            interruptorTarget.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 8.0F);
                            helper.assertFalse(interruptorTarget.isDraining(), "taking >= 6 damage interrupts soul drain");
                            helper.runAfterDelay(45, () -> {
                                helper.assertValueEqual(victim.experienceLevel, 4, "interrupted drain does not steal XP");

                                // Affinities & loot
                                ServerPlayer caster = TestPlayers.spawn(helper, 8.5, 1, 4.5);
                                var critAttr = caster.getAttribute(MagicAttributes.CRIT_CHANCE);
                                if (critAttr != null) {
                                    critAttr.setBaseValue(0.0);
                                }
                                DementorEntity lightDummy = helper.spawnWithNoFreeWill(WizardingEntities.DEMENTOR.get(), new Vec3(10.5, 1.5, 4.5));
                                DementorEntity shadowDummy = helper.spawnWithNoFreeWill(WizardingEntities.DEMENTOR.get(), new Vec3(10.5, 1.5, 3.0));
                                DementorEntity iceDummy = helper.spawnWithNoFreeWill(WizardingEntities.DEMENTOR.get(), new Vec3(10.5, 1.5, 1.5));
                                SpellDamage.Result light = SpellDamage.hurt(caster, caster, lightDummy, 10.0, MagicDamageTypes.SPELL, 0xFFF2AA,
                                        SpellDamage.Options.DEFAULT, Set.of(SpellTags.LIGHT));
                                SpellDamage.Result shadow = SpellDamage.hurt(caster, caster, shadowDummy, 10.0, MagicDamageTypes.SPELL, 0x6A3D9A,
                                        SpellDamage.Options.DEFAULT, Set.of(SpellTags.SHADOW));
                                SpellDamage.Result ice = SpellDamage.hurt(caster, caster, iceDummy, 10.0, MagicDamageTypes.SPELL, 0x8BE9FF,
                                        SpellDamage.Options.DEFAULT, Set.of(SpellTags.ICE));
                                helper.assertValueEqual(light.affinity(), SpellDamage.Affinity.WEAK, "dementor weak to light");
                                helper.assertValueEqual(shadow.affinity(), SpellDamage.Affinity.RESISTED, "dementor resists shadow");
                                helper.assertValueEqual(ice.affinity(), SpellDamage.Affinity.RESISTED, "dementor resists ice");
                                helper.assertTrue(light.finalAmount() > shadow.finalAmount() && shadow.finalAmount() > 0.0,
                                        "light deals more damage than resisted shadow");
                                helper.assertTrue(Math.abs(shadow.finalAmount() - ice.finalAmount()) < 0.01F,
                                        "shadow and ice both resisted equally");

                                LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(DEMENTOR_LOOT);
                                LootParams params = new LootParams.Builder(helper.getLevel())
                                        .withParameter(LootContextParams.ORIGIN, lightDummy.position())
                                        .withParameter(LootContextParams.THIS_ENTITY, lightDummy)
                                        .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().playerAttack(caster))
                                        .create(LootContextParamSets.ENTITY);
                                boolean droppedShroud = table.getRandomItems(params, 3000L).stream()
                                        .anyMatch(stack -> stack.is(WizardingItems.DEMENTOR_SHROUD.get()));
                                helper.assertTrue(droppedShroud, "dementor loot table drops dementor shroud");
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    private static void registerDementorLumosRepel() {
        TcMagicGameTests.test("creatures/dementor_lumos_repel_and_companion",
                TcMagicGameTests.Environment.DEMENTOR_LUMOS, 200, helper -> {
            floor(helper, -8, 8, -8, 8, Blocks.STONE);
            ServerPlayer playerA = CastingGameTests.caster(helper, WizardingSpells.LUMOS);
            playerA.setGameMode(GameType.SURVIVAL);
            TestPlayers.makeVulnerable(playerA);
            playerA.snapTo(helper.absoluteVec(new Vec3(-6.5, 1, -4.5)));
            helper.getLevel().getChunkSource().move(playerA);

            ServerPlayer playerB = TestPlayers.spawn(helper, 6.5, 1, 5.5);
            TestPlayers.makeVulnerable(playerB);

            DementorEntity dementor = helper.spawn(WizardingEntities.DEMENTOR.get(), new Vec3(-3.5, 1.5, -4.5));
            helper.assertValueEqual(SpellCasting.cast(playerA, WizardingSpells.LUMOS), CastResult.SUCCESS, "player A lights lumos");

            // Tick playerA so any pre-existing chill expires while Lumos protects A and repels dementor past 8 blocks
            runTicks(helper, 50, () -> playerA.doTick(), () -> {
                helper.assertTrue(dementor.distanceTo(playerA) > 8.0,
                        "lumos repelled dementor beyond 8 blocks: " + dementor.distanceTo(playerA));
                helper.assertFalse(playerA.hasEffect(MobEffects.DARKNESS), "player A protected from darkness");
                helper.assertFalse(playerA.hasEffect(MobEffects.SLOWNESS), "player A protected from slowness");

                // Companion B outside A's Lumos radius still gets attacked/chilled when a dementor is near B
                DementorEntity nearB = helper.spawn(WizardingEntities.DEMENTOR.get(), new Vec3(5.5, 1.5, 6.5));
                helper.runAfterDelay(25, () -> {
                    helper.assertTrue(playerB.hasEffect(MobEffects.DARKNESS), "companion B outside lumos still chilled");
                    nearB.discard();
                    TestPlayers.logOut(helper, playerB);

                    // Enlarged Lumos (radius_9 => 12.0 blocks) repels dementor placed 9.5 blocks away
                    SpellCasting.cast(playerA, WizardingSpells.LUMOS); // turn off first
                    MagicData.update(playerA, data -> data.withSpellTalents(Map.of(WizardingSpells.LUMOS, List.of(
                            "duration_1", "duration_2", "night_eye", "duration_4", "duration_5",
                            "beacon_light", "blind_immune", "duration_8", "radius_9"))));
                    dementor.snapTo(helper.absoluteVec(new Vec3(3.0, 1.5, -4.5)));
                    dementor.setDeltaMovement(Vec3.ZERO);
                    SpellCasting.resetCooldown(playerA, WizardingSpells.LUMOS);
                    helper.assertValueEqual(SpellCasting.cast(playerA, WizardingSpells.LUMOS), CastResult.SUCCESS, "enlarged lumos cast");

                    waitUntil(helper, 50, () -> dementor.distanceTo(playerA) > 12.0,
                            "enlarged lumos repels dementor beyond 12 blocks", () -> {
                        // Turning Lumos off lets dementor approach again
                        double farDist = dementor.distanceTo(playerA);
                        SpellCasting.cast(playerA, WizardingSpells.LUMOS);
                        waitUntil(helper, 100, () -> dementor.distanceTo(playerA) < farDist - 1.5,
                                () -> "dementor approaches again after lumos ends (farDist=" + farDist
                                        + ", now=" + dementor.distanceTo(playerA)
                                        + ", pos=" + dementor.position()
                                        + ", target=" + dementor.getTarget()
                                        + ", lumos=" + SpellCasting.isActive(playerA, WizardingSpells.LUMOS)
                                        + ", repelled=" + dementor.isRepelledByLumos() + ")",
                                helper::succeed);
                    });
                });
            });
        });
    }

    private static void registerSpawnEggsAndPeaceful() {
        TcMagicGameTests.test("creatures/spawn_eggs_and_peaceful_difficulty", TcMagicGameTests.Environment.PEACEFUL, 100, helper -> {
            floor(helper, -2, 6, -2, 2, Blocks.GRASS_BLOCK);
            ServerPlayer creator = TestPlayers.spawn(helper, -1.0, 1, 0.5);
            creator.setGameMode(GameType.CREATIVE);

            useEgg(helper, creator, WizardingItems.CORNISH_PIXIE_SPAWN_EGG.get(), new BlockPos(0, 0, 0));
            useEgg(helper, creator, WizardingItems.NIFFLER_SPAWN_EGG.get(), new BlockPos(1, 0, 0));
            useEgg(helper, creator, WizardingItems.DEMENTOR_SPAWN_EGG.get(), new BlockPos(2, 0, 0));

            AABB box = helper.getBounds().inflate(4.0);
            List<CornishPixieEntity> pixies = helper.getLevel().getEntitiesOfClass(CornishPixieEntity.class, box);
            List<NifflerEntity> nifflers = helper.getLevel().getEntitiesOfClass(NifflerEntity.class, box);
            List<DementorEntity> dementors = helper.getLevel().getEntitiesOfClass(DementorEntity.class, box);
            helper.assertValueEqual(pixies.size(), 1, "spawn egg created 1 pixie");
            helper.assertValueEqual(nifflers.size(), 1, "spawn egg created 1 niffler");
            helper.assertValueEqual(dementors.size(), 1, "spawn egg created 1 dementor");

            MinecraftServer server = helper.getLevel().getServer();
            Difficulty previous = server.getWorldData().getDifficulty();
            server.setDifficulty(Difficulty.PEACEFUL, true);
            helper.runAfterDelay(2, () -> {
                try {
                    helper.assertFalse(pixies.get(0).isAlive(), "pixie despawns in peaceful difficulty");
                    helper.assertFalse(dementors.get(0).isAlive(), "dementor despawns in peaceful difficulty");
                    helper.assertTrue(nifflers.get(0).isAlive(), "niffler remains in peaceful difficulty");
                } finally {
                    server.setDifficulty(previous, true);
                }
                helper.succeed();
            });
        });
    }

    private static void useEgg(GameTestHelper helper, ServerPlayer player, Item egg, BlockPos relGround) {
        BlockPos abs = helper.absolutePos(relGround);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(egg));
        InteractionResult result = player.getMainHandItem().useOn(new UseOnContext(
                player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
        helper.assertTrue(result.consumesAction(), "spawn egg used for " + egg);
    }

    private static void floor(GameTestHelper helper, int minX, int maxX, int minZ, int maxZ, net.minecraft.world.level.block.Block block) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                helper.setBlock(new BlockPos(x, 0, z), block);
            }
        }
    }

    private static int pocketCount(NifflerEntity niffler, Item item) {
        return niffler.pocketView().stream()
                .filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    private static int countItemsAround(ServerLevel level, Vec3 pos, double radius, Item item) {
        return level.getEntitiesOfClass(
                        ItemEntity.class,
                        new AABB(pos, pos).inflate(radius),
                        entity -> entity.isAlive() && entity.getItem().is(item))
                .stream()
                .mapToInt(entity -> entity.getItem().getCount())
                .sum();
    }

    private static void waitUntil(
            GameTestHelper helper, int remainingTicks, BooleanSupplier condition, String failureMessage, Runnable onReady) {
        waitUntil(helper, remainingTicks, condition, () -> failureMessage, onReady);
    }

    private static void waitUntil(
            GameTestHelper helper,
            int remainingTicks,
            BooleanSupplier condition,
            java.util.function.Supplier<String> failureMessage,
            Runnable onReady) {
        if (condition.getAsBoolean()) {
            onReady.run();
            return;
        }
        if (remainingTicks <= 0) {
            helper.fail(failureMessage.get());
            return;
        }
        helper.runAfterDelay(1, () -> waitUntil(helper, remainingTicks - 1, condition, failureMessage, onReady));
    }

    private static void runTicks(GameTestHelper helper, int remainingTicks, Runnable perTick, Runnable after) {
        if (remainingTicks <= 0) {
            after.run();
            return;
        }
        perTick.run();
        helper.runAfterDelay(1, () -> runTicks(helper, remainingTicks - 1, perTick, after));
    }
}
