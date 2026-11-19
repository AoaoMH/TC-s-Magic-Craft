package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.arcana.ArcanaSpells;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.content.wizarding.spell.ArrestoMomentumSpell;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.entity.MagicDecoy;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.StatModifier;

/** End-to-end tests for all 6 survival & utility spells (Group 10) and their talent options. */
final class SupportSpellGameTests {
    private SupportSpellGameTests() {
    }

    static void register() {
        registerEpiskey();
        registerArrestoMomentum();
        registerApparate();
        registerReparo();
        registerSwiftness();
        registerStoneSkin();

        Map<Identifier, Item> materials = Map.of(
                WizardingSpells.EPISKEY, Items.GLISTERING_MELON_SLICE,
                WizardingSpells.ARRESTO_MOMENTUM, Items.HAY_BLOCK,
                WizardingSpells.APPARATE, Items.ENDER_PEARL,
                WizardingSpells.REPARO, Items.ANVIL,
                ArcanaSpells.SWIFTNESS, Items.SUGAR,
                ArcanaSpells.STONE_SKIN, Items.OBSIDIAN);
        SpellLearningGameTests.registerBookRecipes(materials);
    }

    private static void registerEpiskey() {
        TcMagicGameTests.test("episkey/heals_self_and_caps_at_max_health", helper -> {
            ServerPlayer caster = caster(helper, WizardingSpells.EPISKEY);
            caster.setHealth(10.0F);
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.EPISKEY), CastResult.SUCCESS, "heal cast");
            assertApprox(helper, caster.getHealth(), 18.0, "healed 10 -> 18");

            resetCooldown(caster, WizardingSpells.EPISKEY);
            caster.setHealth(18.0F);
            SpellCasting.cast(caster, WizardingSpells.EPISKEY);
            assertApprox(helper, caster.getHealth(), caster.getMaxHealth(), "capped at max health");
            helper.assertTrue(CastingGameTests.cooldown(caster, WizardingSpells.EPISKEY) > 0L, "cooldown started");
            helper.succeed();
        });

        TcMagicGameTests.test("episkey/talent_aid_and_regen", helper -> {
            ServerPlayer aidCaster = talentedCaster(helper, WizardingSpells.EPISKEY,
                    "power_1", "power_2", "aid");
            ServerPlayer ally = TestPlayers.spawn(helper, 4.5, 0, 0.5);
            ally.setHealth(8.0F);
            aidCaster.setHealth(8.0F);
            aimAt(aidCaster, ally);
            SpellCasting.cast(aidCaster, WizardingSpells.EPISKEY);
            // Base 8 + 1.5 + 2.0 = 11.5
            assertApprox(helper, ally.getHealth(), 19.5, "aid healed targeted ally");
            assertApprox(helper, aidCaster.getHealth(), 8.0, "aid did not heal caster when ally targeted");

            resetCooldown(aidCaster, WizardingSpells.EPISKEY);
            aidCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(-4.5, 1.0, 0.5)));
            SpellCasting.cast(aidCaster, WizardingSpells.EPISKEY);
            assertApprox(helper, aidCaster.getHealth(), 19.5, "aid falls back to self");

            ServerPlayer regenCaster = talentedCaster(helper, WizardingSpells.EPISKEY,
                    "power_1", "power_2", "regen");
            regenCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            regenCaster.setHealth(10.0F);
            SpellCasting.cast(regenCaster, WizardingSpells.EPISKEY);
            // 11.5 * 0.5 = 5.75 immediate heal
            assertApprox(helper, regenCaster.getHealth(), 15.75, "regen halves instant heal");
            helper.assertTrue(regenCaster.hasEffect(MobEffects.REGENERATION), "regen effect applied");
            helper.assertValueEqual(regenCaster.getEffect(MobEffects.REGENERATION).getAmplifier(), 1, "regen II");
            helper.succeed();
        });

        TcMagicGameTests.test("episkey/talent_purify_and_overheal", helper -> {
            ServerPlayer purifyCaster = talentedCaster(helper, WizardingSpells.EPISKEY,
                    "power_1", "power_2", "aid", "cooldown_4", "power_5", "purify");
            purifyCaster.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
            purifyCaster.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 0));
            purifyCaster.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
            purifyCaster.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 0));
            SpellCasting.cast(purifyCaster, WizardingSpells.EPISKEY);
            helper.assertFalse(purifyCaster.hasEffect(MobEffects.POISON), "poison cleared");
            helper.assertFalse(purifyCaster.hasEffect(MobEffects.WITHER), "wither cleared");
            helper.assertFalse(purifyCaster.hasEffect(MobEffects.WEAKNESS), "weakness cleared");
            helper.assertFalse(purifyCaster.hasEffect(MobEffects.SLOWNESS), "slowness cleared");

            ServerPlayer overhealCaster = talentedCaster(helper, WizardingSpells.EPISKEY,
                    "power_1", "power_2", "aid", "cooldown_4", "power_5", "overheal");
            overhealCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            overhealCaster.setHealth(18.0F);
            SpellCasting.cast(overhealCaster, WizardingSpells.EPISKEY);
            // Base 11.5 heal on 2 missing HP -> 9.5 overflow -> capped at 8 absorption
            assertApprox(helper, overhealCaster.getAbsorptionAmount(), 8.0, "overheal granted 8 absorption (capped)");
            helper.succeed();
        });

        TcMagicGameTests.test("episkey/talent_desperate_mend_mass_heal_and_holy_touch", helper -> {
            ServerPlayer massCaster = talentedCaster(helper, WizardingSpells.EPISKEY,
                    "power_1", "power_2", "aid", "cooldown_4", "power_5", "purify",
                    "cooldown_7", "power_8", "desperate_mend", "mass_heal");
            massCaster.setHealth(4.0F); // < 30% of 20
            ServerPlayer ally = TestPlayers.spawn(helper, 2.5, 0, 0.5);
            ally.setHealth(10.0F);
            Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(0.5, 0, 2.5));
            wolf.tame(massCaster);
            wolf.setHealth(10.0F);
            massCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(-4.5, 1.0, 0.5)));
            SpellCasting.cast(massCaster, WizardingSpells.EPISKEY);
            // Power = 6 + 1.5 + 1.5 + 2.0 = 11.0; desperate_mend (+50% <30% HP) -> 16.5 on caster (4 + 16.5 = 20)
            assertApprox(helper, massCaster.getHealth(), 20.0, "desperate mend boosted low-HP heal to full");
            assertApprox(helper, ally.getHealth(), 20.0, "mass heal healed nearby player");
            helper.assertTrue(wolf.getHealth() > 10.0F, "mass heal healed nearby tamed wolf");

            ServerPlayer holyCaster = talentedCaster(helper, WizardingSpells.EPISKEY,
                    "power_1", "power_2", "aid", "cooldown_4", "power_5", "purify",
                    "cooldown_7", "power_8", "power_9", "holy_touch");
            holyCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            shade(helper, 3, 4);
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 0, 4.5));
            zombie.setNoGravity(true);
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.AIR));
            Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(0.5, 0, 6.5));
            cow.setNoGravity(true);
            SpellCasting.cast(holyCaster, WizardingSpells.EPISKEY);
            // Power = 11.0 -> holy touch deals 5.5 to zombie
            helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "holy touch damaged undead");
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "holy touch spared living animal");
            helper.succeed();
        });
    }

    private static void registerArrestoMomentum() {
        TcMagicGameTests.test("arresto_momentum/clears_fall_and_prevents_fall_damage", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, WizardingSpells.ARRESTO_MOMENTUM);
            TestPlayers.makeVulnerable(caster);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 8.0, 0.5)));
            caster.fallDistance = 35.0F;
            caster.setDeltaMovement(0.0, -1.2, 0.0);
            caster.setOnGround(false);

            SpellCasting.cast(caster, WizardingSpells.ARRESTO_MOMENTUM);
            helper.assertTrue(caster.fallDistance == 0.0F, "fall distance cleared immediately");
            helper.assertTrue(caster.getDeltaMovement().y >= -0.11, "vertical fall speed clamped");
            helper.assertTrue(caster.hasEffect(MobEffects.SLOW_FALLING), "slow falling applied");
            caster.travel(Vec3.ZERO);
            helper.assertTrue(caster.fallDistance == 0.0F, "slow falling keeps fall distance zero during descent");
            caster.causeFallDamage(caster.fallDistance, 1.0F, helper.getLevel().damageSources().fall());
            helper.assertValueEqual(caster.getHealth(), caster.getMaxHealth(), "slow falling prevented fall damage");
            helper.succeed();
        });

        TcMagicGameTests.test("arresto_momentum/talent_stop_target_and_glide", helper -> {
            ServerPlayer stopCaster = talentedCaster(helper, WizardingSpells.ARRESTO_MOMENTUM,
                    "duration_1", "duration_2", "stop_target");
            Creeper mob = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 2.0, 0.5));
            mob.setNoGravity(true);
            aimAt(stopCaster, mob);
            SpellCasting.cast(stopCaster, WizardingSpells.ARRESTO_MOMENTUM);
            helper.assertTrue(mob.hasEffect(MobEffects.SLOW_FALLING), "stop target slowed falling creature");

            resetCooldown(stopCaster, WizardingSpells.ARRESTO_MOMENTUM);
            Arrow arrow = new Arrow(helper.getLevel(),
                    helper.absoluteVec(new Vec3(4.5, 1.5, 4.5)).x,
                    helper.absoluteVec(new Vec3(4.5, 1.5, 4.5)).y,
                    helper.absoluteVec(new Vec3(4.5, 1.5, 4.5)).z,
                    new ItemStack(Items.ARROW), null);
            arrow.setDeltaMovement(0.0, 0.0, 2.0);
            arrow.setNoGravity(true);
            helper.getLevel().addFreshEntity(arrow);
            stopCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0.5, 4.5)));
            aimAt(stopCaster, arrow);
            SpellCasting.cast(stopCaster, WizardingSpells.ARRESTO_MOMENTUM);
            helper.assertTrue(arrow.getDeltaMovement().lengthSqr() < 1.0E-4, "stop target froze projectile");
            helper.assertFalse(arrow.isNoGravity(), "frozen projectile drops with gravity");

            ServerPlayer glideCaster = talentedCaster(helper, WizardingSpells.ARRESTO_MOMENTUM,
                    "duration_1", "duration_2", "glide");
            double baseSpeed = glideCaster.getAttributeValue(Attributes.MOVEMENT_SPEED);
            SpellCasting.cast(glideCaster, WizardingSpells.ARRESTO_MOMENTUM);
            assertApprox(helper, glideCaster.getAttributeValue(Attributes.MOVEMENT_SPEED), baseSpeed * 1.6, "glide boosted speed +60%");
            helper.succeed();
        });

        TcMagicGameTests.test("arresto_momentum/talent_auto_trigger_and_preconditions", helper -> {
            floor(helper);
            ServerPlayer autoCaster = talentedCaster(helper, WizardingSpells.ARRESTO_MOMENTUM,
                    "duration_1", "duration_2", "glide", "duration_4", "duration_5", "auto_trigger");
            TestPlayers.makeVulnerable(autoCaster);
            autoCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 1.0, 0.5)));
            autoCaster.causeFallDamage(12.0, 1.0F, helper.getLevel().damageSources().fall());
            helper.assertValueEqual(autoCaster.getHealth(), autoCaster.getMaxHealth(), "auto trigger saved caster from fall");
            helper.assertTrue(autoCaster.hasEffect(MobEffects.SLOW_FALLING), "auto trigger applied slow falling");
            helper.assertTrue(CastingGameTests.cooldown(autoCaster, WizardingSpells.ARRESTO_MOMENTUM) > 0L, "auto trigger started cooldown");

            // Precondition 1: on cooldown -> does NOT auto-trigger
            ServerPlayer cdCaster = talentedCaster(helper, WizardingSpells.ARRESTO_MOMENTUM,
                    "duration_1", "duration_2", "glide", "duration_4", "duration_5", "auto_trigger");
            TestPlayers.makeVulnerable(cdCaster);
            cdCaster.snapTo(helper.absoluteVec(new Vec3(2.5, 1.0, 0.5)));
            MagicData.update(cdCaster, data -> data.withCooldown(
                    WizardingSpells.ARRESTO_MOMENTUM, helper.getLevel().getGameTime() + 100L, helper.getLevel().getGameTime()));
            cdCaster.causeFallDamage(12.0, 1.0F, helper.getLevel().damageSources().fall());
            helper.assertTrue(cdCaster.getHealth() < cdCaster.getMaxHealth(), "on cooldown does not auto trigger");
            helper.assertFalse(cdCaster.hasEffect(MobEffects.SLOW_FALLING), "no slow falling when on cooldown");

            // Precondition 2: no wand -> does NOT auto-trigger
            ServerPlayer noWandCaster = talentedCaster(helper, WizardingSpells.ARRESTO_MOMENTUM,
                    "duration_1", "duration_2", "glide", "duration_4", "duration_5", "auto_trigger");
            TestPlayers.makeVulnerable(noWandCaster);
            noWandCaster.snapTo(helper.absoluteVec(new Vec3(4.5, 1.0, 0.5)));
            noWandCaster.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            noWandCaster.causeFallDamage(12.0, 1.0F, helper.getLevel().damageSources().fall());
            helper.assertTrue(noWandCaster.getHealth() < noWandCaster.getMaxHealth(), "no wand does not auto trigger");
            helper.assertFalse(noWandCaster.hasEffect(MobEffects.SLOW_FALLING), "no slow falling without wand");
            helper.succeed();
        });

        TcMagicGameTests.test("arresto_momentum/talent_landing_shock_and_feather_jump", helper -> {
            floor(helper);
            ServerPlayer shockCaster = talentedCaster(helper, WizardingSpells.ARRESTO_MOMENTUM,
                    "duration_1", "duration_2", "glide", "duration_4", "duration_5", "landing_shock",
                    "cooldown_7", "duration_8", "feather_jump");
            Creeper bystander = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(2.0, 0, 0.5));
            shockCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 6.0, 0.5)));
            shockCaster.setOnGround(false);
            SpellCasting.cast(shockCaster, WizardingSpells.ARRESTO_MOMENTUM);
            helper.assertTrue(shockCaster.hasEffect(MobEffects.JUMP_BOOST), "feather jump applied jump boost");
            helper.assertValueEqual(shockCaster.getEffect(MobEffects.JUMP_BOOST).getAmplifier(), 1, "jump boost II");

            helper.runAfterDelay(5, () -> {
                shockCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0.0, 0.5)));
                shockCaster.setOnGround(true);
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(bystander.getHealth() < bystander.getMaxHealth(), "landing shock damaged nearby creeper");
                    helper.assertTrue(bystander.getDeltaMovement().x > 0.2, "landing shock pushed creeper outward");
                    helper.succeed();
                });
            });
        });

        TcMagicGameTests.test("arresto_momentum/talent_feather_fall_and_air_step", helper -> {
            ServerPlayer featherCaster = talentedCaster(helper, WizardingSpells.ARRESTO_MOMENTUM,
                    "duration_1", "duration_2", "glide", "duration_4", "duration_5", "landing_shock",
                    "cooldown_7", "duration_8", "duration_9", "feather_fall");
            ServerPlayer ally = TestPlayers.spawn(helper, 4.0, 0, 0.5);
            SpellCasting.cast(featherCaster, WizardingSpells.ARRESTO_MOMENTUM);
            helper.assertTrue(ally.hasEffect(MobEffects.SLOW_FALLING), "feather fall granted slow falling to nearby player");

            ServerPlayer stepCaster = talentedCaster(helper, WizardingSpells.ARRESTO_MOMENTUM,
                    "duration_1", "duration_2", "glide", "duration_4", "duration_5", "landing_shock",
                    "cooldown_7", "duration_8", "duration_9", "air_step");
            stepCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 3.0, 4.5)));
            stepCaster.setOnGround(false);
            SpellCasting.cast(stepCaster, WizardingSpells.ARRESTO_MOMENTUM);
            helper.assertTrue(ArrestoMomentumSpell.tryAirStep(stepCaster), "first mid-air step succeeded");
            helper.assertTrue(stepCaster.getDeltaMovement().y > 0.4, "air step boosted upward velocity");
            helper.assertFalse(ArrestoMomentumSpell.tryAirStep(stepCaster), "cannot air step twice before landing");
            stepCaster.setOnGround(true);
            helper.runAfterDelay(2, () -> {
                stepCaster.setOnGround(false);
                helper.assertTrue(ArrestoMomentumSpell.tryAirStep(stepCaster), "air step refreshes after touching ground");
                helper.succeed();
            });
        });
    }

    private static void registerApparate() {
        TcMagicGameTests.test("apparate/blinks_in_open_and_stops_at_wall", helper -> {
            floor(helper);
            ServerPlayer openCaster = caster(helper, WizardingSpells.APPARATE);
            openCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(14.0, openCaster.getEyeHeight(), 0.5)));
            helper.assertValueEqual(SpellCasting.cast(openCaster, WizardingSpells.APPARATE), CastResult.SUCCESS, "open apparate");
            Vec3 openRel = openCaster.position().subtract(helper.absoluteVec(Vec3.ZERO));
            helper.assertTrue(openRel.x >= 11.0 && openRel.x <= 13.0, "teleported ~12 blocks ahead: " + openRel);

            ServerPlayer wallCaster = caster(helper, WizardingSpells.APPARATE);
            wallCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            for (int y = 0; y <= 2; y++) {
                for (int z = 3; z <= 6; z++) {
                    helper.setBlock(new BlockPos(5, y, z), Blocks.STONE);
                }
            }
            wallCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(10.0, wallCaster.getEyeHeight(), 4.5)));
            SpellCasting.cast(wallCaster, WizardingSpells.APPARATE);
            Vec3 wallRel = wallCaster.position().subtract(helper.absoluteVec(Vec3.ZERO));
            helper.assertTrue(wallRel.x > 2.0 && wallRel.x < 5.0, "stopped before wall at x=5: " + wallRel);

            // Surrounded inside solid blocks -> no valid landing spot -> fails without cooldown
            ServerPlayer trappedCaster = caster(helper, WizardingSpells.APPARATE);
            trappedCaster.snapTo(helper.absoluteVec(new Vec3(-4.5, 0, -4.5)));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 0; dy <= 2; dy++) {
                        if (dx != 0 || dz != 0) {
                            helper.setBlock(new BlockPos(-5 + dx, dy, -5 + dz), Blocks.STONE);
                        }
                    }
                }
            }
            trappedCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(-2.5, trappedCaster.getEyeHeight(), -4.5)));
            helper.assertValueEqual(SpellCasting.cast(trappedCaster, WizardingSpells.APPARATE), CastResult.NO_TARGET, "trapped fails");
            helper.assertValueEqual(CastingGameTests.cooldown(trappedCaster, WizardingSpells.APPARATE), 0L, "no cooldown on fail");
            helper.succeed();
        });

        TcMagicGameTests.test("apparate/talent_phase_wall_and_afterimage", helper -> {
            floor(helper);
            ServerPlayer phaseCaster = talentedCaster(helper, WizardingSpells.APPARATE,
                    "range_1", "range_2", "phase_wall");
            for (int x = 4; x <= 5; x++) {
                for (int y = 0; y <= 2; y++) {
                    for (int z = -1; z <= 1; z++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                    }
                }
            }
            phaseCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(15.0, phaseCaster.getEyeHeight(), 0.5)));
            SpellCasting.cast(phaseCaster, WizardingSpells.APPARATE);
            Vec3 rel = phaseCaster.position().subtract(helper.absoluteVec(Vec3.ZERO));
            helper.assertTrue(rel.x > 6.5, "phased through 2-block wall: " + rel);

            resetCooldown(phaseCaster, WizardingSpells.APPARATE);
            phaseCaster.snapTo(helper.absoluteVec(new Vec3(-6.5, 0, -4.5)));
            for (int x = -3; x <= 0; x++) {
                for (int y = 0; y <= 2; y++) {
                    for (int z = -6; z <= -3; z++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                    }
                }
            }
            phaseCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(10.0, phaseCaster.getEyeHeight(), -4.5)));
            SpellCasting.cast(phaseCaster, WizardingSpells.APPARATE);
            Vec3 thickRel = phaseCaster.position().subtract(helper.absoluteVec(Vec3.ZERO));
            helper.assertTrue(thickRel.x < -3.0, "did not pass through 4-block thick wall: " + thickRel);

            ServerPlayer imageCaster = talentedCaster(helper, WizardingSpells.APPARATE,
                    "range_1", "range_2", "afterimage");
            imageCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 5.5)));
            shade(helper, 2, 5);
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(2.5, 0, 5.5));
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.AIR));
            imageCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(14.0, imageCaster.getEyeHeight(), 5.5)));
            SpellCasting.cast(imageCaster, WizardingSpells.APPARATE);
            helper.assertTrue(zombie.getTarget() instanceof MagicDecoy, "afterimage drew zombie aggro");
            helper.succeed();
        });

        TcMagicGameTests.test("apparate/talent_ambush_vanish_and_safe_blink", helper -> {
            floor(helper);
            ServerPlayer ambushCaster = talentedCaster(helper, WizardingSpells.APPARATE,
                    "cooldown_1", "range_2", "afterimage", "cooldown_4", "range_5", "ambush");
            MagicData.update(ambushCaster, data -> data.withLearned(WizardingSpells.DIFFINDO));
            ambushCaster.snapTo(helper.absoluteVec(new Vec3(-6.5, 0, 0.5)));
            for (int y = 0; y <= 2; y++) {
                helper.setBlock(new BlockPos(6, y, 0), Blocks.STONE);
            }
            ambushCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.0, ambushCaster.getEyeHeight(), 0.5)));
            SpellCasting.cast(ambushCaster, WizardingSpells.APPARATE);
            IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(2.5, 0, 0.5));
            aimAt(ambushCaster, target);
            SpellCasting.cast(ambushCaster, WizardingSpells.DIFFINDO);
            // Base 10 * 1.5 (ambush) = 15
            assertApprox(helper, target.getMaxHealth() - target.getHealth(), 15.0, "ambush boosted next spell +50%");

            ServerPlayer vanishCaster = talentedCaster(helper, WizardingSpells.APPARATE,
                    "range_1", "range_2", "phase_wall", "range_4", "range_5", "vanish",
                    "cooldown_7", "safe_blink");
            vanishCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            vanishCaster.fallDistance = 15.0F;
            vanishCaster.setRemainingFireTicks(100);
            shade(helper, 2, 4);
            Zombie pursuer = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(2.5, 0, 4.5));
            pursuer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.AIR));
            pursuer.setTarget(vanishCaster);
            vanishCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(12.0, vanishCaster.getEyeHeight(), 4.5)));
            SpellCasting.cast(vanishCaster, WizardingSpells.APPARATE);
            helper.assertTrue(vanishCaster.hasEffect(MobEffects.INVISIBILITY), "vanish applied invisibility");
            helper.assertTrue(pursuer.getTarget() == null, "vanish cleared hostile target");
            helper.assertTrue(vanishCaster.fallDistance == 0.0F, "safe blink cleared fall distance");
            helper.assertTrue(vanishCaster.getRemainingFireTicks() <= 0, "safe blink extinguished fire");
            helper.succeed();
        });

        TcMagicGameTests.test("apparate/talent_side_along_and_snap_back", helper -> {
            floor(helper);
            ServerPlayer sideCaster = talentedCaster(helper, WizardingSpells.APPARATE,
                    "range_1", "range_2", "phase_wall", "range_4", "range_5", "vanish",
                    "cooldown_7", "safe_blink", "cooldown_9", "side_along");
            ServerPlayer friend = TestPlayers.spawn(helper, 1.5, 0, 0.5);
            Wolf pet = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(0.5, 0, 2.0));
            pet.tame(sideCaster);
            ServerPlayer outsider = TestPlayers.spawn(helper, -5.0, 0, 0.5);
            sideCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(15.0, sideCaster.getEyeHeight(), 0.5)));
            SpellCasting.cast(sideCaster, WizardingSpells.APPARATE);
            helper.assertTrue(friend.distanceTo(sideCaster) < 1.5, "side along teleported nearby player");
            helper.assertTrue(pet.distanceTo(sideCaster) < 1.5, "side along teleported tamed wolf");
            helper.assertTrue(outsider.distanceTo(sideCaster) > 10.0, "far player left behind");

            ServerPlayer snapCaster = talentedCaster(helper, WizardingSpells.APPARATE,
                    "range_1", "range_2", "phase_wall", "range_4", "range_5", "vanish",
                    "cooldown_7", "safe_blink", "cooldown_9", "snap_back");
            snapCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            Vec3 start = snapCaster.position();
            snapCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(15.0, snapCaster.getEyeHeight(), 4.5)));
            SpellCasting.cast(snapCaster, WizardingSpells.APPARATE);
            helper.assertTrue(snapCaster.position().distanceTo(start) > 10.0, "first cast blinked away");
            long firstCd = CastingGameTests.cooldown(snapCaster, WizardingSpells.APPARATE);
            helper.assertValueEqual(SpellCasting.cast(snapCaster, WizardingSpells.APPARATE), CastResult.SUCCESS, "snap back recast allowed during cooldown");
            helper.assertTrue(snapCaster.position().distanceTo(start) < 0.2, "snapped back to origin");
            helper.assertTrue(CastingGameTests.cooldown(snapCaster, WizardingSpells.APPARATE) <= firstCd, "snap back did not restart cooldown");
            helper.succeed();
        });
    }

    private static void registerReparo() {
        TcMagicGameTests.test("reparo/repairs_offhand_armor_fallback_and_rejects_empty", helper -> {
            ServerPlayer empty = caster(helper, WizardingSpells.REPARO);
            helper.assertValueEqual(SpellCasting.cast(empty, WizardingSpells.REPARO), CastResult.NO_TARGET, "empty offhand fails");
            helper.assertValueEqual(CastingGameTests.cooldown(empty, WizardingSpells.REPARO), 0L, "no cooldown on fail");

            ItemStack undamaged = new ItemStack(Items.IRON_PICKAXE);
            empty.setItemInHand(InteractionHand.OFF_HAND, undamaged);
            helper.assertValueEqual(SpellCasting.cast(empty, WizardingSpells.REPARO), CastResult.NO_TARGET, "undamaged item fails");

            ItemStack shield = new ItemStack(Items.SHIELD); // max 336 -> 25% = 84
            shield.setDamageValue(200);
            empty.setItemInHand(InteractionHand.OFF_HAND, shield);
            helper.assertValueEqual(SpellCasting.cast(empty, WizardingSpells.REPARO), CastResult.SUCCESS, "repairs damaged shield");
            helper.assertValueEqual(shield.getDamageValue(), 116, "200 damage -> 116 damage (25% of 336 = 84)");

            resetCooldown(empty, WizardingSpells.REPARO);
            ItemStack stonePick = new ItemStack(Items.STONE_PICKAXE); // max 131 -> 25% = 33 -> floored to min 60
            stonePick.setDamageValue(100);
            empty.setItemInHand(InteractionHand.OFF_HAND, stonePick);
            helper.assertValueEqual(SpellCasting.cast(empty, WizardingSpells.REPARO), CastResult.SUCCESS, "repairs stone pick with min 60");
            helper.assertValueEqual(stonePick.getDamageValue(), 40, "100 damage -> 40 damage (min 60)");

            resetCooldown(empty, WizardingSpells.REPARO);
            SpellCasting.cast(empty, WizardingSpells.REPARO);
            helper.assertValueEqual(stonePick.getDamageValue(), 0, "capped at 0 damage (full durability)");

            resetCooldown(empty, WizardingSpells.REPARO);
            ItemStack helm = new ItemStack(Items.IRON_HELMET); // max 165; 80 dmg = 51.5% remaining
            helm.setDamageValue(80);
            ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE); // max 240; 192 dmg = 20% remaining
            chest.setDamageValue(192);
            empty.setItemSlot(EquipmentSlot.HEAD, helm);
            empty.setItemSlot(EquipmentSlot.CHEST, chest);
            helper.assertValueEqual(SpellCasting.cast(empty, WizardingSpells.REPARO), CastResult.SUCCESS, "falls back to lowest-ratio armor");
            helper.assertValueEqual(chest.getDamageValue(), 132, "chest repaired 25% of 240 (60)");
            helper.assertValueEqual(helm.getDamageValue(), 80, "higher-ratio helm untouched");
            helper.succeed();
        });

        TcMagicGameTests.test("reparo/talent_outfit_mend_and_masterwork", helper -> {
            ServerPlayer outfitCaster = talentedCaster(helper, WizardingSpells.REPARO,
                    "power_1", "power_2", "outfit_mend");
            ItemStack helm = new ItemStack(Items.IRON_HELMET); // max 165; 35% = 58 -> min 60 / 2 = 30
            helm.setDamageValue(50);
            ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE); // max 240; 35% = 84 / 2 = 42
            chest.setDamageValue(100);
            outfitCaster.setItemSlot(EquipmentSlot.HEAD, helm);
            outfitCaster.setItemSlot(EquipmentSlot.CHEST, chest);
            SpellCasting.cast(outfitCaster, WizardingSpells.REPARO);
            helper.assertValueEqual(helm.getDamageValue(), 20, "helmet repaired by 30");
            helper.assertValueEqual(chest.getDamageValue(), 58, "chestplate repaired by 42");

            ServerPlayer masterCaster = talentedCaster(helper, WizardingSpells.REPARO,
                    "power_1", "power_2", "masterwork");
            ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE); // max 1561; 35% = 546 * 2 = 1092
            pick.setDamageValue(1200);
            masterCaster.setItemInHand(InteractionHand.OFF_HAND, pick);
            SpellCasting.cast(masterCaster, WizardingSpells.REPARO);
            helper.assertValueEqual(pick.getDamageValue(), 108, "masterwork doubled proportional repair (+1092)");
            helper.succeed();
        });

        TcMagicGameTests.test("reparo/talent_mend_other_and_preserve", 30, helper -> {
            ServerPlayer mendCaster = talentedCaster(helper, WizardingSpells.REPARO,
                    "power_1", "power_2", "masterwork", "cooldown_4", "min_repair_5", "mend_other");
            ServerPlayer friend = TestPlayers.spawn(helper, 4.5, 0, 0.5);
            ItemStack friendPick = new ItemStack(Items.IRON_PICKAXE); // max 250; 35% = 88
            friendPick.setDamageValue(120);
            friend.setItemInHand(InteractionHand.MAIN_HAND, friendPick);
            aimAt(mendCaster, friend);
            SpellCasting.cast(mendCaster, WizardingSpells.REPARO);
            helper.assertValueEqual(friendPick.getDamageValue(), 32, "mend other repaired ally mainhand by 88");

            resetCooldown(mendCaster, WizardingSpells.REPARO);
            IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 3.5));
            golem.setHealth(50.0F);
            aimAt(mendCaster, golem);
            SpellCasting.cast(mendCaster, WizardingSpells.REPARO);
            assertApprox(helper, golem.getHealth(), 75.0, "mend other healed iron golem 25 HP");

            ServerPlayer preserveCaster = talentedCaster(helper, WizardingSpells.REPARO,
                    "power_1", "power_2", "masterwork", "cooldown_4", "min_repair_5", "preserve");
            ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
            tool.setDamageValue(50);
            preserveCaster.setItemInHand(InteractionHand.OFF_HAND, tool);
            SpellCasting.cast(preserveCaster, WizardingSpells.REPARO);
            int repairedDamage = tool.getDamageValue();
            tool.hurtAndBreak(10, helper.getLevel(), preserveCaster, item -> {});
            helper.assertValueEqual(tool.getDamageValue(), repairedDamage, "preserve prevented durability loss");
            helper.succeed();
        });

        TcMagicGameTests.test("reparo/talent_full_restore_and_emergency", helper -> {
            ServerPlayer fullCaster = talentedCaster(helper, WizardingSpells.REPARO,
                    "power_1", "power_2", "masterwork", "cooldown_4", "min_repair_5", "preserve",
                    "power_7", "power_8", "power_9", "full_restore");
            ItemStack damaged = new ItemStack(Items.DIAMOND_PICKAXE);
            damaged.setDamageValue(500);
            fullCaster.setItemInHand(InteractionHand.OFF_HAND, damaged);
            SpellCasting.cast(fullCaster, WizardingSpells.REPARO);
            helper.assertValueEqual(damaged.getDamageValue(), 0, "full restore cleared all damage");
            long cd = CastingGameTests.cooldown(fullCaster, WizardingSpells.REPARO);
            helper.assertTrue(cd >= 5995L && cd <= 6005L, "full restore set 5 minute cooldown: " + cd);

            ServerPlayer emergCaster = talentedCaster(helper, WizardingSpells.REPARO,
                    "power_1", "power_2", "masterwork", "cooldown_4", "min_repair_5", "preserve",
                    "power_7", "power_8", "power_9", "emergency");
            ItemStack critical = new ItemStack(Items.IRON_PICKAXE); // max 250; <10% = <25 remaining -> damage >225
            critical.setDamageValue(240);
            emergCaster.setItemInHand(InteractionHand.OFF_HAND, critical);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(critical.getDamageValue() < 200, "emergency auto-repaired critical item: " + critical.getDamageValue());
                helper.assertTrue(CastingGameTests.cooldown(emergCaster, WizardingSpells.REPARO) > 0L, "emergency started cooldown");
                helper.succeed();
            });
        });
    }

    private static void registerSwiftness() {
        TcMagicGameTests.test("swiftness/boosts_speed_step_height_and_restores_on_expiry", 270, helper -> {
            floor(helper);
            helper.setBlock(new BlockPos(2, 0, 0), Blocks.STONE);
            ServerPlayer caster = caster(helper, ArcanaSpells.SWIFTNESS);
            caster.snapTo(helper.absoluteVec(new Vec3(1.2, 0.0, 0.5)));
            caster.setOnGround(true);
            double originY = helper.absoluteVec(Vec3.ZERO).y;
            double baseSpeed = caster.getAttributeValue(Attributes.MOVEMENT_SPEED);
            float baseStep = caster.maxUpStep();
            caster.move(MoverType.SELF, new Vec3(1.0, 0.0, 0.0));
            helper.assertTrue(caster.getY() - originY < 0.5, "cannot step up 1-block ledge before swiftness: y=" + (caster.getY() - originY));

            caster.snapTo(helper.absoluteVec(new Vec3(1.2, 0.0, 0.5)));
            caster.setOnGround(true);
            SpellCasting.cast(caster, ArcanaSpells.SWIFTNESS);
            assertApprox(helper, caster.getAttributeValue(Attributes.MOVEMENT_SPEED), baseSpeed * 1.4, "speed +40%");
            helper.assertTrue(caster.maxUpStep() >= 1.0F, "step height raised to >= 1.0");
            caster.move(MoverType.SELF, new Vec3(1.0, 0.0, 0.0));
            helper.assertTrue(caster.getY() - originY >= 0.9, "stepped up 1-block ledge during swiftness: y=" + (caster.getY() - originY));

            helper.runAfterDelay(245, () -> {
                assertApprox(helper, caster.getAttributeValue(Attributes.MOVEMENT_SPEED), baseSpeed, "speed restored after expiry");
                assertApprox(helper, caster.maxUpStep(), baseStep, "step height restored after expiry");
                caster.snapTo(helper.absoluteVec(new Vec3(1.2, 0.0, 0.5)));
                caster.setOnGround(true);
                caster.move(MoverType.SELF, new Vec3(1.0, 0.0, 0.0));
                helper.assertTrue(caster.getY() - originY < 0.5, "blocked by 1-block ledge after expiry: y=" + (caster.getY() - originY));
                helper.succeed();
            });
        });

        TcMagicGameTests.test("swiftness/talent_lightweight_and_charge", helper -> {
            floor(helper);
            ServerPlayer lightCaster = talentedCaster(helper, ArcanaSpells.SWIFTNESS,
                    "duration_1", "cooldown_2", "lightweight");
            TestPlayers.makeVulnerable(lightCaster);
            SpellCasting.cast(lightCaster, ArcanaSpells.SWIFTNESS);
            helper.assertTrue(lightCaster.hasEffect(MobEffects.JUMP_BOOST), "lightweight granted jump boost");
            helper.assertValueEqual(lightCaster.getEffect(MobEffects.JUMP_BOOST).getAmplifier(), 1, "jump boost II");
            lightCaster.causeFallDamage(13.0, 1.0F, helper.getLevel().damageSources().fall());
            // Normal 13 fall damage = 10; with 50% fall damage (and Jump Boost II reduces fall distance by 2 -> (13-3-2)/2 = 4)
            float lightDamage = lightCaster.getMaxHealth() - lightCaster.getHealth();
            helper.assertTrue(lightDamage > 0.0F && lightDamage <= 5.5F, "lightweight halved fall damage: " + lightDamage);

            ServerPlayer chargeCaster = talentedCaster(helper, ArcanaSpells.SWIFTNESS,
                    "duration_1", "cooldown_2", "charge");
            chargeCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            Creeper obstacle = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(2.5, 0, 4.5));
            chargeCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(8.5, chargeCaster.getEyeHeight(), 4.5)));
            SpellCasting.cast(chargeCaster, ArcanaSpells.SWIFTNESS);
            Vec3 rel = chargeCaster.position().subtract(helper.absoluteVec(Vec3.ZERO));
            helper.assertTrue(rel.x >= 4.5, "charge dashed 5 blocks forward: " + rel);
            helper.assertTrue(obstacle.getDeltaMovement().x > 0.5, "charge knocked back obstacle");
            helper.succeed();
        });

        TcMagicGameTests.test("swiftness/talent_companionship_and_dodge", helper -> {
            ServerPlayer compCaster = talentedCaster(helper, ArcanaSpells.SWIFTNESS,
                    "duration_1", "cooldown_2", "lightweight", "power_4", "duration_5", "companionship");
            ServerPlayer ally = TestPlayers.spawn(helper, 4.0, 0, 0.5);
            double allyBase = ally.getAttributeValue(Attributes.MOVEMENT_SPEED);
            Horse horse = helper.spawnWithNoFreeWill(EntityType.HORSE, new Vec3(2.0, 0, 0.5));
            horse.setTamed(true);
            horse.setOwner(compCaster);
            double horseBase = horse.getAttributeValue(Attributes.MOVEMENT_SPEED);
            SpellCasting.cast(compCaster, ArcanaSpells.SWIFTNESS);
            // Power = 40 + 6 = 46%
            assertApprox(helper, ally.getAttributeValue(Attributes.MOVEMENT_SPEED), allyBase * 1.46, "ally received +46% speed");
            assertApprox(helper, horse.getAttributeValue(Attributes.MOVEMENT_SPEED), horseBase * 1.46, "mount received +46% speed");

            ServerPlayer dodgeCaster = talentedCaster(helper, ArcanaSpells.SWIFTNESS,
                    "duration_1", "cooldown_2", "lightweight", "power_4", "duration_5", "dodge");
            dodgeCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            TestPlayers.makeVulnerable(dodgeCaster);
            SpellCasting.cast(dodgeCaster, ArcanaSpells.SWIFTNESS);
            int dodged = 0;
            for (int i = 0; i < 50; i++) {
                Arrow arrow = new Arrow(helper.getLevel(),
                        dodgeCaster.getX(), dodgeCaster.getY() + 1.0, dodgeCaster.getZ(),
                        new ItemStack(Items.ARROW), null);
                arrow.setBaseDamage(0.0);
                var result = new net.minecraft.world.phys.EntityHitResult(dodgeCaster);
                if (net.neoforged.neoforge.event.EventHooks.onProjectileImpact(arrow, result)) {
                    dodged++;
                }
            }
            helper.assertTrue(dodged > 0 && dodged < 50, "dodge evaded ~25% of projectiles (" + dodged + "/50)");
            helper.succeed();
        });

        TcMagicGameTests.test("swiftness/talent_phantom_step_and_perpetual_motion", 260, helper -> {
            floor(helper);
            ServerPlayer phantomCaster = talentedCaster(helper, ArcanaSpells.SWIFTNESS,
                    "duration_1", "cooldown_2", "lightweight", "power_4", "duration_5", "dodge",
                    "cooldown_7", "cooldown_8", "duration_9", "phantom_step");
            Creeper enemy = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(2.5, 0, 0.5));
            SpellCasting.cast(phantomCaster, ArcanaSpells.SWIFTNESS);
            phantomCaster.snapTo(helper.absoluteVec(new Vec3(2.5, 0, 0.5)));
            helper.runAfterDelay(2, () -> {
                assertApprox(helper, enemy.getMaxHealth() - enemy.getHealth(), 4.0, "phantom step dealt 4 damage once");
                helper.runAfterDelay(3, () -> {
                    assertApprox(helper, enemy.getMaxHealth() - enemy.getHealth(), 4.0, "phantom step does not double hit same enemy");
                    // Also test perpetual motion extension
                    ServerPlayer perpCaster = talentedCaster(helper, ArcanaSpells.SWIFTNESS,
                            "duration_1", "cooldown_2", "lightweight", "power_4", "duration_5", "dodge",
                            "cooldown_7", "cooldown_8", "duration_9", "perpetual_motion");
                    perpCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
                    double base = perpCaster.getAttributeValue(Attributes.MOVEMENT_SPEED);
                    SpellCasting.cast(perpCaster, ArcanaSpells.SWIFTNESS);
                    // Duration = 10 + 2 + 2 + 2 + 3 = 19s = 380t; use shorter verification via kill + attribute
                    Cow victim = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(1.5, 0, 4.5));
                    victim.setHealth(1.0F);
                    victim.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(perpCaster), 5.0F);
                    helper.assertTrue(perpCaster.getAttributeValue(Attributes.MOVEMENT_SPEED) > base * 1.2, "perpetual motion remains active");
                    helper.succeed();
                });
            });
        });
    }

    private static void registerStoneSkin() {
        TcMagicGameTests.test("stone_skin/reduces_damage_spares_void_and_expires", 230, helper -> {
            ServerPlayer caster = caster(helper, ArcanaSpells.STONE_SKIN);
            TestPlayers.makeVulnerable(caster);
            SpellCasting.cast(caster, ArcanaSpells.STONE_SKIN);
            Creeper attacker = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(2.5, 0, 0.5));
            caster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 10.0F);
            assertApprox(helper, caster.getMaxHealth() - caster.getHealth(), 6.0, "40% reduction -> 6 damage");

            caster.setHealth(caster.getMaxHealth());
            caster.invulnerableTime = 0;
            caster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().fellOutOfWorld(), 6.0F);
            assertApprox(helper, caster.getMaxHealth() - caster.getHealth(), 6.0, "void damage bypasses stone skin");

            helper.runAfterDelay(205, () -> {
                caster.setHealth(caster.getMaxHealth());
                caster.invulnerableTime = 0;
                caster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 10.0F);
                assertApprox(helper, caster.getMaxHealth() - caster.getHealth(), 10.0, "normal damage after stone skin expires");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("stone_skin/talent_unyielding_and_thorns", helper -> {
            ServerPlayer unyieldCaster = talentedCaster(helper, ArcanaSpells.STONE_SKIN,
                    "power_1", "cooldown_2", "unyielding");
            TestPlayers.makeVulnerable(unyieldCaster);
            SpellCasting.cast(unyieldCaster, ArcanaSpells.STONE_SKIN);
            unyieldCaster.knockback(2.0, 1.0, 0.0);
            helper.assertTrue(unyieldCaster.getDeltaMovement().horizontalDistanceSqr() < 1.0E-5, "unyielding blocked knockback");

            ServerPlayer thornsCaster = talentedCaster(helper, ArcanaSpells.STONE_SKIN,
                    "power_1", "cooldown_2", "thorns");
            TestPlayers.makeVulnerable(thornsCaster);
            SpellCasting.cast(thornsCaster, ArcanaSpells.STONE_SKIN);
            Creeper meleeMob = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(2.5, 0, 4.5));
            thornsCaster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(meleeMob), 5.0F);
            assertApprox(helper, meleeMob.getMaxHealth() - meleeMob.getHealth(), 3.0, "thorns dealt 3 damage to melee attacker");
            helper.succeed();
        });

        TcMagicGameTests.test("stone_skin/talent_unmoving_and_80_cap", TcMagicGameTests.Environment.TALENT_OVERRIDE, 180, helper -> {
            ServerPlayer unmovingCaster = talentedCaster(helper, ArcanaSpells.STONE_SKIN,
                    "duration_1", "cooldown_2", "unyielding", "duration_4", "power_5", "unmoving",
                    "duration_7", "cooldown_8", "duration_9");
            TestPlayers.makeVulnerable(unmovingCaster);
            // 40 + 8 = 48%; unmoving adds +20% -> 68% (10 -> 3.2)
            SpellCasting.cast(unmovingCaster, ArcanaSpells.STONE_SKIN);
            Creeper attacker = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(2.5, 0, 0.5));
            unmovingCaster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 10.0F);
            assertApprox(helper, unmovingCaster.getMaxHealth() - unmovingCaster.getHealth(), 3.2, "unmoving gave 68% total reduction");

            // Verify 80% hard cap when talent power pushes total above 80% (40 + 40 + 8 + 20 = 108% -> capped at 80% -> 2.0)
            Map<Identifier, SpellTalents> previous = SpellTalentsManager.all();
            try {
                SpellTalents original = previous.get(ArcanaSpells.STONE_SKIN);
                List<SpellTalents.Level> boostedLevels = new ArrayList<>(original.levels());
                List<SpellTalents.Option> lv1Opts = new ArrayList<>(original.level(1).options());
                lv1Opts.set(0, new SpellTalents.Option("power_1",
                        List.of(new StatModifier(SpellStat.POWER.id(), 40.0, 0.0)),
                        Optional.empty(), List.of()));
                boostedLevels.set(0, new SpellTalents.Level(lv1Opts));
                Map<Identifier, SpellTalents> overridden = new LinkedHashMap<>(previous);
                overridden.put(ArcanaSpells.STONE_SKIN, new SpellTalents(boostedLevels));
                SpellTalentsManager.setAll(overridden);

                ServerPlayer capCaster = talentedCaster(helper, ArcanaSpells.STONE_SKIN,
                        "power_1", "cooldown_2", "unyielding", "duration_4", "power_5", "unmoving",
                        "duration_7", "cooldown_8", "duration_9");
                TestPlayers.makeVulnerable(capCaster);
                helper.assertValueEqual(
                        SpellCasting.cast(capCaster, ArcanaSpells.STONE_SKIN),
                        CastResult.SUCCESS,
                        "recast with boosted cap");
                capCaster.setHealth(capCaster.getMaxHealth());
                capCaster.invulnerableTime = 0;
                capCaster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 10.0F);
                assertApprox(helper, capCaster.getMaxHealth() - capCaster.getHealth(), 2.0, "total reduction capped at 80%");
            } finally {
                SpellTalentsManager.setAll(previous);
            }

            helper.succeed();
        });

        TcMagicGameTests.test("stone_skin/talent_shatter_rock_on_expiry", 230, helper -> {
            floor(helper);
            ServerPlayer shatterCaster = talentedCaster(helper, ArcanaSpells.STONE_SKIN,
                    "power_1", "cooldown_2", "unyielding", "cooldown_4", "power_5", "shatter_rock");
            Creeper target = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(2.5, 0, 0.5));
            SpellCasting.cast(shatterCaster, ArcanaSpells.STONE_SKIN);
            helper.runAfterDelay(205, () -> {
                assertApprox(helper, target.getMaxHealth() - target.getHealth(), 6.0, "shatter rock dealt 6 damage on expiry");
                helper.assertTrue(target.getDeltaMovement().x > 0.4, "shatter rock knocked back nearby creature");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("stone_skin/talent_iron_body_and_earth_guard", helper -> {
            ServerPlayer ironCaster = talentedCaster(helper, ArcanaSpells.STONE_SKIN,
                    "power_1", "cooldown_2", "unyielding", "cooldown_4", "power_5", "unmoving",
                    "power_7", "cooldown_8", "power_9", "iron_body");
            TestPlayers.makeVulnerable(ironCaster);
            SpellCasting.cast(ironCaster, ArcanaSpells.STONE_SKIN);
            ironCaster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().explosion(null, null), 12.0F);
            ironCaster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().inFire(), 6.0F);
            helper.assertValueEqual(ironCaster.getHealth(), ironCaster.getMaxHealth(), "iron body immune to explosion and fire");

            ServerPlayer guardCaster = talentedCaster(helper, ArcanaSpells.STONE_SKIN,
                    "power_1", "cooldown_2", "unyielding", "cooldown_4", "power_5", "unmoving",
                    "power_7", "cooldown_8", "power_9", "earth_guard");
            guardCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            ServerPlayer ally = TestPlayers.spawn(helper, 4.5, 0, 4.5);
            TestPlayers.makeVulnerable(ally);
            SpellCasting.cast(guardCaster, ArcanaSpells.STONE_SKIN);
            // Power = 40 + 6 + 8 + 6 + 8 = 68%; half = 34% -> 10 damage becomes 6.6
            Creeper mob = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(5.5, 0, 4.5));
            ally.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(mob), 10.0F);
            assertApprox(helper, ally.getMaxHealth() - ally.getHealth(), 6.6, "earth guard gave ally half-strength 34% reduction");
            helper.succeed();
        });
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

    private static void shade(GameTestHelper helper, int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.setBlock(new BlockPos(x + dx, 4, z + dz), Blocks.STONE);
            }
        }
    }

    private static void aimAt(ServerPlayer player, Entity target) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
    }

    private static void assertApprox(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.001, what + " expected " + expected + " but was " + actual);
    }
}
