package tc.magiccraft.gametest;

import java.util.List;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.FollowingLight;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSelection;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;

/** End-to-end tests for every key node and talent perk of the six initial wizarding spells. */
final class WizardingTalentGameTests {
    private static final int FLIGHT_TICKS = 10;

    private WizardingTalentGameTests() {
    }

    static void register() {
        registerLumosTalents();
        registerLevitationTalents();
        registerExpelliarmusTalents();
        registerStupefyTalents();
        registerProtegoTalents();
        registerAccioTalents();
        registerDefodioTalents();
    }

    private static void registerLumosTalents() {
        TcMagicGameTests.test("talent_lumos/sunfire_burns_undead_and_adds_tags", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.LUMOS,
                    "duration_1", "duration_2", "sunfire");
            helper.assertTrue(TalentProgress.effectiveTags(caster, WizardingSpells.LUMOS).containsAll(
                    List.of(SpellTags.UTILITY, SpellTags.LIGHT, SpellTags.COMBAT, SpellTags.FIRE)), "sunfire adds combat & fire tags");
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 0, 0.5));
            zombie.setNoGravity(true);

            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.LUMOS), CastResult.SUCCESS, "cast lumos");
            helper.assertTrue(zombie.getRemainingFireTicks() > 0, "undead inside lumos radius catches fire");
            SpellCasting.cast(caster, WizardingSpells.LUMOS);
            helper.succeed();
        });

        TcMagicGameTests.test("talent_lumos/night_eye_applies_and_clears_on_end", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.LUMOS,
                    "duration_1", "duration_2", "night_eye");

            SpellCasting.cast(caster, WizardingSpells.LUMOS);
            helper.assertTrue(caster.hasEffect(MobEffects.NIGHT_VISION), "night vision granted");
            SpellCasting.cast(caster, WizardingSpells.LUMOS);
            helper.assertFalse(caster.hasEffect(MobEffects.NIGHT_VISION), "night vision removed on end");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_lumos/blinding_flash_triggers_on_manual_off", helper -> {
            floor(helper);
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.LUMOS,
                    "duration_1", "duration_2", "night_eye", "duration_4", "duration_5", "blinding_flash");
            Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(3.5, 0, 0.5));
            zombie.setTarget(caster);

            SpellCasting.cast(caster, WizardingSpells.LUMOS);
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.LUMOS), CastResult.ENDED, "manual off");

            helper.assertTrue(zombie.hasEffect(MobEffects.BLINDNESS), "hostile blinded on manual toggle off");
            helper.assertTrue(zombie.getTarget() == null, "hostile lost target on manual toggle off");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_lumos/beacon_light_leaves_fixed_light_capped_at_three", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.LUMOS,
                    "duration_1", "duration_2", "night_eye", "duration_4", "duration_5", "beacon_light");
            for (int step = 0; step < 4; step++) {
                caster.snapTo(helper.absoluteVec(new Vec3(0.5 + step * 2.0, 0, 0.5)));
                MagicData.update(caster, data -> data.withCooldown(WizardingSpells.LUMOS, 0L, 0L));
                SpellCasting.cast(caster, WizardingSpells.LUMOS);
                SpellCasting.cast(caster, WizardingSpells.LUMOS);
            }
            helper.assertValueEqual(FollowingLight.beaconCount(caster), FollowingLight.MAX_BEACONS, "beacon cap is 3");
            BlockPos firstHead = BlockPos.containing(helper.absoluteVec(new Vec3(0.5, 0, 0.5)).add(0, caster.getEyeHeight(), 0));
            BlockPos fourthHead = BlockPos.containing(helper.absoluteVec(new Vec3(6.5, 0, 0.5)).add(0, caster.getEyeHeight(), 0));
            helper.assertTrue(helper.getLevel().getBlockState(firstHead).isAir(), "oldest beacon removed when exceeding 3");
            helper.assertTrue(helper.getLevel().getBlockState(fourthHead).is(Blocks.LIGHT), "newest beacon kept");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_lumos/eternal_day_never_expires_from_duration", helper -> {
            ServerPlayer eternalCaster = talentedCaster(helper, WizardingSpells.LUMOS,
                    "move_speed", "duration_2", "night_eye", "haste", "duration_5", "beacon_light",
                    "blind_immune", "duration_8", "radius_9", "eternal_day");
            ServerPlayer normalCaster = caster(helper, WizardingSpells.LUMOS);
            var durationCfg = MagicCore.SPELL_CONFIG.entry(WizardingSpells.LUMOS).stats().get(SpellStat.DURATION);
            double previous = durationCfg.get();
            durationCfg.set(0.25);
            try {
                SpellCasting.cast(normalCaster, WizardingSpells.LUMOS);
                durationCfg.set(0.25);
                SpellCasting.cast(eternalCaster, WizardingSpells.LUMOS);
            } finally {
                durationCfg.set(previous);
            }

            helper.runAfterDelay(8, () -> {
                helper.assertFalse(SpellCasting.isActive(normalCaster, WizardingSpells.LUMOS), "normal lumos expired after 5 ticks");
                helper.assertTrue(SpellCasting.isActive(eternalCaster, WizardingSpells.LUMOS), "eternal day stays active past duration");
                SpellCasting.cast(eternalCaster, WizardingSpells.LUMOS);
                helper.assertFalse(SpellCasting.isActive(eternalCaster, WizardingSpells.LUMOS), "manual toggle still ends eternal day");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_lumos/sacred_radiance_and_aura_share_and_blind_immune", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.LUMOS,
                    "move_speed", "duration_2", "night_eye", "haste", "duration_5", "beacon_light",
                    "blind_immune", "duration_8", "aura_share", "sacred_radiance");
            ServerPlayer ally = TestPlayers.spawn(helper, 3.5, 0, 0.5);
            TestPlayers.makeVulnerable(caster);
            caster.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.1);
            ally.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.1);

            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 0, 0.5));
            zombie.setNoGravity(true);

            SpellCasting.cast(caster, WizardingSpells.LUMOS);
            helper.assertTrue(caster.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.105, "move_speed applied to caster");
            helper.assertTrue(caster.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) > 1.1, "haste applied to caster");
            helper.assertTrue(ally.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.105, "aura_share granted speed to ally");
            helper.assertTrue(ally.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) > 1.1, "aura_share granted haste to ally");
            helper.assertFalse(ally.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100)), "ally immune to blindness");

            caster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 10.0F);
            helper.assertTrue(Math.abs((caster.getMaxHealth() - caster.getHealth()) - 8.0F) < 0.05F,
                    "sacred radiance reduced hostile damage by 20%");

            SpellCasting.cast(caster, WizardingSpells.LUMOS);
            helper.assertTrue(Math.abs(ally.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.1) < 1.0E-4, "ally speed removed on end");
            helper.succeed();
        });
    }

    private static void registerLevitationTalents() {
        TcMagicGameTests.test("talent_levitation/heavy_fall_doubles_fall_damage", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.WINGARDIUM_LEVIOSA,
                    "duration_1", "range_2", "heavy_fall");
            Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 0.5));
            cow.setNoGravity(true);
            aimAt(caster, cow);

            SpellCasting.pressUse(caster);
            SpellCasting.releaseUse(caster);

            cow.causeFallDamage(6.0, 1.0F, cow.damageSources().fall());
            helper.assertValueEqual(cow.getMaxHealth() - cow.getHealth(), 6.0F, "heavy fall doubled 3 -> 6 fall damage");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_levitation/soft_landing_prevents_fall_damage", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.WINGARDIUM_LEVIOSA,
                    "duration_1", "range_2", "soft_landing");
            Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 0.5));
            cow.setNoGravity(true);
            aimAt(caster, cow);

            SpellCasting.pressUse(caster);
            SpellCasting.releaseUse(caster);

            cow.causeFallDamage(12.0, 1.0F, cow.damageSources().fall());
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "soft landing negated fall damage");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_levitation/fling_launches_target_on_release", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.WINGARDIUM_LEVIOSA,
                    "duration_1", "range_2", "soft_landing", "duration_4", "cooldown_5", "fling");
            Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 0, 0.5));
            pig.setNoGravity(true);
            aimAt(caster, pig);

            SpellCasting.pressUse(caster);
            SpellCasting.releaseUse(caster);

            helper.assertTrue(pig.getDeltaMovement().x > 1.0, "fling propelled pig along caster look: " + pig.getDeltaMovement());
            helper.succeed();
        });

        TcMagicGameTests.test("talent_levitation/tether_lifts_two_extra_nearby_creatures", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.WINGARDIUM_LEVIOSA,
                    "duration_1", "range_2", "soft_landing", "duration_4", "cooldown_5", "tether");
            Pig primary = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(5.5, 0, 0.5));
            Pig near1 = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(5.5, 0, 2.0));
            Pig near2 = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(5.5, 0, -1.0));
            Pig near3 = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(6.5, 0, 1.5));
            aimAt(caster, primary);

            SpellCasting.pressUse(caster);
            long floatingCount = List.of(primary, near1, near2, near3).stream().filter(Entity::isNoGravity).count();
            helper.assertValueEqual(floatingCount, 3L, "primary + up to 2 extra creatures lifted");
            SpellCasting.releaseUse(caster);
            helper.succeed();
        });

        TcMagicGameTests.test("talent_levitation/meteor_slam_damages_landing_area", 140, helper -> {
            floor(helper);
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.WINGARDIUM_LEVIOSA,
                    "duration_1", "range_2", "soft_landing", "duration_4", "cooldown_5", "tether",
                    "range_7", "drag_speed_8", "cooldown_9", "meteor_slam");
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            Pig lifted = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(5.5, 0, 0.5));
            Zombie bystander = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 0, 2.0));
            aimAt(caster, lifted);

            SpellCasting.pressUse(caster);
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(5.5, 7.0, 0.5)));
            helper.runAfterDelay(25, () -> {
                SpellCasting.releaseUse(caster);
                helper.succeedWhen(() -> helper.assertTrue(bystander.getHealth() < bystander.getMaxHealth(),
                        "bystander took meteor slam AoE damage: " + bystander.getHealth()));
            });
        });

        TcMagicGameTests.test("talent_levitation/self_flight_lifts_caster_when_no_target", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.WINGARDIUM_LEVIOSA,
                    "duration_1", "range_2", "soft_landing", "duration_4", "cooldown_5", "tether",
                    "range_7", "drag_speed_8", "cooldown_9", "self_flight");

            helper.assertValueEqual(SpellCasting.pressUse(caster), CastResult.SUCCESS, "self flight starts");
            helper.assertTrue(caster.getAbilities().mayfly && caster.getAbilities().flying, "caster is in flight");
            SpellCasting.releaseUse(caster);
            helper.assertFalse(caster.getAbilities().mayfly, "mayfly restored on release");
            helper.succeed();
        });
    }

    private static void registerExpelliarmusTalents() {
        TcMagicGameTests.test("talent_expelliarmus/snatch_pulls_disarmed_item_to_caster", helper -> {
            floor(helper);
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.EXPELLIARMUS,
                    "cooldown_1", "power_2", "snatch");
            Skeleton skeleton = floating(helper, EntityType.SKELETON, 8.0);
            skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            aimAt(caster, skeleton);

            SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS);
            helper.succeedWhen(() -> {
                List<ItemEntity> near = helper.getLevel().getEntitiesOfClass(ItemEntity.class, caster.getBoundingBox().inflate(2.0));
                helper.assertTrue(!near.isEmpty(), "disarmed bow flew to caster");
            });
        });

        TcMagicGameTests.test("talent_expelliarmus/press_advantage_doubles_damage_and_knocks_empty_handed", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.EXPELLIARMUS,
                    "cooldown_1", "power_2", "press_advantage");
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            Skeleton emptyHanded = floating(helper, EntityType.SKELETON, 4.0);
            aimAt(caster, emptyHanded);

            SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS);
            helper.assertValueEqual(emptyHanded.getMaxHealth() - emptyHanded.getHealth(), 12.0F, "press advantage dealt 2x (12) damage on empty-handed");
            helper.assertTrue(emptyHanded.getDeltaMovement().x > 0.3, "press advantage knocked back empty-handed target");

            Armadillo immune = floating(helper, EntityType.ARMADILLO, 4.0);
            immune.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            MagicData.update(caster, data -> data.withCooldown(WizardingSpells.EXPELLIARMUS, 0L, 0L));
            aimAt(caster, immune);
            SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS);
            helper.assertFalse(immune.getMainHandItem().isEmpty(), "immune target was not disarmed");
            helper.assertValueEqual(immune.getMaxHealth() - immune.getHealth(), 6.0F, "armed immune target took base 6 damage");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_expelliarmus/strip_gear_removes_offhand_and_helmet", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.EXPELLIARMUS,
                    "cooldown_1", "power_2", "snatch", "range_4", "power_5", "strip_gear");
            Zombie zombie = floating(helper, EntityType.ZOMBIE, 4.0);
            zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            zombie.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            aimAt(caster, zombie);

            SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS);
            helper.assertTrue(zombie.getMainHandItem().isEmpty(), "mainhand stripped");
            helper.assertTrue(zombie.getOffhandItem().isEmpty(), "offhand stripped");
            helper.assertTrue(zombie.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "helmet stripped");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_expelliarmus/disarm_impact_damages_and_stuns_when_item_knocked", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.EXPELLIARMUS,
                    "cooldown_1", "power_2", "snatch", "range_4", "power_5", "disarm_impact");
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            Skeleton armed = floating(helper, EntityType.SKELETON, 4.0);
            armed.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            aimAt(caster, armed);

            SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS);
            helper.assertValueEqual(armed.getMaxHealth() - armed.getHealth(), 13.5F, "base 7.5 + disarm impact 6 = 13.5 damage");
            helper.assertTrue(armed.hasEffect(MagicEffects.STUNNED), "disarm impact stunned target");
            armed.discard();

            Skeleton unarmed = floating(helper, EntityType.SKELETON, 4.0);
            unarmed.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            MagicData.update(caster, data -> data.withCooldown(WizardingSpells.EXPELLIARMUS, 0L, 0L));
            aimAt(caster, unarmed);
            SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS);
            helper.assertValueEqual(unarmed.getMaxHealth() - unarmed.getHealth(), 7.5F, "empty-handed target takes only base 7.5 without disarm impact");
            helper.assertFalse(unarmed.hasEffect(MagicEffects.STUNNED), "empty-handed target not stunned by disarm impact");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_expelliarmus/chain_disarm_and_momentum_refund_and_weaken", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.EXPELLIARMUS,
                    "cooldown_1", "power_2", "snatch", "range_4", "power_5", "strip_gear",
                    "cooldown_7", "range_8", "momentum_refund", "chain_disarm");
            Skeleton s1 = helper.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(4.5, 0, 0.5));
            Skeleton s2 = helper.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(4.5, 0, 3.0));
            Skeleton s3 = helper.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(4.5, 0, 5.5));
            for (Skeleton s : List.of(s1, s2, s3)) {
                s.setNoGravity(true);
                s.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            }
            aimAt(caster, s1);

            SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS);
            helper.assertTrue(s1.getMainHandItem().isEmpty(), "primary disarmed");
            helper.assertTrue(s2.getMainHandItem().isEmpty(), "second chain target disarmed");
            helper.assertTrue(s3.getMainHandItem().isEmpty(), "third chain target disarmed");
            long expectedCd = CastingGameTests.cooldown(caster, WizardingSpells.EXPELLIARMUS);
            helper.assertTrue(expectedCd > 0 && expectedCd < 80L, "30% cooldown refunded: " + expectedCd);

            ServerPlayer weakCaster = talentedCaster(helper, WizardingSpells.EXPELLIARMUS,
                    "cooldown_1", "power_2", "snatch", "range_4", "power_5", "strip_gear",
                    "cooldown_7", "range_8", "weaken_target", "chain_disarm");
            TestPlayers.makeVulnerable(weakCaster);
            Zombie zombie = floating(helper, EntityType.ZOMBIE, 4.0);
            zombie.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_SWORD));
            aimAt(weakCaster, zombie);
            SpellCasting.cast(weakCaster, WizardingSpells.EXPELLIARMUS);
            weakCaster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 10.0F);
            helper.assertTrue(Math.abs((weakCaster.getMaxHealth() - weakCaster.getHealth()) - 7.0F) < 0.05F,
                    "weakened target deals 30% less damage");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_expelliarmus/counter_spell_stuns_and_resets_cooldown", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.EXPELLIARMUS,
                    "cooldown_1", "power_2", "snatch", "range_4", "power_5", "strip_gear",
                    "cooldown_7", "range_8", "weaken_target", "counter_spell");
            ServerPlayer target = TestPlayers.spawn(helper, 4.5, 0, 0.5);
            target.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
            target.startUsingItem(InteractionHand.MAIN_HAND);
            aimAt(caster, target);

            SpellCasting.cast(caster, WizardingSpells.EXPELLIARMUS);
            helper.assertTrue(target.hasEffect(MagicEffects.STUNNED), "blocking target stunned by counterspell");
            helper.assertValueEqual(CastingGameTests.cooldown(caster, WizardingSpells.EXPELLIARMUS), 0L, "counterspell resets cooldown");
            helper.succeed();
        });
    }

    private static void registerStupefyTalents() {
        TcMagicGameTests.test("talent_stupefy/aftershock_deals_bonus_damage_on_stun_end", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.STUPEFY,
                    "duration_1", "speed_2", "aftershock");
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 0.5));
            golem.setNoGravity(true);
            aimAt(caster, golem);

            SpellCasting.cast(caster, WizardingSpells.STUPEFY);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 4.0F, "initial hit dealt 4 damage");
                helper.assertTrue(golem.hasEffect(MagicEffects.STUNNED), "golem stunned");
                golem.removeEffect(MagicEffects.STUNNED);
                helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 10.0F, "aftershock dealt 1.5x (6) damage on stun release (4 + 6 = 10)");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_stupefy/deep_slumber_extends_stun_and_wakes_on_damage", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.STUPEFY,
                    "duration_1", "speed_2", "deep_slumber");
            Cow cow = floating(helper, EntityType.COW, 4.0);
            aimAt(caster, cow);

            SpellCasting.cast(caster, WizardingSpells.STUPEFY);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                int duration = cow.getEffect(MagicEffects.STUNNED).getDuration();
                helper.assertTrue(duration >= 90, "deep slumber +50% duration (3.5s * 1.5 = 105t): " + duration);
                cow.invulnerableTime = 0;
                cow.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(caster), 2.0F);
                helper.assertFalse(cow.hasEffect(MagicEffects.STUNNED), "woke immediately on damage");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_stupefy/splash_stun_and_expose_work", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.STUPEFY,
                    "duration_1", "speed_2", "aftershock", "cooldown_4", "duration_5", "splash_stun");
            Zombie main = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 0, 0.5));
            Zombie near = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 0, 2.5));
            main.setNoGravity(true);
            near.setNoGravity(true);
            aimAt(caster, main);
            SpellCasting.cast(caster, WizardingSpells.STUPEFY);

            ServerPlayer exposeCaster = talentedCaster(helper, WizardingSpells.STUPEFY,
                    "duration_1", "speed_2", "deep_slumber", "cooldown_4", "duration_5", "expose");
            exposeCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            Creeper exposed = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, -4.5));
            exposed.setNoGravity(true);
            aimAt(exposeCaster, exposed);
            SpellCasting.cast(exposeCaster, WizardingSpells.STUPEFY);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(near.hasEffect(MagicEffects.STUNNED), "splash stunned nearby zombie");
                float before = exposed.getHealth();
                exposed.invulnerableTime = 0;
                exposed.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 8.0F);
                helper.assertValueEqual(before - exposed.getHealth(), 10.0F, "exposed target takes +25% damage (8 -> 10)");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_stupefy/piercing_bolt_hits_three_targets", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.STUPEFY,
                    "duration_1", "speed_2", "aftershock", "cooldown_4", "duration_5", "expose",
                    "duration_7", "power_8", "speed_9", "piercing_bolt");
            Zombie z1 = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 0, 0.5));
            Zombie z2 = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(6.5, 0, 0.5));
            Zombie z3 = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(9.5, 0, 0.5));
            for (Zombie z : List.of(z1, z2, z3)) {
                z.setNoGravity(true);
            }
            aimAt(caster, z2);

            SpellCasting.cast(caster, WizardingSpells.STUPEFY);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(z1.hasEffect(MagicEffects.STUNNED), "pierced z1");
                helper.assertTrue(z2.hasEffect(MagicEffects.STUNNED), "pierced z2");
                helper.assertTrue(z3.hasEffect(MagicEffects.STUNNED), "pierced z3");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_stupefy/stiffness_applies_slow_and_blocks_jump_on_release", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.STUPEFY,
                    "duration_1", "speed_2", "aftershock", "cooldown_4", "duration_5", "expose",
                    "duration_7", "power_8", "speed_9", "stiffness");
            Creeper target = floating(helper, EntityType.CREEPER, 4.0);
            aimAt(caster, target);

            SpellCasting.cast(caster, WizardingSpells.STUPEFY);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(target.hasEffect(MagicEffects.STUNNED), "target stunned");
                target.removeEffect(MagicEffects.STUNNED);
                helper.assertTrue(target.isAlive(), "target survived aftershock to receive stiffness");
                helper.assertTrue(target.hasEffect(MobEffects.SLOWNESS), "slowness applied after stun ends");
                helper.assertTrue(target.hasEffect(MagicEffects.STIFFNESS), "stiffness effect applied");
                helper.assertValueEqual(target.getAttributeValue(Attributes.JUMP_STRENGTH), 0.0, "cannot jump while stiff");
                helper.succeed();
            });
        });
    }

    private static void registerProtegoTalents() {
        TcMagicGameTests.test("talent_protego/reflect_rebounds_bolt_to_caster", helper -> {
            ServerPlayer defender = talentedCaster(helper, WizardingSpells.PROTEGO,
                    "duration_1", "duration_2", "reflect");
            defender.snapTo(defender.getX() + 4.0, defender.getY(), defender.getZ());
            ServerPlayer attacker = caster(helper, WizardingSpells.STUPEFY);
            aimAt(attacker, defender);

            SpellCasting.pressUse(defender);
            SpellCasting.cast(attacker, WizardingSpells.STUPEFY);

            helper.runAfterDelay(15, () -> {
                helper.assertFalse(defender.hasEffect(MagicEffects.STUNNED), "defender unaffected");
                helper.assertTrue(attacker.hasEffect(MagicEffects.STUNNED), "reflected bolt stunned attacker");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_protego/bulwark_and_ward_speed_work", helper -> {
            ServerPlayer defender = talentedCaster(helper, WizardingSpells.PROTEGO,
                    "duration_1", "duration_2", "bulwark", "ward_speed");
            TestPlayers.makeVulnerable(defender);
            defender.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.1);
            ServerPlayer attacker = TestPlayers.spawn(helper, 1.5, 0, 0.5);

            SpellCasting.pressUse(defender);
            helper.assertTrue(defender.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.11, "ward_speed raised speed");
            defender.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(attacker), 10.0F);
            helper.assertTrue(Math.abs((defender.getMaxHealth() - defender.getHealth()) - 2.0F) < 0.05F,
                    "bulwark reduced melee damage by 80%");
            defender.setHealth(defender.getMaxHealth());
            defender.invulnerableTime = 0;
            defender.hurtServer(helper.getLevel(), helper.getLevel().damageSources().explosion(null, null), 10.0F);
            helper.assertTrue(Math.abs((defender.getMaxHealth() - defender.getHealth()) - 2.0F) < 0.05F,
                    "bulwark reduced explosion damage by 80%");
            SpellCasting.releaseUse(defender);
            helper.assertTrue(Math.abs(defender.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.1) < 1.0E-4,
                    "speed restored on release");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_protego/sanctuary_protects_nearby_ally", helper -> {
            ServerPlayer defender = talentedCaster(helper, WizardingSpells.PROTEGO,
                    "duration_1", "duration_2", "bulwark", "cooldown_4", "duration_5", "sanctuary");
            ServerPlayer ally = TestPlayers.spawn(helper, 2.0, 0, 0.5);
            TestPlayers.makeVulnerable(ally);

            SpellCasting.pressUse(defender);
            helper.assertTrue(ally.hasEffect(MagicEffects.SHIELDED), "nearby ally received ward");
            Vec3 chest = ally.getBoundingBox().getCenter();
            Arrow arrow = new Arrow(helper.getLevel(), chest.x + 3.0, chest.y, chest.z, new ItemStack(Items.ARROW), null);
            arrow.shoot(-1.0, 0.0, 0.0, 1.5F, 0.0F);
            helper.getLevel().addFreshEntity(arrow);

            helper.runAfterDelay(10, () -> {
                helper.assertValueEqual(ally.getHealth(), ally.getMaxHealth(), "ally inside sanctuary deflected arrow");
                SpellCasting.releaseUse(defender);
                helper.assertFalse(ally.hasEffect(MagicEffects.SHIELDED), "ally shield removed when protego ends");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_protego/repulse_pushes_hostiles_away", helper -> {
            ServerPlayer defender = talentedCaster(helper, WizardingSpells.PROTEGO,
                    "duration_1", "duration_2", "bulwark", "cooldown_4", "duration_5", "repulse");
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(2.0, 0, 0.5));

            SpellCasting.pressUse(defender);
            helper.assertTrue(zombie.getDeltaMovement().x > 0.5, "repulse pushed hostile zombie away: " + zombie.getDeltaMovement());
            SpellCasting.releaseUse(defender);
            helper.succeed();
        });

        TcMagicGameTests.test("talent_protego/perfect_parry_and_absorbing_and_lingering", helper -> {
            ServerPlayer defender = talentedCaster(helper, WizardingSpells.PROTEGO,
                    "duration_1", "duration_2", "bulwark", "cooldown_4", "duration_5", "repulse",
                    "duration_7", "duration_8", "absorbing_ward", "perfect_parry");
            TestPlayers.makeVulnerable(defender);
            defender.setHealth(10.0F);
            Zombie attacker = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(1.5, 0, 0.5));

            SpellCasting.pressUse(defender);
            defender.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 6.0F);
            helper.assertTrue(defender.getHealth() > 10.0F, "parry blocked melee & absorbing_ward healed 1 HP");
            helper.assertTrue(attacker.hasEffect(MagicEffects.STUNNED), "perfect parry stunned attacker");
            SpellCasting.releaseUse(defender);
            helper.assertValueEqual(CastingGameTests.cooldown(defender, WizardingSpells.PROTEGO), 0L, "perfect parry cleared cooldown");

            ServerPlayer lingering = talentedCaster(helper, WizardingSpells.PROTEGO,
                    "duration_1", "duration_2", "bulwark", "cooldown_4", "duration_5", "repulse",
                    "duration_7", "duration_8", "lingering_ward", "omni_ward");
            TestPlayers.makeVulnerable(lingering);
            SpellCasting.pressUse(lingering);
            SpellCasting.releaseUse(lingering);
            lingering.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10.0F);
            helper.assertTrue(Math.abs((lingering.getMaxHealth() - lingering.getHealth()) - 8.0F) < 0.05F,
                    "lingering ward reduced post-shield damage by 20%");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_protego/omni_ward_blocks_explosion_and_magic_damage", helper -> {
            ServerPlayer defender = talentedCaster(helper, WizardingSpells.PROTEGO,
                    "duration_1", "duration_2", "bulwark", "cooldown_4", "duration_5", "repulse",
                    "duration_7", "duration_8", "lingering_ward", "omni_ward");
            TestPlayers.makeVulnerable(defender);

            SpellCasting.pressUse(defender);
            defender.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 8.0F);
            defender.hurtServer(helper.getLevel(), helper.getLevel().damageSources().explosion(null, null), 8.0F);
            helper.assertValueEqual(defender.getHealth(), defender.getMaxHealth(), "omni ward negated explosion and magic");
            SpellCasting.releaseUse(defender);
            helper.succeed();
        });
    }

    private static void registerAccioTalents() {
        TcMagicGameTests.test("talent_accio/effect_area_expands_pull_radius", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, WizardingSpells.ACCIO);
            caster.getAttribute(MagicAttributes.EFFECT_AREA).setBaseValue(2.0);
            // 5 blocks off line of sight along +Z while looking along +X; base radius 3.0 * 2.0 = 6.0 catches it.
            ItemEntity side = helper.spawnItem(Items.DIAMOND, new Vec3(6.5, 0, 5.5));
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(8.5, 1.0, 0.5)));

            SpellCasting.cast(caster, WizardingSpells.ACCIO);
            helper.succeedWhen(() -> helper.assertTrue(side.distanceTo(caster) < 1.5, "expanded area pulled item 5 blocks off sight"));
        });

        TcMagicGameTests.test("talent_accio/entangle_roots_pulled_creature", helper -> {
            floor(helper);
            for (int x = 8; x <= 11; x++) {
                for (int z = -1; z <= 1; z++) {
                    helper.setBlock(new BlockPos(x, -1, z), Blocks.STONE);
                }
            }
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.ACCIO,
                    "range_1", "cooldown_2", "entangle");
            Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(10.5, 0, 0.5));
            aimAt(caster, pig);

            SpellCasting.cast(caster, WizardingSpells.ACCIO);
            helper.assertTrue(pig.getDeltaMovement().x < -0.5, "entangle pull started toward caster: " + pig.getDeltaMovement());

            Armadillo immune = floating(helper, EntityType.ARMADILLO, 5.0);
            MagicData.update(caster, data -> data.withCooldown(WizardingSpells.ACCIO, 0L, 0L));
            aimAt(caster, immune);
            SpellCasting.cast(caster, WizardingSpells.ACCIO);
            helper.assertValueEqual(immune.getDeltaMovement(), Vec3.ZERO, "control immune armadillo is not yanked");
            helper.runAfterDelay(15, () -> {
                helper.assertTrue(pig.hasEffect(MagicEffects.ROOTED), "entangle rooted pulled creature on arrival");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_accio/scavenger_collects_items_and_xp_directly", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.ACCIO,
                    "range_1", "cooldown_2", "scavenger");
            ItemEntity diamond = helper.spawnItem(Items.DIAMOND, new Vec3(6.5, 0.5, 0.5));
            Vec3 orbPos = helper.absoluteVec(new Vec3(6.5, 0.5, 0.5));
            ExperienceOrb orb = new ExperienceOrb(helper.getLevel(), orbPos.x, orbPos.y, orbPos.z, 5);
            helper.getLevel().addFreshEntity(orb);
            aimAt(caster, diamond);

            SpellCasting.cast(caster, WizardingSpells.ACCIO);
            helper.assertTrue(caster.getInventory().contains(new ItemStack(Items.DIAMOND)), "item went straight into inventory");
            helper.assertTrue(orb.isRemoved(), "XP orb absorbed directly without flight");
            helper.assertTrue(caster.totalExperience >= 5, "caster received XP directly: " + caster.totalExperience);
            helper.succeed();
        });

        TcMagicGameTests.test("talent_accio/radial_pull_and_phase_pull_work", helper -> {
            floor(helper);
            ServerPlayer radialCaster = talentedCaster(helper, WizardingSpells.ACCIO,
                    "range_1", "cooldown_2", "entangle", "radius_4", "range_5", "radial_pull");
            ItemEntity behind = helper.spawnItem(Items.EMERALD, new Vec3(-4.5, 0, 0.5));
            radialCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(8.5, 1.0, 0.5)));
            SpellCasting.cast(radialCaster, WizardingSpells.ACCIO);

            ServerPlayer phaseCaster = talentedCaster(helper, WizardingSpells.ACCIO,
                    "range_1", "cooldown_2", "entangle", "radius_4", "range_5", "phase_pull");
            phaseCaster.snapTo(phaseCaster.getX(), phaseCaster.getY(), phaseCaster.getZ() + 5.0);
            helper.setBlock(new BlockPos(3, 0, 5), Blocks.STONE);
            helper.setBlock(new BlockPos(3, 1, 5), Blocks.STONE);
            ItemEntity walled = helper.spawnItem(Items.GOLD_INGOT, new Vec3(5.5, 0.5, 5.5));
            aimAt(phaseCaster, walled);
            SpellCasting.cast(phaseCaster, WizardingSpells.ACCIO);

            helper.assertTrue(behind.getDeltaMovement().x > 0.2, "radial pull attracted item behind caster");
            helper.assertTrue(walled.getDeltaMovement().x < -0.2, "phase pull attracted item through stone wall");
            helper.succeed();
        });

        TcMagicGameTests.test("talent_accio/magnetic_field_pulls_later_drops", helper -> {
            floor(helper);
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.ACCIO,
                    "range_1", "cooldown_2", "entangle", "radius_4", "range_5", "radial_pull",
                    "range_7", "cooldown_8", "swift_pull", "magnetic_field");
            SpellCasting.cast(caster, WizardingSpells.ACCIO);

            helper.runAfterDelay(8, () -> {
                ItemEntity laterDrop = helper.spawnItem(Items.IRON_INGOT, new Vec3(4.5, 0, 0.5));
                helper.runAfterDelay(8, () -> {
                    helper.assertTrue(laterDrop.distanceTo(caster) < 3.0, "magnetic field pulled newly dropped item");
                    helper.succeed();
                });
            });
        });

        TcMagicGameTests.test("talent_accio/boomerang_toss_damages_hostiles_in_path", helper -> {
            floor(helper);
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.ACCIO,
                    "range_1", "cooldown_2", "entangle", "radius_4", "range_5", "radial_pull",
                    "range_7", "cooldown_8", "swift_pull", "boomerang_toss");
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            Creeper creeper = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 1.8));
            ItemEntity item = helper.spawnItem(Items.IRON_INGOT, new Vec3(6.5, 0.5, 3.0));
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.5, 0.5, 0.5)));

            SpellCasting.cast(caster, WizardingSpells.ACCIO);
            helper.succeedWhen(() -> helper.assertTrue(creeper.getHealth() <= creeper.getMaxHealth() - 3.0F,
                    "boomerang item damaged hostile in flight path: " + creeper.getHealth()));
        });
    }

    private static void registerDefodioTalents() {
        TcMagicGameTests.test("talent_defodio/excavate_3x3_and_diamond_tier", helper -> {
            floor(helper);
            ServerPlayer miner = talentedCaster(helper, WizardingSpells.DEFODIO,
                    "dig_speed_1", "duration_2", "excavate_3x3", "cooldown_4", "power_5");
            miner.snapTo(helper.absoluteVec(new Vec3(-3.5, 0, 0.5)));
            SpellSelection.select(miner, WizardingSpells.DEFODIO);

            BlockPos obsidianPos = new BlockPos(1, 1, 4);
            helper.setBlock(obsidianPos, Blocks.OBSIDIAN);
            aimAtBlock(miner, helper, obsidianPos);
            helper.assertValueEqual(SpellCasting.pressUse(miner), CastResult.SUCCESS, "power 3 diamond tier begins obsidian");
            SpellCasting.releaseUse(miner);
            SpellCasting.resetCooldown(miner, WizardingSpells.DEFODIO);

            for (int dy = 0; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.setBlock(new BlockPos(1, dy, dz), Blocks.STONE);
                }
            }
            aimAtBlock(miner, helper, new BlockPos(1, 1, 0));
            helper.assertValueEqual(SpellCasting.pressUse(miner), CastResult.SUCCESS, "start 3x3 excavate");
            helper.runAfterDelay(15, () -> {
                for (int dy = 0; dy <= 2; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, dy, dz));
                    }
                }
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_defodio/vein_mine_caps_at_24_blocks", helper -> {
            floor(helper);
            ServerPlayer veinMiner = talentedCaster(helper, WizardingSpells.DEFODIO,
                    "dig_speed_1", "duration_2", "vein_mine");
            veinMiner.snapTo(helper.absoluteVec(new Vec3(-3.5, 0, 0.5)));
            for (int dx = 0; dx < 5; dx++) {
                for (int dy = 0; dy < 3; dy++) {
                    for (int dz = 0; dz < 2; dz++) {
                        helper.setBlock(new BlockPos(1 + dx, dy, dz), Blocks.IRON_ORE);
                    }
                }
            }
            aimAtBlock(veinMiner, helper, new BlockPos(1, 1, 0));
            helper.assertValueEqual(SpellCasting.cast(veinMiner, WizardingSpells.DEFODIO), CastResult.SUCCESS, "start vein mine");
            helper.runAfterDelay(13, () -> {
                int broken = 0;
                for (int dx = 0; dx < 5; dx++) {
                    for (int dy = 0; dy < 3; dy++) {
                        for (int dz = 0; dz < 2; dz++) {
                            if (helper.getBlockState(new BlockPos(1 + dx, dy, dz)).isAir()) {
                                broken++;
                            }
                        }
                    }
                }
                helper.assertValueEqual(broken, 24, "vein mine stops at 24 blocks");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_defodio/fortune_and_silk_touch_with_direct_drops", helper -> {
            floor(helper);
            ServerPlayer silkCaster = talentedCaster(helper, WizardingSpells.DEFODIO,
                    "dig_speed_1", "duration_2", "vein_mine", "cooldown_4", "power_5", "silk_touch",
                    "duration_7", "power_8", "direct_drops");
            silkCaster.snapTo(helper.absoluteVec(new Vec3(-3.5, 0, -2.5)));
            helper.setBlock(new BlockPos(0, 1, -2), Blocks.STONE);
            aimAtBlock(silkCaster, helper, new BlockPos(0, 1, -2));
            helper.assertValueEqual(SpellCasting.cast(silkCaster, WizardingSpells.DEFODIO), CastResult.SUCCESS, "start silk touch");

            ServerPlayer fortuneCaster = talentedCaster(helper, WizardingSpells.DEFODIO,
                    "dig_speed_1", "duration_2", "excavate_3x3", "cooldown_4", "power_5", "fortune");
            fortuneCaster.snapTo(helper.absoluteVec(new Vec3(-3.5, 0, 2.5)));
            for (int dy = 0; dy <= 2; dy++) {
                for (int dz = 1; dz <= 3; dz++) {
                    helper.setBlock(new BlockPos(1, dy, dz), Blocks.COAL_ORE);
                }
            }
            aimAtBlock(fortuneCaster, helper, new BlockPos(1, 1, 2));
            helper.assertValueEqual(SpellCasting.cast(fortuneCaster, WizardingSpells.DEFODIO), CastResult.SUCCESS, "start fortune coal");

            helper.runAfterDelay(28, () -> {
                helper.assertTrue(silkCaster.getInventory().countItem(Items.STONE) >= 1, "silk touch + direct drops put stone in inventory");
                int coal = 0;
                var absCenter = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 1, 2)));
                for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(absCenter, absCenter).inflate(4.0))) {
                    if (item.getItem().is(Items.COAL)) {
                        coal += item.getItem().getCount();
                    }
                }
                helper.assertTrue(coal > 9, "fortune II yielded more than 9 coal from 9 ores: " + coal);
                helper.succeed();
            });
        });

        TcMagicGameTests.test("talent_defodio/pierce_3_and_shatter_rock", helper -> {
            floor(helper);
            ServerPlayer pierceCaster = talentedCaster(helper, WizardingSpells.DEFODIO,
                    "dig_speed_1", "duration_2", "vein_mine", "cooldown_4", "power_5", "silk_touch",
                    "duration_7", "power_8", "direct_drops", "pierce_3");
            pierceCaster.snapTo(helper.absoluteVec(new Vec3(-3.5, 0, -2.5)));
            for (int step = 0; step < 4; step++) {
                helper.setBlock(new BlockPos(step, 1, -2), Blocks.STONE);
            }
            aimAtBlock(pierceCaster, helper, new BlockPos(0, 1, -2));
            helper.assertValueEqual(SpellCasting.cast(pierceCaster, WizardingSpells.DEFODIO), CastResult.SUCCESS, "start pierce_3");

            ServerPlayer shatterCaster = talentedCaster(helper, WizardingSpells.DEFODIO,
                    "dig_speed_1", "duration_2", "vein_mine", "cooldown_4", "power_5", "silk_touch",
                    "duration_7", "power_8", "direct_drops", "shatter_rock");
            shatterCaster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            shatterCaster.snapTo(helper.absoluteVec(new Vec3(-3.5, 0, 2.5)));
            Creeper target = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(1.5, 0, 2.5));
            double startX = target.getX();
            aimAt(shatterCaster, target);
            helper.assertValueEqual(SpellCasting.cast(shatterCaster, WizardingSpells.DEFODIO), CastResult.SUCCESS, "start shatter_rock");

            helper.runAfterDelay(8, () -> {
                for (int step = 0; step < 4; step++) {
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(step, 1, -2));
                }
                helper.assertTrue(target.getHealth() <= target.getMaxHealth() - 4.0F, "shatter_rock dealt damage: " + target.getHealth());
                helper.assertTrue(target.getX() > startX + 0.5, "shatter_rock knocked target back from " + startX + " to " + target.getX());
                helper.succeed();
            });
        });
    }

    private static void aimAtBlock(ServerPlayer player, GameTestHelper helper, BlockPos relativePos) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(helper.absolutePos(relativePos)));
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

    private static ServerPlayer caster(GameTestHelper helper, Identifier spell) {
        return CastingGameTests.caster(helper, spell);
    }

    private static <T extends net.minecraft.world.entity.Mob> T floating(GameTestHelper helper, EntityType<T> type, double distance) {
        T mob = helper.spawnWithNoFreeWill(type, new Vec3(0.5 + distance, 0, 0.5));
        mob.setNoGravity(true);
        return mob;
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
}
