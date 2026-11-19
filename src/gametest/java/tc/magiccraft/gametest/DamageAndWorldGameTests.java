package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.skeleton.Stray;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.StatModifier;

/** End-to-end tests for spell damage types, crit/heal rules, control split, and world protection. */
final class DamageAndWorldGameTests {
    private static final int FLIGHT_TICKS = 10;

    private DamageAndWorldGameTests() {
    }

    static void register() {
        registerDamageTests();
        registerControlSplitTests();
        registerWorldEditsTests();
    }

    private static void registerDamageTests() {
        TcMagicGameTests.test("damage/armor_mitigates_spell_damage_and_fire_ignores_blaze", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            player.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);

            Husk unarmored = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 0, 0.5));
            unarmored.setNoGravity(true);
            Husk armored = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 0, 2.5));
            armored.setNoGravity(true);
            armored.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            armored.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            armored.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            armored.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));

            Blaze blaze = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(3.5, 0, -2.5));
            blaze.setNoGravity(true);

            helper.runAfterDelay(1, () -> {
                helper.assertTrue(armored.getArmorValue() > unarmored.getArmorValue(), "iron armor attribute applied after tick");
                SpellDamage.hurt(player, player, unarmored, 8.0, MagicDamageTypes.SPELL, 0xFFFFFF);
                SpellDamage.hurt(player, player, armored, 8.0, MagicDamageTypes.SPELL, 0xFFFFFF);
                float unarmoredTaken = unarmored.getMaxHealth() - unarmored.getHealth();
                float armoredTaken = armored.getMaxHealth() - armored.getHealth();
                helper.assertTrue(unarmoredTaken > 0.0F, "unarmored husk took spell damage");
                helper.assertTrue(armoredTaken < unarmoredTaken, "full iron armor reduced spell damage: " + armoredTaken + " vs " + unarmoredTaken);

                SpellDamage.Result fireResult = SpellDamage.hurt(player, player, blaze, 10.0, MagicDamageTypes.SPELL_FIRE, 0xFF6B2B);
                helper.assertFalse(fireResult.applied(), "spell_fire does not harm fire-immune blaze");
                helper.assertValueEqual(blaze.getHealth(), blaze.getMaxHealth(), "blaze health unchanged");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("damage/kill_credits_caster_and_drops_xp", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            player.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 0, 0.5));
            zombie.setNoGravity(true);
            zombie.setHealth(2.0F);

            SpellDamage.Result result = SpellDamage.hurt(player, player, zombie, 10.0, MagicDamageTypes.SPELL_FIRE, 0xFF6B2B);
            helper.assertTrue(result.applied(), "fatal spell damage applied");
            helper.assertTrue(zombie.isDeadOrDying(), "zombie died");

            helper.runAfterDelay(25, () -> {
                List<ExperienceOrb> orbs = helper.getLevel().getEntitiesOfClass(
                        ExperienceOrb.class, helper.getBoundsWithPadding());
                helper.assertTrue(!orbs.isEmpty(), "player-credited kill dropped experience orbs");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("damage/aoe_never_hurts_caster_and_respects_shield", helper -> {
            ServerPlayer caster = CastingGameTests.caster(helper, WizardingSpells.PROTEGO);
            TestPlayers.makeVulnerable(caster);
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);

            ServerPlayer shielded = CastingGameTests.caster(helper, WizardingSpells.PROTEGO);
            shielded.snapTo(caster.getX() + 3.0, caster.getY(), caster.getZ());
            TestPlayers.makeVulnerable(shielded);
            SpellCasting.pressUse(shielded);

            SpellDamage.Result selfResult = SpellDamage.hurt(caster, caster, caster, 8.0, MagicDamageTypes.SPELL, 0xFFFFFF);
            helper.assertFalse(selfResult.applied(), "caster cannot hurt self");
            helper.assertValueEqual(caster.getHealth(), caster.getMaxHealth(), "caster health intact");

            SpellDamage.Result shieldResult = SpellDamage.hurt(caster, caster, shielded, 8.0, MagicDamageTypes.SPELL, 0xFFFFFF);
            helper.assertFalse(shieldResult.applied(), "Protego intercepted spell damage");
            helper.assertValueEqual(shielded.getHealth(), shielded.getMaxHealth(), "shielded player unharmed");
            helper.succeed();
        });

        TcMagicGameTests.test("damage/crit_multiplies_and_emits_sound_while_no_crit_does_not", helper -> {
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            Cow guaranteedCritTarget = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(3.5, 0, 0.5));
            guaranteedCritTarget.setNoGravity(true);
            Cow noCritTarget = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(3.5, 0, 2.5));
            noCritTarget.setNoGravity(true);

            AtomicBoolean critSoundHeard = new AtomicBoolean(false);
            Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
                if (event.getSound().value() == SoundEvents.PLAYER_ATTACK_CRIT) {
                    critSoundHeard.set(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(listener);
            try {
                caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(1.0);
                SpellDamage.Result critResult = SpellDamage.hurt(caster, caster, guaranteedCritTarget, 5.0, MagicDamageTypes.SPELL, 0xFFFFFF);
                helper.assertTrue(critResult.applied() && critResult.crit(), "guaranteed crit landed");
                helper.assertValueEqual(guaranteedCritTarget.getMaxHealth() - guaranteedCritTarget.getHealth(), 7.5F, "1.5x crit damage");
                helper.assertTrue(critSoundHeard.get(), "crit sound played");

                critSoundHeard.set(false);
                caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
                SpellDamage.Result normalResult = SpellDamage.hurt(caster, caster, noCritTarget, 5.0, MagicDamageTypes.SPELL, 0xFFFFFF);
                helper.assertTrue(normalResult.applied() && !normalResult.crit(), "zero crit chance never crits");
                helper.assertValueEqual(noCritTarget.getMaxHealth() - noCritTarget.getHealth(), 5.0F, "normal damage");
                helper.assertFalse(critSoundHeard.get(), "no crit sound on normal hit");
            } finally {
                NeoForge.EVENT_BUS.unregister(listener);
            }
            helper.succeed();
        });

        TcMagicGameTests.test("damage/heal_clamps_to_max_and_never_crits_even_with_pvp_off", TcMagicGameTests.Environment.PVP_OFF, helper -> {
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(1.0);

            ServerPlayer ally = TestPlayers.spawn(helper, 3.5, 0, 0.5);
            TestPlayers.makeVulnerable(ally);
            ally.setHealth(10.0F);

            // Hostile damage is blocked by PvP off.
            SpellDamage.Result hurt = SpellDamage.hurt(caster, caster, ally, 5.0, MagicDamageTypes.SPELL, 0xFFFFFF);
            helper.assertFalse(hurt.applied(), "damage blocked while PvP is off");
            helper.assertValueEqual(ally.getHealth(), 10.0F, "ally took no damage");

            // Healing still works while PvP is off and never crits.
            float firstHeal = SpellDamage.heal(caster, ally, 6.0);
            helper.assertValueEqual(firstHeal, 6.0F, "exact non-crit heal");
            helper.assertValueEqual(ally.getHealth(), 16.0F, "ally healed to 16");

            float cappedHeal = SpellDamage.heal(caster, ally, 10.0);
            helper.assertValueEqual(cappedHeal, ally.getMaxHealth() - 16.0F, "heal clamped at max health");
            helper.assertValueEqual(ally.getHealth(), ally.getMaxHealth(), "ally health at max");
            helper.succeed();
        });

        TcMagicGameTests.test("damage/element_affinity_and_visual_feedback", helper -> {
            for (int x = -1; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    helper.setBlock(new BlockPos(x, -1, z), Blocks.STONE);
                    helper.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
                }
            }
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            TestPlayers.holdWand(caster);
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);

            Stray fireStray = helper.spawnWithNoFreeWill(EntityType.STRAY, new Vec3(4.5, 0, -4.5));
            Stray iceStray = helper.spawnWithNoFreeWill(EntityType.STRAY, new Vec3(4.5, 0, -2.5));
            Stray neutralStray = helper.spawnWithNoFreeWill(EntityType.STRAY, new Vec3(4.5, 0, -0.5));
            Skeleton neutralSkeleton = helper.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(4.5, 0, 1.5));
            Stray talentFireStray = helper.spawnWithNoFreeWill(EntityType.STRAY, new Vec3(4.5, 0, 3.5));
            Stray critFireStray = helper.spawnWithNoFreeWill(EntityType.STRAY, new Vec3(4.5, 0, 5.5));
            Blaze blaze = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(2.5, 0, 5.5));
            for (var mob : List.of(fireStray, iceStray, neutralStray, neutralSkeleton, talentFireStray, critFireStray, blaze)) {
                mob.setNoGravity(true);
            }

            List<SpellVisualPayload.Kind> visuals = new ArrayList<>();
            SpellVisualPayload.setBroadcastObserverForTest(payload -> visuals.add(payload.kind()));
            Map<Identifier, SpellTalents> originalTalents = SpellTalentsManager.all();
            try {
                SpellDamage.Result weakResult = SpellDamage.hurt(
                        caster, caster, fireStray, 8.0, MagicDamageTypes.SPELL_FIRE, 0xFF6B2B,
                        SpellDamage.Options.DEFAULT, Set.of(SpellTags.COMBAT, SpellTags.FIRE));
                helper.assertValueEqual(weakResult.affinity(), SpellDamage.Affinity.WEAK, "stray weak to fire");
                helper.assertTrue(Math.abs((fireStray.getMaxHealth() - fireStray.getHealth()) - 12.0F) < 0.01F, "fire deals 1.5x (12)");

                SpellDamage.Result resistResult = SpellDamage.hurt(
                        caster, caster, iceStray, 7.0, MagicDamageTypes.SPELL, 0x8BE9FF,
                        SpellDamage.Options.DEFAULT, Set.of(SpellTags.COMBAT, SpellTags.ICE));
                helper.assertValueEqual(resistResult.affinity(), SpellDamage.Affinity.RESISTED, "stray resists ice");
                helper.assertTrue(Math.abs((iceStray.getMaxHealth() - iceStray.getHealth()) - 3.5F) < 0.01F, "ice deals 0.5x (3.5)");

                helper.assertTrue(visuals.contains(SpellVisualPayload.Kind.WEAK_HIT), "weak hit visual broadcast");
                helper.assertTrue(visuals.contains(SpellVisualPayload.Kind.RESIST_HIT), "resist hit visual broadcast");

                SpellDamage.Result iceBlaze = SpellDamage.hurt(
                        caster, caster, blaze, 6.0, MagicDamageTypes.SPELL, 0x8BE9FF,
                        SpellDamage.Options.DEFAULT, Set.of(SpellTags.COMBAT, SpellTags.ICE));
                helper.assertValueEqual(iceBlaze.affinity(), SpellDamage.Affinity.WEAK, "blaze weak to ice in default list");
                helper.assertTrue(Math.abs((blaze.getMaxHealth() - blaze.getHealth()) - 9.0F) < 0.01F, "blaze takes 1.5x ice damage");

                // Non-elemental Diffindo deals equal damage to Stray and Skeleton
                tc.magiccraft.core.player.MagicData.update(caster, data -> data.withLearned(WizardingSpells.DIFFINDO));
                double diffindoBase = MagicCore.SPELL_CONFIG.values(WizardingSpells.DIFFINDO, WizardingSpells.get(WizardingSpells.DIFFINDO)).power();
                caster.lookAt(EntityAnchorArgument.Anchor.EYES, neutralStray.getBoundingBox().getCenter());
                SpellCasting.cast(caster, WizardingSpells.DIFFINDO);
                SpellCasting.resetCooldown(caster, WizardingSpells.DIFFINDO);
                caster.lookAt(EntityAnchorArgument.Anchor.EYES, neutralSkeleton.getBoundingBox().getCenter());
                SpellCasting.cast(caster, WizardingSpells.DIFFINDO);
                float strayNeutralTaken = neutralStray.getMaxHealth() - neutralStray.getHealth();
                float skeletonNeutralTaken = neutralSkeleton.getMaxHealth() - neutralSkeleton.getHealth();
                helper.assertTrue(Math.abs(strayNeutralTaken - skeletonNeutralTaken) < 0.01F, "non-elemental damage identical");

                // Talent-added Fire tag on Diffindo triggers 1.5x against Stray
                List<SpellTalents.Level> fireDiffindoLevels = new ArrayList<>(originalTalents.get(WizardingSpells.DIFFINDO).levels());
                fireDiffindoLevels.set(0, new SpellTalents.Level(List.of(
                        new SpellTalents.Option("fire_edge", List.of(StatModifier.add(SpellStat.RANGE, 1.0)), Optional.empty(), List.of(SpellTags.FIRE)),
                        new SpellTalents.Option("plain_edge", List.of(StatModifier.add(SpellStat.RANGE, 1.0)), Optional.empty(), List.of()))));
                Map<Identifier, SpellTalents> updated = new LinkedHashMap<>(originalTalents);
                updated.put(WizardingSpells.DIFFINDO, new SpellTalents(fireDiffindoLevels));
                SpellTalentsManager.setAll(updated);
                TalentProgress.setLevel(caster, 5, updated);
                helper.assertTrue(TalentProgress.unlock(caster, WizardingSpells.DIFFINDO, 1, "fire_edge", updated), "unlock fire_edge");
                SpellCasting.resetCooldown(caster, WizardingSpells.DIFFINDO);
                caster.lookAt(EntityAnchorArgument.Anchor.EYES, talentFireStray.getBoundingBox().getCenter());
                SpellCasting.cast(caster, WizardingSpells.DIFFINDO);
                float strayFireTaken = talentFireStray.getMaxHealth() - talentFireStray.getHealth();
                helper.assertTrue(Math.abs(strayFireTaken - diffindoBase * 1.5) < 0.01, "talent-added fire tag dealt 1.5x: " + strayFireTaken);

                caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(1.0);
                SpellDamage.Result critWeak = SpellDamage.hurt(
                        caster, caster, critFireStray, 8.0, MagicDamageTypes.SPELL_FIRE, 0xFF6B2B,
                        SpellDamage.Options.DEFAULT, Set.of(SpellTags.COMBAT, SpellTags.FIRE));
                helper.assertTrue(critWeak.crit() && critWeak.affinity() == SpellDamage.Affinity.WEAK, "crit stacks with weakness");
                helper.assertTrue(Math.abs((critFireStray.getMaxHealth() - critFireStray.getHealth()) - 18.0F) < 0.01F, "8 * 1.5 * 1.5 = 18");
            } finally {
                SpellVisualPayload.setBroadcastObserverForTest(null);
                SpellTalentsManager.setAll(originalTalents);
            }
            helper.succeed();
        });
    }

    private static void registerControlSplitTests() {
        TcMagicGameTests.test("control/immune_entities_take_damage_without_control", helper -> {
            helper.assertTrue(EntityType.WITHER.builtInRegistryHolder().is(tc.magiccraft.core.MagicTags.CONTROL_IMMUNE), "wither is control immune");
            WitherBoss wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(4.5, 0, -4.5));
            wither.setNoAi(true);
            Armadillo armadillo = helper.spawnWithNoFreeWill(EntityType.ARMADILLO, new Vec3(4.5, 0.5, 0.5));
            Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0.5, 4.5));

            for (net.minecraft.world.entity.LivingEntity target : List.of(wither, armadillo, cow)) {
                target.setNoGravity(true);
                ServerPlayer player = CastingGameTests.caster(helper, TestSpells.FROST_CONTROL_BOLT);
                player.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
                player.snapTo(player.getX(), player.getY(), target.getZ());
                player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
                SpellCasting.cast(player, TestSpells.FROST_CONTROL_BOLT);
            }

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(wither.getHealth() < wither.getMaxHealth(), "wither still took spell damage");
                helper.assertFalse(wither.hasEffect(MobEffects.SLOWNESS), "wither was not slowed");
                helper.assertTrue(armadillo.getHealth() < armadillo.getMaxHealth(), "armadillo still took spell damage");
                helper.assertFalse(armadillo.hasEffect(MobEffects.SLOWNESS), "armadillo was not slowed");
                helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "cow took spell damage");
                helper.assertTrue(cow.hasEffect(MobEffects.SLOWNESS), "cow was slowed");
                wither.discard();
                helper.succeed();
            });
        });
    }

    private static void registerWorldEditsTests() {
        TcMagicGameTests.test("worldedits/adventure_mode_blocks_breaking_and_placing", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            player.setGameMode(GameType.ADVENTURE);
            BlockPos stonePos = helper.absolutePos(new BlockPos(2, 0, 0));
            BlockPos airPos = helper.absolutePos(new BlockPos(2, 1, 0));
            helper.getLevel().setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(airPos, Blocks.AIR.defaultBlockState());

            helper.assertFalse(WorldEdits.breakBlock(player, stonePos), "adventure player cannot break stone");
            helper.assertTrue(helper.getLevel().getBlockState(stonePos).is(Blocks.STONE), "stone remains intact");
            helper.assertFalse(WorldEdits.placeBlock(player, airPos, Blocks.WATER.defaultBlockState()), "adventure player cannot place water");
            helper.assertTrue(helper.getLevel().getBlockState(airPos).isAir(), "air remains air");
            helper.succeed();
        });

        TcMagicGameTests.test("worldedits/may_interact_protection_blocks_placing_and_breaking", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            ServerLevel level = helper.getLevel();
            BlockPos stonePos = helper.absolutePos(new BlockPos(2, 0, 0));
            BlockPos airPos = helper.absolutePos(new BlockPos(2, 1, 0));
            level.setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(airPos, Blocks.AIR.defaultBlockState());

            WorldBorder border = level.getWorldBorder();
            double oldCenterX = border.getCenterX();
            double oldCenterZ = border.getCenterZ();
            double oldSize = border.getSize();
            try {
                // Shift world border away so ServerLevel#mayInteract rejects modifications at these coordinates.
                border.setCenter(stonePos.getX() + 1000.0, stonePos.getZ() + 1000.0);
                border.setSize(16.0);
                helper.assertFalse(player.mayInteract(level, airPos), "mayInteract is false outside protected bounds");
                helper.assertFalse(WorldEdits.placeBlock(player, airPos, Blocks.WATER.defaultBlockState()), "place blocked by mayInteract");
                helper.assertTrue(level.getBlockState(airPos).isAir(), "no water placed");
                helper.assertFalse(WorldEdits.breakBlock(player, stonePos), "break blocked by mayInteract");
                helper.assertTrue(level.getBlockState(stonePos).is(Blocks.STONE), "stone untouched");
            } finally {
                border.setCenter(oldCenterX, oldCenterZ);
                border.setSize(oldSize);
            }
            helper.succeed();
        });

        TcMagicGameTests.test("worldedits/cancelled_events_leave_blocks_untouched", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            ServerLevel level = helper.getLevel();
            BlockPos stonePos = helper.absolutePos(new BlockPos(2, 0, 0));
            BlockPos airPos = helper.absolutePos(new BlockPos(2, 1, 0));
            level.setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(airPos, Blocks.AIR.defaultBlockState());

            AtomicBoolean sawBreak = new AtomicBoolean(false);
            AtomicBoolean sawWaterPlace = new AtomicBoolean(false);
            Consumer<BreakBlockEvent> breakListener = event -> {
                if (event.getPos().equals(stonePos)) {
                    sawBreak.set(true);
                    event.setCanceled(true);
                }
            };
            Consumer<BlockEvent.EntityPlaceEvent> placeListener = event -> {
                if (event.getPos().equals(airPos)) {
                    sawWaterPlace.set(event.getPlacedBlock().is(Blocks.WATER));
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(breakListener);
            NeoForge.EVENT_BUS.addListener(placeListener);
            try {
                helper.assertFalse(WorldEdits.breakBlock(player, stonePos), "cancelled break returns false");
                helper.assertTrue(sawBreak.get(), "BreakBlockEvent was posted");
                helper.assertTrue(level.getBlockState(stonePos).is(Blocks.STONE), "stone remained after cancellation");

                helper.assertFalse(WorldEdits.placeBlock(player, airPos, Blocks.WATER.defaultBlockState()), "cancelled place returns false");
                helper.assertTrue(sawWaterPlace.get(), "EntityPlaceEvent saw water state");
                helper.assertTrue(level.getBlockState(airPos).isAir(), "air remained after cancellation");
            } finally {
                NeoForge.EVENT_BUS.unregister(breakListener);
                NeoForge.EVENT_BUS.unregister(placeListener);
            }
            helper.succeed();
        });

        TcMagicGameTests.test("worldedits/virtual_pickaxe_drops_respect_tier_and_silk_touch", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            ServerLevel level = helper.getLevel();
            BlockPos stonePos = helper.absolutePos(new BlockPos(2, 0, 0));
            BlockPos lowOrePos = helper.absolutePos(new BlockPos(3, 0, 0));
            BlockPos ironOrePos = helper.absolutePos(new BlockPos(4, 0, 0));

            level.setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(lowOrePos, Blocks.DIAMOND_ORE.defaultBlockState());
            level.setBlockAndUpdate(ironOrePos, Blocks.DIAMOND_ORE.defaultBlockState());

            helper.assertTrue(WorldEdits.breakBlock(player, stonePos, WorldEdits.virtualPickaxe(level, 1, 0, true)), "silk touch stone");
            helper.assertTrue(WorldEdits.breakBlock(player, lowOrePos, WorldEdits.virtualPickaxe(level, 1, 0, false)), "stone pickaxe breaks ore");
            helper.assertTrue(WorldEdits.breakBlock(player, ironOrePos, WorldEdits.virtualPickaxe(level, 2, 0, false)), "iron pickaxe mines ore");

            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, helper.getBoundsWithPadding());
            helper.assertValueEqual(
                    drops.stream().filter(drop -> drop.getItem().is(Items.STONE)).count(),
                    1L,
                    "silk touch dropped stone");
            helper.assertValueEqual(
                    drops.stream().filter(drop -> drop.getItem().is(Items.DIAMOND)).count(),
                    1L,
                    "only tier 2 iron pickaxe dropped diamond");
            helper.succeed();
        });
    }
}
