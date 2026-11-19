package tc.magiccraft.gametest;

import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.arcana.ArcanaSpells;
import tc.magiccraft.content.wizarding.WandCores;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.content.wizarding.creature.BossProjectileEntity;
import tc.magiccraft.content.wizarding.creature.DementorEntity;
import tc.magiccraft.content.wizarding.creature.TrollEntity;
import tc.magiccraft.content.wizarding.creature.UmbralArchmageEntity;
import tc.magiccraft.content.wizarding.creature.WizardingCreatureConfig;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.player.MagicData;

/** End-to-end tests for bosses, boss projectiles, and boss loot (Group 14). */
final class BossGameTests {
    private static final ResourceKey<LootTable> TROLL_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, TcMagic.id("entities/troll"));
    private static final ResourceKey<LootTable> ARCHMAGE_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, TcMagic.id("entities/umbral_archmage"));

    private BossGameTests() {
    }

    static void register() {
        registerUniversalRules();
        registerProjectiles();
        registerTrollCombat();
        registerTrollSlamCounters();
        registerArchmageAttacks();
        registerArchmageShields();
        registerArchmageShieldTimeoutAndReset();
        registerLootAndSpawnEggs();
    }

    private static void registerUniversalRules() {
        TcMagicGameTests.test("bosses/universal_rules_bar_control_immune_persistence_and_reset", 520, helper -> {
            int floorY = 20;
            floor(helper, -6, 6, floorY, -6, 6, Blocks.STONE);
            ServerPlayer viewer = CastingGameTests.caster(helper, WizardingSpells.STUPEFY);
            viewer.snapTo(helper.absoluteVec(new Vec3(-3.5, floorY + 1, 0.5)));
            helper.getLevel().getChunkSource().move(viewer);
            TrollEntity troll = helper.spawn(WizardingEntities.TROLL.get(), new Vec3(2.5, floorY + 1, 0.5));
            var followAttr = troll.getAttribute(Attributes.FOLLOW_RANGE);
            if (followAttr != null) {
                followAttr.setBaseValue(7.0);
            }
            helper.assertFalse(troll.removeWhenFarAway(500.0), "boss never naturally despawns by distance");
            helper.assertTrue(troll.requiresCustomPersistence(), "boss requires custom persistence");

            waitUntil(helper, 20, () -> troll.bossController().viewers().contains(viewer), "boss bar shown to nearby player", () -> {
                helper.assertValueEqual(
                        troll.bossController().barTitle().getString(),
                        troll.getDisplayName().getString(),
                        "boss bar displays Troll name");
                viewer.lookAt(EntityAnchorArgument.Anchor.EYES, troll.getBoundingBox().getCenter());
                helper.assertValueEqual(SpellCasting.cast(viewer, WizardingSpells.STUPEFY), CastResult.SUCCESS, "stupefy hits troll");
                waitUntil(helper, 10, () -> troll.getHealth() < troll.getMaxHealth(), "stupefy damages troll", () -> {
                    helper.assertFalse(troll.hasEffect(MagicEffects.STUNNED), "troll immune to stunned control effect");
                    helper.assertFalse(troll.isStunnedState(), "stupefy does not enter stunned state");

                    viewer.setGameMode(GameType.CREATIVE);
                    troll.setTarget(null);
                    troll.setHealth(100.0F);
                    waitUntil(helper, WizardingCreatureConfig.bossResetTicks() + 20,
                            () -> troll.getHealth() >= troll.getMaxHealth() - 0.01F,
                            "boss heals to full after 20s without target",
                            () -> {
                                helper.assertTrue(troll.bossController().barProgress() >= 0.99F, "boss bar resets to full");
                                troll.discard();
                                helper.succeed();
                            });
                });
            });
        });
    }

    private static void registerProjectiles() {
        TcMagicGameTests.test("bosses/projectiles_deal_damage_and_protego_blocks", 140, helper -> {
            int floorY = 20;
            floor(helper, -6, 6, floorY, -6, 6, Blocks.STONE);
            TrollEntity shooter = helper.spawnWithNoFreeWill(WizardingEntities.TROLL.get(), new Vec3(-4.5, floorY + 1, 0.5));
            ServerPlayer target = CastingGameTests.caster(helper, WizardingSpells.PROTEGO);
            TestPlayers.makeVulnerable(target);
            target.snapTo(helper.absoluteVec(new Vec3(3.5, floorY + 1, 0.5)));

            BossProjectileEntity boulder = BossProjectileEntity.launch(
                    helper.getLevel(),
                    shooter,
                    shooter.getEyePosition(),
                    target.getBoundingBox().getCenter(),
                    BossProjectileEntity.Kind.BOULDER,
                    8.0F,
                    1.5);
            helper.assertFalse(boulder.isMagicDamage(), "boulder is physical thrown damage");
            helper.assertTrue(boulder.getItem().is(Items.COBBLESTONE), "boulder displays cobblestone");

            waitUntil(helper, 40, () -> target.getHealth() < target.getMaxHealth(), "boulder hits player", () -> {
                helper.assertValueEqual(target.getMaxHealth() - target.getHealth(), 8.0F, "boulder deals 8 damage");
                target.setHealth(target.getMaxHealth());
                target.invulnerableTime = 0;

                BossProjectileEntity bolt = BossProjectileEntity.launch(
                        helper.getLevel(),
                        shooter,
                        shooter.getEyePosition(),
                        target.getBoundingBox().getCenter(),
                        BossProjectileEntity.Kind.SHADOW_BOLT,
                        6.0F,
                        1.6);
                helper.assertTrue(bolt.isMagicDamage(), "shadow bolt is magic damage");
                helper.assertTrue(bolt.getItem().is(Items.ECHO_SHARD), "shadow bolt displays echo shard");

                waitUntil(helper, 40, () -> target.getHealth() < target.getMaxHealth(), "shadow bolt hits player", () -> {
                    helper.assertValueEqual(target.getMaxHealth() - target.getHealth(), 6.0F, "shadow bolt deals 6 damage");
                    target.setHealth(target.getMaxHealth());
                    target.invulnerableTime = 0;
                    helper.assertValueEqual(SpellCasting.pressUse(target), CastResult.SUCCESS, "protego raised");
                    helper.assertTrue(ShieldHandler.isShielding(target), "player is shielded");

                    BossProjectileEntity blockedBolt = BossProjectileEntity.launch(
                            helper.getLevel(),
                            shooter,
                            shooter.getEyePosition(),
                            target.getBoundingBox().getCenter(),
                            BossProjectileEntity.Kind.SHADOW_BOLT,
                            6.0F,
                            1.6);
                    helper.runAfterDelay(20, () -> {
                        helper.assertValueEqual(target.getHealth(), target.getMaxHealth(), "protego blocks shadow bolt");
                        SpellCasting.releaseUse(target);
                        blockedBolt.discard();
                        shooter.discard();
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void registerTrollCombat() {
        TcMagicGameTests.test("bosses/troll_combat_slam_throw_and_enrage", 220, helper -> {
            int floorY = 20;
            floor(helper, -7, 7, floorY, -7, 7, Blocks.STONE);
            TrollEntity troll = helper.spawn(WizardingEntities.TROLL.get(), new Vec3(0.5, floorY + 1, 0.5));
            double baseSpeed = troll.getAttributeValue(Attributes.MOVEMENT_SPEED);
            int baseSlamInterval = troll.effectiveSlamInterval();
            int baseThrowInterval = troll.effectiveThrowInterval();

            ServerPlayer groundedVictim = TestPlayers.spawn(helper, 3.0, floorY + 1, 0.5);
            TestPlayers.makeVulnerable(groundedVictim);
            groundedVictim.setOnGround(true);

            ServerPlayer airborneVictim = TestPlayers.spawn(helper, -2.5, floorY + 2.5, 0.5);
            TestPlayers.makeVulnerable(airborneVictim);
            airborneVictim.setNoGravity(true);
            airborneVictim.setOnGround(false);

            ServerPlayer farDodger = TestPlayers.spawn(helper, 6.5, floorY + 1, 5.5);
            TestPlayers.makeVulnerable(farDodger);
            farDodger.setOnGround(true);

            troll.setTarget(groundedVictim);
            troll.beginSlamWindup();
            helper.assertTrue(troll.isSlamWindingUp(), "troll enters slam windup");

            waitUntil(helper, 50, () -> troll.combatState() == TrollEntity.CombatState.SLAM_RECOVER,
                    "troll executes ground slam after 1.5s windup", () -> {
                helper.assertValueEqual(groundedVictim.getMaxHealth() - groundedVictim.getHealth(), 10.0F,
                        "grounded victim in 6 blocks takes 10 slam damage");
                helper.assertTrue(groundedVictim.getDeltaMovement().y > 0.4, "grounded victim launched upward");
                helper.assertValueEqual(airborneVictim.getHealth(), airborneVictim.getMaxHealth(),
                        "airborne victim dodges slam");
                helper.assertValueEqual(farDodger.getHealth(), farDodger.getMaxHealth(),
                        "far victim beyond 6 blocks dodges slam");

                // Ranged boulder throw between 8 and 20 blocks
                groundedVictim.setGameMode(GameType.CREATIVE);
                airborneVictim.setGameMode(GameType.CREATIVE);
                troll.snapTo(helper.absoluteVec(new Vec3(-5.5, floorY + 1, -5.5)));
                farDodger.snapTo(helper.absoluteVec(new Vec3(5.5, floorY + 1, 5.5)));
                troll.setTarget(farDodger);

                AABB searchBox = new AABB(
                        Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, floorY, 0))),
                        Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, floorY + 4, 0)))).inflate(20.0);
                waitUntil(helper, 80, () -> !helper.getLevel().getEntitiesOfClass(
                                BossProjectileEntity.class,
                                searchBox,
                                proj -> proj.kind() == BossProjectileEntity.Kind.BOULDER && proj.getOwner() == troll)
                        .isEmpty(),
                        "troll throws boulder at distant target", () -> {
                    // Enrage below 30% HP boosts speed and shortens cooldowns
                    troll.setHealth(troll.getMaxHealth() * 0.25F);
                    helper.runAfterDelay(2, () -> {
                        helper.assertTrue(troll.isEnraged(), "troll enraged below 30% health");
                        helper.assertTrue(troll.getAttributeValue(Attributes.MOVEMENT_SPEED) > baseSpeed + 0.01,
                                "enraged troll gains movement speed");
                        helper.assertTrue(troll.effectiveSlamInterval() < baseSlamInterval,
                                "enraged troll slam interval reduced");
                        helper.assertTrue(troll.effectiveThrowInterval() < baseThrowInterval,
                                "enraged troll throw interval reduced");
                        troll.discard();
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void registerTrollSlamCounters() {
        TcMagicGameTests.test("bosses/troll_slam_counters_levitation_and_expelliarmus", 340, helper -> {
            int floorY = 20;
            floor(helper, -6, 6, floorY, -6, 6, Blocks.STONE);
            ServerPlayer caster = CastingGameTests.caster(helper, WizardingSpells.WINGARDIUM_LEVIOSA, WizardingSpells.EXPELLIARMUS);
            zeroCrit(caster);
            caster.snapTo(helper.absoluteVec(new Vec3(-4.5, floorY + 1, 0.5)));

            TrollEntity trollA = helper.spawnWithNoFreeWill(WizardingEntities.TROLL.get(), new Vec3(0.5, floorY + 1, 0.5));
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, trollA.getBoundingBox().getCenter());

            // Outside slam windup: Levitation fails and Expelliarmus does not disarm
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.WINGARDIUM_LEVIOSA), CastResult.NO_TARGET,
                    "levitation does not trigger outside slam windup");
            helper.assertFalse(trollA.isStunnedState(), "troll not stunned outside windup");
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS), CastResult.SUCCESS,
                    "expelliarmus damages troll outside windup");
            helper.assertTrue(trollA.hasClub(), "expelliarmus does not disarm club outside windup");
            SpellCasting.resetCooldown(caster, WizardingSpells.EXPELLIARMUS);

            // During slam windup: Levitation slams club onto troll for 30 damage + 5s stun + 50% vulnerability
            trollA.setHealth(trollA.getMaxHealth());
            trollA.invulnerableTime = 0;
            trollA.beginSlamWindup();
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.WINGARDIUM_LEVIOSA), CastResult.SUCCESS,
                    "levitation succeeds during slam windup");
            helper.assertFalse(trollA.isSlamWindingUp(), "slam windup canceled by levitation");
            helper.assertTrue(trollA.isStunnedState(), "troll stunned after levitation counter");
            helper.assertTrue(CastingGameTests.cooldown(caster, WizardingSpells.WINGARDIUM_LEVIOSA) > 0,
                    "levitation enters cooldown");
            helper.assertTrue(Math.abs((trollA.getMaxHealth() - trollA.getHealth()) - 30.0F) < 0.01F,
                    "levitation self-club hit deals 30 damage");

            float hpBeforeExtra = trollA.getHealth();
            trollA.invulnerableTime = 0;
            trollA.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 10.0F);
            helper.assertTrue(Math.abs((hpBeforeExtra - trollA.getHealth()) - 15.0F) < 0.01F,
                    "stunned troll takes +50% damage");
            trollA.discard();

            // During slam windup: Expelliarmus disarms club for 12s and halves melee swing damage
            TrollEntity trollB = helper.spawn(WizardingEntities.TROLL.get(), new Vec3(0.5, floorY + 1, 0.5));
            ServerPlayer punchingBag = TestPlayers.spawn(helper, 2.0, floorY + 1, 0.5);
            TestPlayers.makeVulnerable(punchingBag);
            trollB.beginSlamWindup();
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, trollB.getBoundingBox().getCenter());
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS), CastResult.SUCCESS,
                    "expelliarmus succeeds during slam windup");
            helper.assertFalse(trollB.isSlamWindingUp(), "slam windup canceled by expelliarmus");
            helper.assertFalse(trollB.hasClub(), "troll disarmed of its club");
            helper.assertTrue(CastingGameTests.cooldown(caster, WizardingSpells.EXPELLIARMUS) > 0,
                    "expelliarmus enters cooldown");
            trollB.setTarget(punchingBag);

            waitUntil(helper, 35, () -> punchingBag.getHealth() < punchingBag.getMaxHealth(),
                    "disarmed troll still swings unarmed", () -> {
                helper.assertValueEqual(punchingBag.getMaxHealth() - punchingBag.getHealth(), 6.0F,
                        "unarmed troll melee damage is halved to 6");
                helper.assertFalse(trollB.isSlamWindingUp(), "disarmed troll cannot slam");
                waitUntil(helper, WizardingCreatureConfig.trollDisarmTicks() + 10, trollB::hasClub,
                        "club returns after 12 seconds", () -> {
                            trollB.discard();
                            helper.succeed();
                        });
            });
        });
    }

    private static void registerArchmageAttacks() {
        TcMagicGameTests.test("bosses/archmage_attacks_bolts_blink_drain_and_summon", 260, helper -> {
            int floorY = 45;
            floor(helper, -7, 7, floorY, -7, 7, Blocks.STONE);
            UmbralArchmageEntity boss = helper.spawn(WizardingEntities.UMBRAL_ARCHMAGE.get(), new Vec3(-4.5, floorY + 2, 0.5));
            ServerPlayer target = CastingGameTests.caster(helper, WizardingSpells.PROTEGO);
            TestPlayers.makeVulnerable(target);
            target.snapTo(helper.absoluteVec(new Vec3(3.5, floorY + 1, 0.5)));
            boss.setTarget(target);

            // Fires 3-shot shadow bolt burst when targeting player
            AABB scanBox = new AABB(
                    Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, floorY, 0))),
                    Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, floorY + 4, 0)))).inflate(20.0);
            waitUntil(helper, 70, () -> !helper.getLevel().getEntitiesOfClass(
                            BossProjectileEntity.class,
                            scanBox,
                            proj -> proj.kind() == BossProjectileEntity.Kind.SHADOW_BOLT && proj.getOwner() == boss)
                    .isEmpty(),
                    "archmage fires shadow bolts", () -> {
                // Protego blocks incoming shadow bolts
                helper.assertValueEqual(SpellCasting.pressUse(target), CastResult.SUCCESS, "protego active");
                BossProjectileEntity incoming = BossProjectileEntity.launch(
                        helper.getLevel(), boss, boss.getEyePosition(), target.getBoundingBox().getCenter(),
                        BossProjectileEntity.Kind.SHADOW_BOLT, 6.0F, 1.8);
                target.setHealth(target.getMaxHealth());
                helper.runAfterDelay(15, () -> {
                    helper.assertValueEqual(target.getHealth(), target.getMaxHealth(), "protego blocked shadow bolt");
                    incoming.discard();
                    SpellCasting.releaseUse(target);
                    target.setHealth(target.getMaxHealth());
                    target.snapTo(helper.absoluteVec(new Vec3(3.5, floorY + 1, 0.5)));
                    boss.snapTo(helper.absoluteVec(new Vec3(-3.5, floorY + 2, 0.5)));
                    boss.setTarget(target);

                    // Wait for life drain to begin, then block LOS with stone wall to interrupt it
                    waitUntil(helper, 90, boss::isDraining, "archmage starts channeling life drain", () -> {
                        for (int y = floorY + 1; y <= floorY + 4; y++) {
                            for (int z = -2; z <= 2; z++) {
                                helper.setBlock(new BlockPos(0, y, z), Blocks.STONE);
                            }
                        }
                        waitUntil(helper, 10, () -> !boss.isDraining(), "blocking line of sight interrupts life drain", () -> {
                            // Clear wall and step within 4 blocks -> apparition blink to 10-14 blocks away
                            for (int y = floorY + 1; y <= floorY + 4; y++) {
                                for (int z = -2; z <= 2; z++) {
                                    helper.setBlock(new BlockPos(0, y, z), Blocks.AIR);
                                }
                            }
                            target.snapTo(boss.getX() + 1.5, boss.getY(), boss.getZ());
                            waitUntil(helper, 20, () -> boss.distanceTo(target) >= 9.5,
                                    "archmage apparates away when player gets within 4 blocks", () -> {
                                // Break shield via bypass and drop below 50% HP -> spawns 2 Dementors
                                boss.hurtServer(helper.getLevel(), helper.getLevel().damageSources().fellOutOfWorld(), 210.0F);
                                List<DementorEntity> summoned = helper.getLevel().getEntitiesOfClass(
                                        DementorEntity.class,
                                        boss.getBoundingBox().inflate(10.0));
                                helper.assertValueEqual(summoned.size(), 2, "archmage summons 2 dementors at 50% health");
                                summoned.forEach(DementorEntity::discard);
                                boss.discard();
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    private static void registerArchmageShields() {
        TcMagicGameTests.test("bosses/archmage_elemental_shields", 160, helper -> {
            int floorY = 70;
            floor(helper, -6, 6, floorY, -6, 6, Blocks.STONE);
            UmbralArchmageEntity boss = helper.spawnWithNoFreeWill(WizardingEntities.UMBRAL_ARCHMAGE.get(), new Vec3(2.5, floorY + 1.5, 0.5));
            ServerPlayer caster = CastingGameTests.caster(
                    helper,
                    WizardingSpells.INCENDIO,
                    WizardingSpells.GLACIUS,
                    ArcanaSpells.CHAIN_LIGHTNING,
                    ArcanaSpells.ARCANE_MISSILES,
                    WizardingSpells.AGUAMENTI);
            zeroCrit(caster);
            caster.snapTo(helper.absoluteVec(new Vec3(-3.5, floorY + 1, 0.5)));
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());

            helper.runAfterDelay(2, () -> {
                helper.assertTrue(boss.isShieldActive(), "archmage deploys opening elemental shield");
                UmbralArchmageEntity.ShieldElement firstElement = boss.activeShieldElement();
                helper.assertTrue(firstElement != null, "opening shield element is non-null");
                helper.assertTrue(boss.bossController().barTitle().getString().contains(
                                net.minecraft.network.chat.Component.translatable("spell_tag.tcmagic." + firstElement.id()).getString()),
                        "boss bar shows active shield element");
                helper.assertValueEqual(boss.bossController().barColor(), firstElement.barColor(),
                        "boss bar color matches shield element");

                // Non-matching physical and wrong-element spell damage are blocked
                helper.assertFalse(boss.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 20.0F),
                        "shield blocks physical damage");
                caster.lookAt(EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
                SpellCasting.cast(caster, WizardingSpells.AGUAMENTI);
                helper.assertValueEqual(boss.getHealth(), boss.getMaxHealth(), "wrong element spell deals 0 damage");
                helper.assertValueEqual(boss.shieldHits(), 0, "wrong element does not increment shield hits");

                // Matching wand basic attack hits 3 times (across 1s) -> shield shatters -> 6s stun + 25% extra damage
                Identifier matchingCore = switch (firstElement) {
                    case FIRE -> WandCores.PHOENIX_FEATHER;
                    case ICE -> WandCores.UNICORN_HAIR;
                    case LIGHTNING -> WandCores.THUNDERBIRD_TAIL_FEATHER;
                    case ARCANE -> WandCores.DRAGON_HEARTSTRING;
                };
                caster.setItemInHand(InteractionHand.MAIN_HAND,
                        WandItem.withCore(new ItemStack(WizardingItems.NOVICE_WAND.get()), matchingCore));
                caster.lookAt(EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
                helper.assertValueEqual(SpellCasting.castBasic(caster), CastResult.SUCCESS, "matching basic attack 1");
                helper.assertValueEqual(boss.shieldHits(), 1, "basic attack increments shield hits");

                helper.runAfterDelay(20, () -> {
                    caster.lookAt(EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
                    helper.assertValueEqual(SpellCasting.castBasic(caster), CastResult.SUCCESS, "matching basic attack 2");
                    helper.assertValueEqual(boss.shieldHits(), 2, "second hit brings count to 2");

                    helper.runAfterDelay(20, () -> {
                        caster.lookAt(EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
                        helper.assertValueEqual(SpellCasting.castBasic(caster), CastResult.SUCCESS, "matching basic attack 3");
                        helper.assertFalse(boss.isShieldActive(), "shield shatters on 3rd matching hit");
                        helper.assertTrue(boss.isStunnedState(), "archmage stunned after shield shatter");

                        float before = boss.getHealth();
                        boss.invulnerableTime = 0;
                        boss.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 100.0F);
                        helper.assertTrue(Math.abs((before - boss.getHealth()) - 125.0F) < 0.01F,
                                "stunned archmage takes +25% damage (100 -> 125)");
                        helper.assertTrue(boss.isShieldActive(), "dropping below 75% HP deploys next shield");
                        helper.assertTrue(boss.activeShieldElement() != firstElement,
                                "consecutive shield element never repeats");
                        boss.discard();
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void registerArchmageShieldTimeoutAndReset() {
        TcMagicGameTests.test("bosses/archmage_shield_timeout_and_combat_reset", 1000, helper -> {
            int floorY = 95;
            floor(helper, -6, 6, floorY, -6, 6, Blocks.STONE);
            UmbralArchmageEntity boss = helper.spawn(WizardingEntities.UMBRAL_ARCHMAGE.get(), new Vec3(2.5, floorY + 1.5, 0.5));
            var flyAttr = boss.getAttribute(Attributes.FLYING_SPEED);
            if (flyAttr != null) {
                flyAttr.setBaseValue(0.0);
            }
            ServerPlayer target = TestPlayers.spawn(helper, -3.5, floorY + 1, 0.5);
            boss.setTarget(target);

            helper.runAfterDelay(2, () -> {
                helper.assertTrue(boss.isShieldActive(), "initial shield active");
                // Keep target valid while waiting 25s (500 ticks) for shield to self-dissipate
                waitUntil(helper, WizardingCreatureConfig.archmageShieldDurationTicks() + 10,
                        () -> !boss.isShieldActive(),
                        "unbroken shield self-dissipates after 25s", () -> {
                    helper.assertFalse(boss.isStunnedState(), "timed-out shield does not stun archmage");
                    // Drop HP to 60% -> triggers 75% shield phase
                    boss.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 160.0F);
                    helper.assertValueEqual(boss.shieldPhase(), 1, "shield phase advanced to 1");
                    helper.assertTrue(boss.isShieldActive(), "75% shield deployed");

                    // Leave combat for 20s -> heals to full and resets shield progress
                    target.setGameMode(GameType.CREATIVE);
                    boss.setTarget(null);
                    waitUntil(helper, WizardingCreatureConfig.bossResetTicks() + 20,
                            () -> boss.getHealth() >= boss.getMaxHealth() - 0.01F,
                            "archmage heals to full after 20s without target", () -> {
                        helper.assertValueEqual(boss.shieldPhase(), 0, "shield phase reset to 0");
                        helper.assertFalse(boss.isShieldActive(), "active shield cleared on reset");
                        boss.discard();
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void registerLootAndSpawnEggs() {
        TcMagicGameTests.test("bosses/loot_tables_and_spawn_eggs", TcMagicGameTests.Environment.BOSS_PEACEFUL, 100, helper -> {
            int floorY = 20;
            floor(helper, -4, 6, floorY, -4, 4, Blocks.STONE);
            ServerPlayer creator = TestPlayers.spawn(helper, -2.0, floorY + 1, 0.5);
            creator.setGameMode(GameType.CREATIVE);

            useEgg(helper, creator, WizardingItems.TROLL_SPAWN_EGG.get(), new BlockPos(0, floorY, 0));
            useEgg(helper, creator, WizardingItems.UMBRAL_ARCHMAGE_SPAWN_EGG.get(), new BlockPos(3, floorY, 0));

            AABB box = AABB.encapsulatingFullBlocks(
                    helper.absolutePos(new BlockPos(-4, floorY, -4)),
                    helper.absolutePos(new BlockPos(6, floorY + 6, 4)));
            List<TrollEntity> trolls = helper.getLevel().getEntitiesOfClass(TrollEntity.class, box);
            List<UmbralArchmageEntity> archmages = helper.getLevel().getEntitiesOfClass(UmbralArchmageEntity.class, box);
            helper.assertValueEqual(trolls.size(), 1, "troll spawn egg spawns 1 troll");
            helper.assertValueEqual(archmages.size(), 1, "archmage spawn egg spawns 1 archmage");

            TrollEntity troll = trolls.get(0);
            UmbralArchmageEntity archmage = archmages.get(0);

            // Verify Troll loot table guarantees tusks + insight and yields whisker + trollbone_staff across seeds
            LootTable trollTable = helper.getLevel().getServer().reloadableRegistries().getLootTable(TROLL_LOOT);
            boolean sawWhisker = false;
            boolean sawTrollStaff = false;
            for (int roll = 0; roll < 80; roll++) {
                LootParams params = new LootParams.Builder(helper.getLevel())
                        .withParameter(LootContextParams.ORIGIN, troll.position())
                        .withParameter(LootContextParams.THIS_ENTITY, troll)
                        .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().playerAttack(creator))
                        .create(LootContextParamSets.ENTITY);
                List<ItemStack> drops = trollTable.getRandomItems(params, 1000L + roll);
                int tusks = countInStacks(drops, WizardingItems.TROLL_TUSK.get());
                int insights = countInStacks(drops, tc.magiccraft.core.MagicItems.ARCANE_INSIGHT.get());
                helper.assertTrue(tusks >= 2 && tusks <= 3, "troll drops 2..3 tusks: " + tusks);
                helper.assertValueEqual(insights, 1, "troll drops 1 arcane insight");
                if (countInStacks(drops, WizardingItems.TROLL_WHISKER.get()) > 0) {
                    sawWhisker = true;
                }
                for (ItemStack drop : drops) {
                    if (drop.is(WizardingItems.TROLLBONE_STAFF.get())) {
                        sawTrollStaff = true;
                        helper.assertValueEqual(WandItem.core(drop).orElse(null), WandCores.TROLL_WHISKER,
                                "trollbone staff drops with troll_whisker core");
                    }
                }
            }
            helper.assertTrue(sawWhisker, "troll drops troll_whisker across rolls");
            helper.assertTrue(sawTrollStaff, "troll drops trollbone_staff across rolls");

            // Verify Umbral Archmage loot table
            LootTable archmageTable = helper.getLevel().getServer().reloadableRegistries().getLootTable(ARCHMAGE_LOOT);
            boolean sawEclipseStaff = false;
            for (int roll = 0; roll < 80; roll++) {
                LootParams params = new LootParams.Builder(helper.getLevel())
                        .withParameter(LootContextParams.ORIGIN, archmage.position())
                        .withParameter(LootContextParams.THIS_ENTITY, archmage)
                        .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().playerAttack(creator))
                        .create(LootContextParamSets.ENTITY);
                List<ItemStack> drops = archmageTable.getRandomItems(params, 5000L + roll);
                helper.assertValueEqual(countInStacks(drops, WizardingItems.ECLIPSE_CORE.get()), 1, "archmage drops 1 eclipse_core");
                helper.assertValueEqual(countInStacks(drops, tc.magiccraft.core.MagicItems.ARCANE_INSIGHT.get()), 2, "archmage drops 2 arcane insights");
                int shrouds = countInStacks(drops, WizardingItems.DEMENTOR_SHROUD.get());
                helper.assertTrue(shrouds >= 4 && shrouds <= 6, "archmage drops 4..6 dementor shrouds: " + shrouds);
                for (ItemStack drop : drops) {
                    if (drop.is(WizardingItems.ECLIPSE_STAFF.get())) {
                        sawEclipseStaff = true;
                        helper.assertValueEqual(WandItem.core(drop).orElse(null), WandCores.THESTRAL_TAIL_HAIR,
                                "eclipse staff drops with thestral_tail_hair core");
                    }
                }
            }
            helper.assertTrue(sawEclipseStaff, "archmage drops eclipse_staff across rolls");

            // Peaceful difficulty despawns both bosses
            MinecraftServer server = helper.getLevel().getServer();
            Difficulty previous = server.getWorldData().getDifficulty();
            server.setDifficulty(Difficulty.PEACEFUL, true);
            helper.runAfterDelay(2, () -> {
                try {
                    helper.assertFalse(troll.isAlive(), "troll despawns in peaceful difficulty");
                    helper.assertFalse(archmage.isAlive(), "archmage despawns in peaceful difficulty");
                } finally {
                    server.setDifficulty(previous, true);
                    troll.discard();
                    archmage.discard();
                }
                helper.succeed();
            });
        });
    }

    private static int countInStacks(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void zeroCrit(ServerPlayer player) {
        var critAttr = player.getAttribute(MagicAttributes.CRIT_CHANCE);
        if (critAttr != null) {
            critAttr.setBaseValue(0.0);
        }
    }

    private static void useEgg(GameTestHelper helper, ServerPlayer player, Item egg, BlockPos relGround) {
        BlockPos abs = helper.absolutePos(relGround);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(egg));
        InteractionResult result = player.getMainHandItem().useOn(new UseOnContext(
                player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
        helper.assertTrue(result.consumesAction(), "spawn egg used for " + egg);
    }

    private static void floor(GameTestHelper helper, int minX, int maxX, int y, int minZ, int maxZ, net.minecraft.world.level.block.Block block) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                helper.setBlock(new BlockPos(x, y, z), block);
            }
        }
    }

    private static void waitUntil(
            GameTestHelper helper, int remainingTicks, BooleanSupplier condition, String failureMessage, Runnable onReady) {
        if (condition.getAsBoolean()) {
            onReady.run();
            return;
        }
        if (remainingTicks <= 0) {
            helper.fail(failureMessage);
            return;
        }
        helper.runAfterDelay(1, () -> waitUntil(helper, remainingTicks - 1, condition, failureMessage, onReady));
    }
}
