package tc.magiccraft.gametest;

import java.util.List;
import java.util.Optional;
import java.util.Map;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.arcana.ArcanaSpells;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;

/** End-to-end tests for all 8 combat spells (Group 9) and every key-node talent option. */
final class CombatSpellGameTests {
    private static final int FLIGHT_TICKS = 10;

    private CombatSpellGameTests() {
    }

    static void register() {
        registerIncendio();
        registerGlacius();
        registerBombarda();
        registerDiffindo();
        registerDepulso();
        registerChainLightning();
        registerArcaneMissiles();
        registerLifeDrain();
        Map<Identifier, Item> arcanaMaterials = Map.of(
                ArcanaSpells.CHAIN_LIGHTNING, Items.LIGHTNING_ROD,
                ArcanaSpells.ARCANE_MISSILES, Items.AMETHYST_SHARD,
                ArcanaSpells.LIFE_DRAIN, Items.FERMENTED_SPIDER_EYE);
        SpellLearningGameTests.registerBookRecipes(arcanaMaterials);
    }

    private static void registerIncendio() {
        TcMagicGameTests.test("incendio/ignites_zombie_and_spares_blaze", helper -> {
            ServerPlayer caster = caster(helper, WizardingSpells.INCENDIO);
            shade(helper, 4, 0);
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 0, 0.5));
            zombie.setNoGravity(true);
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.AIR));
            aimAt(caster, zombie);
            SpellCasting.cast(caster, WizardingSpells.INCENDIO);

            ServerPlayer blazeCaster = caster(helper, WizardingSpells.INCENDIO);
            blazeCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            Blaze blaze = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(4.5, 0, 4.5));
            blaze.setNoGravity(true);
            aimAt(blazeCaster, blaze);
            SpellCasting.cast(blazeCaster, WizardingSpells.INCENDIO);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "zombie took fire damage");
                helper.assertTrue(zombie.getRemainingFireTicks() > 40, "zombie burning ~4s: " + zombie.getRemainingFireTicks());
                helper.assertValueEqual(blaze.getHealth(), blaze.getMaxHealth(), "blaze immune to fire spell damage");
                helper.assertTrue(blaze.getRemainingFireTicks() <= 0, "blaze does not catch fire");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("incendio/talent_combust_ignites_nearby", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.INCENDIO,
                    "power_1", "duration_2", "combust");
            Cow primary = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 0.5));
            Cow nearby = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 2.5));
            primary.setNoGravity(true);
            nearby.setNoGravity(true);
            aimAt(caster, primary);

            SpellCasting.cast(caster, WizardingSpells.INCENDIO);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(primary.getRemainingFireTicks() > 0, "primary ignited");
                helper.assertTrue(nearby.getRemainingFireTicks() > 0, "nearby within 2.5 blocks ignited");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("incendio/talent_ignite_block_lights_blocks", helper -> {
            floor(helper);
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.INCENDIO,
                    "power_1", "duration_2", "ignite_block");
            helper.setBlock(new BlockPos(3, 0, 0), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
            helper.setBlock(new BlockPos(3, 0, 2), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, false));
            helper.setBlock(new BlockPos(3, 0, -2), Blocks.TNT.defaultBlockState());
            helper.setBlock(new BlockPos(3, 0, -4), Blocks.STONE.defaultBlockState());

            caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(3.5, 0.25, 0.5)));
            SpellCasting.cast(caster, WizardingSpells.INCENDIO);
            resetCooldown(caster, WizardingSpells.INCENDIO);
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(3.5, 0.2, 2.5)));
            SpellCasting.cast(caster, WizardingSpells.INCENDIO);
            resetCooldown(caster, WizardingSpells.INCENDIO);
            aimAtBlock(helper, caster, new BlockPos(3, 0, -2));
            SpellCasting.cast(caster, WizardingSpells.INCENDIO);
            resetCooldown(caster, WizardingSpells.INCENDIO);
            aimAtBlock(helper, caster, new BlockPos(3, 0, -4));
            SpellCasting.cast(caster, WizardingSpells.INCENDIO);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(helper.getBlockState(new BlockPos(3, 0, 0)).getValue(BlockStateProperties.LIT), "campfire lit");
                helper.assertTrue(helper.getBlockState(new BlockPos(3, 0, 2)).getValue(BlockStateProperties.LIT), "candle lit");
                helper.assertTrue(helper.getBlockState(new BlockPos(3, 0, -2)).isAir(), "tnt ignited and removed");
                helper.assertTrue(helper.getBlockState(new BlockPos(3, 0, -3)).is(Blocks.FIRE), "fire placed on stone face");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("incendio/talent_scorch_boosts_spell_damage_on_burning", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.INCENDIO,
                    "cooldown_1", "duration_2", "combust", "range_4", "cooldown_5", "scorch");
            Cow burning = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 0.5));
            burning.setNoGravity(true);
            burning.setRemainingFireTicks(100);
            aimAt(caster, burning);

            // Base power 8.0 * 1.2 (scorch) = 9.6
            SpellCasting.cast(caster, WizardingSpells.INCENDIO);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                assertApprox(helper, burning.getMaxHealth() - burning.getHealth(), 9.6, "scorch boosted damage to 9.6");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("incendio/talent_fire_trail_places_and_expires", helper -> {
            floor(helper);
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.INCENDIO,
                    "cooldown_1", "duration_2", "combust", "range_4", "cooldown_5", "fire_trail");
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.5, 1.2, 0.5)));

            SpellCasting.cast(caster, WizardingSpells.INCENDIO);
            helper.runAfterDelay(6, () -> {
                boolean foundFire = false;
                for (int x = 1; x <= 6; x++) {
                    if (helper.getBlockState(new BlockPos(x, 0, 0)).is(Blocks.FIRE)) {
                        foundFire = true;
                        break;
                    }
                }
                helper.assertTrue(foundFire, "fire trail placed on floor along flight");
                helper.runAfterDelay(65, () -> {
                    for (int x = 1; x <= 6; x++) {
                        helper.assertFalse(helper.getBlockState(new BlockPos(x, 0, 0)).is(Blocks.FIRE),
                                "trail fire expired at x=" + x);
                    }
                    helper.succeed();
                });
            });
        });

        TcMagicGameTests.test("incendio/talent_triple_fireball_hits_fan_targets", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.INCENDIO,
                    "cooldown_1", "duration_2", "combust", "range_4", "cooldown_5", "fire_trail",
                    "duration_7", "speed_8", "cooldown_9", "triple_fireball");
            Cow center = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(6.5, 0, 0.5));
            Cow left = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(6.5, 0, -0.8));
            Cow right = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(6.5, 0, 1.8));
            for (Cow cow : List.of(center, left, right)) {
                cow.setNoGravity(true);
            }
            aimAt(caster, center);

            SpellCasting.cast(caster, WizardingSpells.INCENDIO);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                assertApprox(helper, center.getMaxHealth() - center.getHealth(), 4.8, "center took 60% of 8.0");
                assertApprox(helper, left.getMaxHealth() - left.getHealth(), 4.8, "left took 60% of 8.0");
                assertApprox(helper, right.getMaxHealth() - right.getHealth(), 4.8, "right took 60% of 8.0");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("incendio/talent_detonate_explodes_burning_and_extinguishes", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.INCENDIO,
                    "cooldown_1", "duration_2", "combust", "range_4", "cooldown_5", "fire_trail",
                    "duration_7", "speed_8", "cooldown_9", "detonate");
            Creeper burning = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.5));
            Creeper bystander = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 2.5));
            burning.setNoGravity(true);
            bystander.setNoGravity(true);
            burning.setRemainingFireTicks(100);
            aimAt(caster, burning);

            SpellCasting.cast(caster, WizardingSpells.INCENDIO);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                assertApprox(helper, burning.getMaxHealth() - burning.getHealth(), 12.0, "primary burning target took 150%");
                assertApprox(helper, bystander.getMaxHealth() - bystander.getHealth(), 12.0, "bystander within 3 blocks took 150%");
                helper.assertTrue(burning.getRemainingFireTicks() <= 0, "detonate extinguished target fire");
                helper.succeed();
            });
        });
    }

    private static void registerGlacius() {
        TcMagicGameTests.test("glacius/slows_normal_and_spares_wither_slow", helper -> {
            ServerPlayer caster = caster(helper, WizardingSpells.GLACIUS);
            Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 0.5));
            cow.setNoGravity(true);
            aimAt(caster, cow);
            SpellCasting.cast(caster, WizardingSpells.GLACIUS);

            ServerPlayer bossCaster = caster(helper, WizardingSpells.GLACIUS);
            bossCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            WitherBoss wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(4.5, 0, -4.5));
            wither.setNoGravity(true);
            aimAt(bossCaster, wither);
            SpellCasting.cast(bossCaster, WizardingSpells.GLACIUS);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                assertApprox(helper, cow.getMaxHealth() - cow.getHealth(), 7.0, "cow took 7 damage");
                helper.assertTrue(cow.hasEffect(MobEffects.SLOWNESS), "cow slowed");
                helper.assertValueEqual(cow.getEffect(MobEffects.SLOWNESS).getAmplifier(), 1, "slowness II");
                helper.assertTrue(wither.getHealth() < wither.getMaxHealth(), "wither took damage");
                helper.assertFalse(wither.hasEffect(MobEffects.SLOWNESS), "wither immune to slowness");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("glacius/talent_freeze_and_shatter", helper -> {
            ServerPlayer freezeCaster = talentedCaster(helper, WizardingSpells.GLACIUS,
                    "duration_1", "cooldown_2", "freeze");
            Cow frozenCow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 0.5));
            frozenCow.setNoGravity(true);
            aimAt(freezeCaster, frozenCow);
            SpellCasting.cast(freezeCaster, WizardingSpells.GLACIUS);

            ServerPlayer shatterCaster = talentedCaster(helper, WizardingSpells.GLACIUS,
                    "duration_1", "cooldown_2", "shatter");
            shatterCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            Creeper chilledTarget = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 4.5));
            chilledTarget.setNoGravity(true);
            chilledTarget.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.SLOWNESS, 100, 0));
            aimAt(shatterCaster, chilledTarget);
            SpellCasting.cast(shatterCaster, WizardingSpells.GLACIUS);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(frozenCow.hasEffect(MagicEffects.FROZEN), "frozen effect applied");
                helper.assertValueEqual(frozenCow.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.0, "movement locked");
                assertApprox(helper, chilledTarget.getMaxHealth() - chilledTarget.getHealth(), 10.5, "shatter +50% on chilled target");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("glacius/talent_frost_nova_and_ice_form", helper -> {
            floor(helper);
            ServerPlayer novaCaster = talentedCaster(helper, WizardingSpells.GLACIUS,
                    "duration_1", "cooldown_2", "freeze", "range_4", "duration_5", "frost_nova");
            Cow target = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 0.5));
            Cow near = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 2.8));
            target.setNoGravity(true);
            near.setNoGravity(true);
            aimAt(novaCaster, target);
            SpellCasting.cast(novaCaster, WizardingSpells.GLACIUS);

            ServerPlayer iceCaster = talentedCaster(helper, WizardingSpells.GLACIUS,
                    "duration_1", "cooldown_2", "freeze", "range_4", "duration_5", "ice_form");
            iceCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            helper.setBlock(new BlockPos(5, -1, -6), Blocks.WATER.defaultBlockState());
            helper.setBlock(new BlockPos(5, -1, -4), Blocks.LAVA.defaultBlockState());
            helper.setBlock(new BlockPos(6, -1, -5), Blocks.LAVA.defaultBlockState().setValue(BlockStateProperties.LEVEL, 4));
            helper.setBlock(new BlockPos(5, 0, -5), Blocks.STONE);
            aimAtBlock(helper, iceCaster, new BlockPos(5, 0, -5));
            SpellCasting.cast(iceCaster, WizardingSpells.GLACIUS);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(near.hasEffect(MobEffects.SLOWNESS), "frost nova slowed nearby cow");
                helper.assertTrue(helper.getBlockState(new BlockPos(5, -1, -6)).is(Blocks.ICE), "water froze to ice");
                helper.assertTrue(helper.getBlockState(new BlockPos(5, -1, -4)).is(Blocks.OBSIDIAN), "lava source turned to obsidian");
                helper.assertTrue(helper.getBlockState(new BlockPos(6, -1, -5)).is(Blocks.COBBLESTONE), "flowing lava turned to cobble");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("glacius/talent_encase_ice_and_ice_armor", helper -> {
            ServerPlayer encaseCaster = talentedCaster(helper, WizardingSpells.GLACIUS,
                    "duration_1", "cooldown_2", "freeze", "range_4", "duration_5", "frost_nova",
                    "cooldown_7", "power_8", "deep_chill", "encase_ice");
            IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 0.5));
            golem.setNoGravity(true);
            golem.setHealth(18.0F);
            aimAt(encaseCaster, golem);
            SpellCasting.cast(encaseCaster, WizardingSpells.GLACIUS);

            ServerPlayer armorCaster = talentedCaster(helper, WizardingSpells.GLACIUS,
                    "duration_1", "cooldown_2", "freeze", "range_4", "duration_5", "frost_nova",
                    "cooldown_7", "power_8", "cooldown_9", "ice_armor");
            armorCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            armorCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(4.5, 1.0, 4.5)));
            SpellCasting.cast(armorCaster, WizardingSpells.GLACIUS);
            helper.assertValueEqual(armorCaster.getAbsorptionAmount(), 6.0F, "ice armor granted 6 absorption");

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(golem.hasEffect(MobEffects.SLOWNESS), "deep chill slowed");
                helper.assertValueEqual(golem.getEffect(MobEffects.SLOWNESS).getAmplifier(), 2, "deep chill slowness III");
                helper.assertTrue(golem.hasEffect(MagicEffects.STUNNED), "encased golem below 25% HP");
                float before = golem.getHealth();
                golem.invulnerableTime = 0;
                golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 3.0F);
                assertApprox(helper, before - golem.getHealth(), 6.0, "encased target took 2x next hit (3 -> 6)");
                helper.succeed();
            });
        });
    }

    private static void registerBombarda() {
        TcMagicGameTests.test("bombarda/area_damage_without_breaking_blocks_or_items", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, WizardingSpells.BOMBARDA);
            Creeper c1 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.5));
            Creeper c2 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 2.0));
            Creeper c3 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(5.5, 0, -0.5));
            for (Creeper c : List.of(c1, c2, c3)) {
                c.setNoGravity(true);
            }
            helper.setBlock(new BlockPos(5, 0, 0), Blocks.OAK_PLANKS);
            ItemEntity drop = helper.spawnItem(Items.DIAMOND, new Vec3(4.5, 0.5, 1.5));
            aimAt(caster, c1);

            SpellCasting.cast(caster, WizardingSpells.BOMBARDA);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                assertApprox(helper, c1.getMaxHealth() - c1.getHealth(), 14.0, "c1 took 14 blast damage");
                assertApprox(helper, c2.getMaxHealth() - c2.getHealth(), 14.0, "c2 took 14 blast damage");
                assertApprox(helper, c3.getMaxHealth() - c3.getHealth(), 14.0, "c3 took 14 blast damage");
                helper.assertTrue(c2.getDeltaMovement().z > 0.2, "c2 pushed outward");
                helper.assertTrue(helper.getBlockState(new BlockPos(5, 0, 0)).is(Blocks.OAK_PLANKS), "planks intact");
                helper.assertTrue(drop.isAlive(), "item drop unharmed");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("bombarda/talent_demolish_and_shockwave", helper -> {
            floor(helper);
            ServerPlayer demoCaster = talentedCaster(helper, WizardingSpells.BOMBARDA,
                    "radius_1", "cooldown_2", "demolish");
            helper.setBlock(new BlockPos(4, 0, 0), Blocks.OAK_PLANKS);
            helper.setBlock(new BlockPos(4, 1, 0), Blocks.OAK_PLANKS);
            aimAtBlock(helper, demoCaster, new BlockPos(4, 0, 0));
            SpellCasting.cast(demoCaster, WizardingSpells.BOMBARDA);

            ServerPlayer waveCaster = talentedCaster(helper, WizardingSpells.BOMBARDA,
                    "radius_1", "cooldown_2", "shockwave");
            waveCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 5.5)));
            Creeper target = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 5.5));
            target.setNoGravity(true);
            aimAt(waveCaster, target);
            SpellCasting.cast(waveCaster, WizardingSpells.BOMBARDA);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(helper.getBlockState(new BlockPos(4, 0, 0)).isAir(), "demolish broke oak planks");
                helper.assertTrue(target.hasEffect(MagicEffects.STUNNED), "shockwave stunned target");
                helper.assertTrue(target.getDeltaMovement().horizontalDistance() > 0.5, "shockwave strong knockback");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("bombarda/talent_shrapnel_and_blast_jump", helper -> {
            ServerPlayer caster = talentedCaster(helper, WizardingSpells.BOMBARDA,
                    "radius_1", "cooldown_2", "shockwave", "cooldown_4", "radius_5", "shrapnel");
            Creeper inner = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.5));
            Creeper outer = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 2.7));
            inner.setNoGravity(true);
            outer.setNoGravity(true);
            aimAt(caster, inner);
            SpellCasting.cast(caster, WizardingSpells.BOMBARDA);

            ServerPlayer jumpCaster = talentedCaster(helper, WizardingSpells.BOMBARDA,
                    "radius_1", "cooldown_2", "shockwave", "cooldown_4", "radius_5", "blast_jump");
            jumpCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            TestPlayers.makeVulnerable(jumpCaster);
            helper.setBlock(new BlockPos(2, 0, -5), Blocks.STONE);
            aimAtBlock(helper, jumpCaster, new BlockPos(2, 0, -5));
            SpellCasting.cast(jumpCaster, WizardingSpells.BOMBARDA);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                assertApprox(helper, inner.getMaxHealth() - inner.getHealth(), 19.6, "shrapnel +40% near center");
                assertApprox(helper, outer.getMaxHealth() - outer.getHealth(), 14.0, "outer ring takes base 14.0");
                helper.assertValueEqual(jumpCaster.getHealth(), jumpCaster.getMaxHealth(), "blast jump takes no self damage");
                helper.assertTrue(jumpCaster.getDeltaMovement().y > 0.3, "blast jump launched caster");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("bombarda/talent_cluster_and_implosion", helper -> {
            floor(helper);
            ServerPlayer clusterCaster = talentedCaster(helper, WizardingSpells.BOMBARDA,
                    "radius_1", "cooldown_2", "demolish", "cooldown_4", "radius_5", "shrapnel",
                    "cooldown_7", "radius_8", "range_9", "cluster");
            IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 0.5));
            aimAt(clusterCaster, target);
            SpellCasting.cast(clusterCaster, WizardingSpells.BOMBARDA);

            ServerPlayer implosionCaster = talentedCaster(helper, WizardingSpells.BOMBARDA,
                    "radius_1", "cooldown_2", "shockwave", "cooldown_4", "radius_5", "shrapnel",
                    "cooldown_7", "radius_8", "range_9", "implosion");
            implosionCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -5.5)));
            Creeper far = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, -2.0));
            Creeper anchor = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, -5.5));
            far.setNoGravity(true);
            anchor.setNoGravity(true);
            aimAt(implosionCaster, anchor);
            SpellCasting.cast(implosionCaster, WizardingSpells.BOMBARDA);

            helper.runAfterDelay(20, () -> {
                // Main hit 19.6 (shrapnel) + at least one cluster hit 7.0 (or 9.8) -> > 20.0
                helper.assertTrue(target.getMaxHealth() - target.getHealth() > 20.0F,
                        "cluster dealt secondary blast damage: " + (target.getMaxHealth() - target.getHealth()));
                helper.assertTrue(anchor.getHealth() < anchor.getMaxHealth(), "implosion detonated after delay");
                helper.assertTrue(far.getZ() < -2.3 || far.getHealth() < far.getMaxHealth(), "implosion pulled far target inward");
                helper.succeed();
            });
        });
    }

    private static void registerDiffindo() {
        TcMagicGameTests.test("diffindo/hits_ray_blocked_by_wall_and_protego", helper -> {
            ServerPlayer caster = caster(helper, WizardingSpells.DIFFINDO);
            Creeper open = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(6.5, 0, 0.5));
            open.setNoGravity(true);
            aimAt(caster, open);
            SpellCasting.cast(caster, WizardingSpells.DIFFINDO);
            assertApprox(helper, open.getMaxHealth() - open.getHealth(), 10.0, "instant 10 damage");

            resetCooldown(caster, WizardingSpells.DIFFINDO);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            helper.setBlock(new BlockPos(3, 0, 4), Blocks.STONE);
            helper.setBlock(new BlockPos(3, 1, 4), Blocks.STONE);
            Creeper behindWall = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(6.5, 0, 4.5));
            behindWall.setNoGravity(true);
            aimAt(caster, behindWall);
            SpellCasting.cast(caster, WizardingSpells.DIFFINDO);
            helper.assertValueEqual(behindWall.getHealth(), behindWall.getMaxHealth(), "blocked by wall");

            resetCooldown(caster, WizardingSpells.DIFFINDO);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            ServerPlayer shielded = caster(helper, WizardingSpells.PROTEGO);
            shielded.snapTo(helper.absoluteVec(new Vec3(4.5, 0, -4.5)));
            TestPlayers.makeVulnerable(shielded);
            SpellCasting.pressUse(shielded);
            aimAt(caster, shielded);
            SpellCasting.cast(caster, WizardingSpells.DIFFINDO);
            helper.assertValueEqual(shielded.getHealth(), shielded.getMaxHealth(), "blocked by protego");
            helper.succeed();
        });

        TcMagicGameTests.test("diffindo/cuts_leaves_crops_shears_sheep_and_respects_adventure", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, WizardingSpells.DIFFINDO);
            Sheep sheep = helper.spawnWithNoFreeWill(EntityType.SHEEP, new Vec3(4.5, 0, 0.5));
            sheep.setColor(DyeColor.WHITE);
            sheep.setSheared(false);
            aimAt(caster, sheep);
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.DIFFINDO), CastResult.SUCCESS, "base shear cast");
            helper.assertTrue(sheep.isSheared(), "base diffindo sheared sheep");
            helper.assertValueEqual(sheep.getHealth(), sheep.getMaxHealth(), "shearing deals no damage");

            resetCooldown(caster, WizardingSpells.DIFFINDO);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            helper.setBlock(new BlockPos(4, 1, 4), Blocks.OAK_LEAVES);
            helper.setBlock(new BlockPos(5, 1, 5), Blocks.COBWEB);
            helper.setBlock(new BlockPos(4, 0, 4), Blocks.OAK_LOG);
            aimAtBlock(helper, caster, new BlockPos(4, 1, 4));
            SpellCasting.cast(caster, WizardingSpells.DIFFINDO);
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 1, 4)).isAir(), "base cut leaves");
            helper.assertTrue(helper.getBlockState(new BlockPos(5, 1, 5)).isAir(), "base cut cobweb in 3x3x3");
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 0, 4)).is(Blocks.OAK_LOG), "log remained untouched");

            resetCooldown(caster, WizardingSpells.DIFFINDO);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            helper.setBlock(new BlockPos(4, 0, -4), Blocks.FARMLAND);
            helper.setBlock(new BlockPos(4, 0, -3), Blocks.FARMLAND);
            CropBlock wheat = (CropBlock) Blocks.WHEAT;
            helper.setBlock(new BlockPos(4, 1, -4), wheat.getStateForAge(wheat.getMaxAge()));
            helper.setBlock(new BlockPos(4, 1, -3), wheat.getStateForAge(2));
            aimAtBlock(helper, caster, new BlockPos(4, 1, -4));
            SpellCasting.cast(caster, WizardingSpells.DIFFINDO);
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 1, -4)).isAir(), "mature wheat harvested");
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 1, -3)).is(Blocks.WHEAT), "immature wheat preserved");

            resetCooldown(caster, WizardingSpells.DIFFINDO);
            helper.setBlock(new BlockPos(4, 2, -4), Blocks.OAK_LEAVES);
            caster.setGameMode(GameType.ADVENTURE);
            aimAtBlock(helper, caster, new BlockPos(4, 2, -4));
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.DIFFINDO), CastResult.NO_TARGET, "adventure fails cutting");
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, -4)).is(Blocks.OAK_LEAVES), "adventure leaves intact");
            helper.succeed();
        });

        TcMagicGameTests.test("diffindo/talent_harvest_and_bleed", helper -> {
            ServerPlayer harvestCaster = talentedCaster(helper, WizardingSpells.DIFFINDO,
                    "cooldown_1", "range_2", "harvest");
            harvestCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            helper.setBlock(new BlockPos(4, 1, 4), Blocks.OAK_LEAVES);
            helper.setBlock(new BlockPos(6, 1, 6), Blocks.COBWEB);
            aimAtBlock(helper, harvestCaster, new BlockPos(4, 1, 4));
            SpellCasting.cast(harvestCaster, WizardingSpells.DIFFINDO);
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 1, 4)).isAir(), "harvest cut center leaves");
            helper.assertTrue(helper.getBlockState(new BlockPos(6, 1, 6)).isAir(), "harvest 5x5x5 reached offset +2");
            helper.assertTrue(harvestCaster.getInventory().countItem(Items.OAK_LEAVES) >= 1, "harvest placed leaves drop directly in inventory");
            helper.assertTrue(harvestCaster.getInventory().countItem(Items.COBWEB) >= 1, "harvest placed cobweb drop directly in inventory");

            resetCooldown(harvestCaster, WizardingSpells.DIFFINDO);
            harvestCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 0.5)));
            Sheep sheep = helper.spawnWithNoFreeWill(EntityType.SHEEP, new Vec3(4.5, 0, 0.5));
            sheep.setColor(DyeColor.WHITE);
            sheep.setSheared(false);
            aimAt(harvestCaster, sheep);
            SpellCasting.cast(harvestCaster, WizardingSpells.DIFFINDO);
            helper.assertTrue(sheep.isSheared(), "harvest sheared sheep");
            helper.assertTrue(harvestCaster.getInventory().countItem(Items.WHITE_WOOL) >= 1, "harvest placed wool directly in inventory");

            ServerPlayer bleedCaster = talentedCaster(helper, WizardingSpells.DIFFINDO,
                    "cooldown_1", "range_2", "bleed");
            bleedCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, -4.5));
            aimAt(bleedCaster, golem);
            SpellCasting.cast(bleedCaster, WizardingSpells.DIFFINDO);
            helper.runAfterDelay(85, () -> {
                assertApprox(helper, golem.getMaxHealth() - golem.getHealth(), 14.0, "10 base + 4 bleed ticks = 14");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("diffindo/talent_armor_pierce_cleave_and_precision_crit", helper -> {
            ServerPlayer normalCaster = caster(helper, WizardingSpells.DIFFINDO);
            Creeper armoredNormal = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.5));
            equipFullIron(armoredNormal);
            aimAt(normalCaster, armoredNormal);
            SpellCasting.cast(normalCaster, WizardingSpells.DIFFINDO);
            float normalDamage = armoredNormal.getMaxHealth() - armoredNormal.getHealth();

            ServerPlayer pierceCaster = talentedCaster(helper, WizardingSpells.DIFFINDO,
                    "cooldown_1", "range_2", "bleed", "cooldown_4", "power_5", "armor_pierce");
            pierceCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            Creeper armoredPierce = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 4.5));
            equipFullIron(armoredPierce);
            aimAt(pierceCaster, armoredPierce);
            SpellCasting.cast(pierceCaster, WizardingSpells.DIFFINDO);
            float pierceDamage = armoredPierce.getMaxHealth() - armoredPierce.getHealth();
            helper.assertTrue(pierceDamage > normalDamage, "armor pierce dealt more (" + pierceDamage + " vs " + normalDamage + ")");

            ServerPlayer cleaveCaster = talentedCaster(helper, WizardingSpells.DIFFINDO,
                    "cooldown_1", "range_2", "bleed", "cooldown_4", "power_5", "cleave",
                    "range_7", "cooldown_8", "precision_crit");
            cleaveCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            cleaveCaster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.85);
            Creeper sideA = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, -6.0));
            Creeper sideB = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, -3.0));
            cleaveCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(4.5, 1.0, -4.5)));
            SpellCasting.cast(cleaveCaster, WizardingSpells.DIFFINDO);
            // Base (10 + 2) * 0.7 = 8.4; guaranteed crit (0.85 + 0.15 = 1.0) -> 12.6
            assertApprox(helper, sideA.getMaxHealth() - sideA.getHealth(), 12.6, "cleave + precision crit hit sideA");
            assertApprox(helper, sideB.getMaxHealth() - sideB.getHealth(), 12.6, "cleave + precision crit hit sideB");
            helper.succeed();
        });

        TcMagicGameTests.test("diffindo/talent_execute_and_fell_tree", helper -> {
            ServerPlayer executeCaster = talentedCaster(helper, WizardingSpells.DIFFINDO,
                    "cooldown_1", "range_2", "bleed", "cooldown_4", "power_5", "armor_pierce",
                    "range_7", "cooldown_8", "power_9", "execute");
            executeCaster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            IronGolem lowHp = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 0.5));
            lowHp.setHealth(28.0F);
            aimAt(executeCaster, lowHp);
            SpellCasting.cast(executeCaster, WizardingSpells.DIFFINDO);
            // Base 10 + 2 (power_5) + 2 (power_9) = 14.0; execute * 2 = 28
            assertApprox(helper, 28.0F - lowHp.getHealth(), 28.0, "execute doubled damage below 30% HP");

            ServerPlayer treeCaster = talentedCaster(helper, WizardingSpells.DIFFINDO,
                    "cooldown_1", "range_2", "bleed", "cooldown_4", "power_5", "armor_pierce",
                    "range_7", "cooldown_8", "precision_crit", "fell_tree");
            treeCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            for (int y = 0; y < 4; y++) {
                helper.setBlock(new BlockPos(4, y, 4), Blocks.OAK_LOG);
            }
            aimAtBlock(helper, treeCaster, new BlockPos(4, 0, 4));
            SpellCasting.cast(treeCaster, WizardingSpells.DIFFINDO);
            for (int y = 0; y < 4; y++) {
                helper.assertTrue(helper.getBlockState(new BlockPos(4, y, 4)).isAir(), "felled log y=" + y);
            }
            helper.succeed();
        });
    }

    private static void registerDepulso() {
        TcMagicGameTests.test("depulso/pushes_and_damages_ahead_respecting_immunity", helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, WizardingSpells.DEPULSO);
            Creeper a1 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.0));
            Creeper a2 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 1.0));
            Creeper behind = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(-3.5, 0, 0.5));
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.5, 1.0, 0.5)));

            SpellCasting.cast(caster, WizardingSpells.DEPULSO);
            helper.assertTrue(a1.getDeltaMovement().x > 0.5, "pushed ahead 1");
            helper.assertTrue(a2.getDeltaMovement().x > 0.5, "pushed ahead 2");
            assertApprox(helper, a1.getMaxHealth() - a1.getHealth(), 4.0, "depulso dealt 4 impact damage");
            assertApprox(helper, a2.getMaxHealth() - a2.getHealth(), 4.0, "depulso dealt 4 impact damage to a2");
            helper.assertValueEqual(behind.getDeltaMovement().x, 0.0, "behind untouched");
            helper.assertValueEqual(behind.getHealth(), behind.getMaxHealth(), "behind undamaged");

            resetCooldown(caster, WizardingSpells.DEPULSO);
            caster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            WitherBoss wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(4.5, 0, -4.5));
            wither.setNoAi(true);
            wither.setNoGravity(true);
            aimAt(caster, wither);
            SpellCasting.cast(caster, WizardingSpells.DEPULSO);
            helper.assertTrue(wither.getHealth() < wither.getMaxHealth(), "control-immune wither took impact damage");
            helper.assertValueEqual(wither.getDeltaMovement().x, 0.0, "control-immune wither not pushed");
            helper.succeed();
        });

        TcMagicGameTests.test("depulso/talent_slam_impact_and_disperse", helper -> {
            floor(helper);
            ServerPlayer slamCaster = talentedCaster(helper, WizardingSpells.DEPULSO,
                    "cooldown_1", "range_2", "slam_impact");
            helper.setBlock(new BlockPos(6, 0, 0), Blocks.STONE);
            helper.setBlock(new BlockPos(6, 1, 0), Blocks.STONE);
            Creeper mob = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(5.0, 0, 0.5));
            aimAt(slamCaster, mob);
            SpellCasting.cast(slamCaster, WizardingSpells.DEPULSO);

            ServerPlayer disperseCaster = talentedCaster(helper, WizardingSpells.DEPULSO,
                    "cooldown_1", "range_2", "disperse");
            disperseCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            ItemEntity drop = helper.spawnItem(Items.ARROW, new Vec3(3.5, 0.5, 4.5));
            Arrow arrow = new Arrow(helper.getLevel(), helper.absoluteVec(new Vec3(3.5, 1.0, 4.5)).x,
                    helper.absoluteVec(new Vec3(3.5, 1.0, 4.5)).y,
                    helper.absoluteVec(new Vec3(3.5, 1.0, 4.5)).z, new ItemStack(Items.ARROW), null);
            helper.getLevel().addFreshEntity(arrow);
            disperseCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.5, 1.0, 4.5)));
            SpellCasting.cast(disperseCaster, WizardingSpells.DEPULSO);

            helper.assertTrue(drop.getDeltaMovement().x > 0.5, "disperse pushed item");
            helper.assertTrue(arrow.getDeltaMovement().x > 0.5, "disperse pushed arrow");
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(mob.getHealth() < mob.getMaxHealth(), "slam impact dealt wall damage");
                helper.assertTrue(mob.hasEffect(MagicEffects.STUNNED), "slam impact stunned target");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("depulso/talent_launch_up_and_recoil", helper -> {
            floor(helper);
            ServerPlayer launchCaster = talentedCaster(helper, WizardingSpells.DEPULSO,
                    "cooldown_1", "range_2", "disperse", "radius_4", "impact_damage_5", "launch_up");
            Creeper mob = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 0.5));
            aimAt(launchCaster, mob);
            SpellCasting.cast(launchCaster, WizardingSpells.DEPULSO);
            helper.assertTrue(mob.getDeltaMovement().y >= 0.6, "launch_up threw target upward");

            ServerPlayer recoilCaster = talentedCaster(helper, WizardingSpells.DEPULSO,
                    "cooldown_1", "range_2", "disperse", "radius_4", "impact_damage_5", "recoil");
            recoilCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            recoilCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.5, 1.0, 4.5)));
            SpellCasting.cast(recoilCaster, WizardingSpells.DEPULSO);
            helper.assertTrue(recoilCaster.getDeltaMovement().x < -0.8, "recoil pushed caster backward");
            helper.succeed();
        });

        TcMagicGameTests.test("depulso/talent_shockwave_ring_and_battering_ram", helper -> {
            floor(helper);
            ServerPlayer ringCaster = talentedCaster(helper, WizardingSpells.DEPULSO,
                    "cooldown_1", "range_2", "disperse", "radius_4", "impact_damage_5", "launch_up",
                    "cooldown_7", "power_8", "cooldown_9", "shockwave_ring");
            Creeper behind = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(-3.5, 0, 0.5));
            ringCaster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.5, 1.0, 0.5)));
            SpellCasting.cast(ringCaster, WizardingSpells.DEPULSO);
            helper.assertTrue(behind.getDeltaMovement().x < -0.5, "shockwave ring pushed target behind caster");

            ServerPlayer ramCaster = talentedCaster(helper, WizardingSpells.DEPULSO,
                    "cooldown_1", "range_2", "disperse", "radius_4", "impact_damage_5", "launch_up",
                    "cooldown_7", "power_8", "cooldown_9", "battering_ram");
            ramCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            Creeper main = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 4.5));
            Creeper side = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 6.0));
            aimAt(ramCaster, main);
            SpellCasting.cast(ramCaster, WizardingSpells.DEPULSO);
            assertApprox(helper, main.getMaxHealth() - main.getHealth(), 13.0, "5 impact + 8 battering ram = 13 damage");
            helper.assertValueEqual(side.getHealth(), side.getMaxHealth(), "battering ram only hits single target");
            helper.succeed();
        });
    }

    private static void registerChainLightning() {
        TcMagicGameTests.test("chain_lightning/bounces_three_targets_with_decay", helper -> {
            ServerPlayer caster = caster(helper, ArcanaSpells.CHAIN_LIGHTNING);
            Creeper c1 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 0.5));
            Creeper c2 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 3.5));
            Creeper c3 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(6.5, 0, 3.5));
            Creeper c4 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(6.5, 0, 6.5));
            for (Creeper c : List.of(c1, c2, c3, c4)) {
                c.setNoGravity(true);
            }
            aimAt(caster, c1);
            SpellCasting.cast(caster, ArcanaSpells.CHAIN_LIGHTNING);

            assertApprox(helper, c1.getMaxHealth() - c1.getHealth(), 9.0, "1st target 9.0");
            assertApprox(helper, c2.getMaxHealth() - c2.getHealth(), 7.2, "2nd target 7.2");
            assertApprox(helper, c3.getMaxHealth() - c3.getHealth(), 5.76, "3rd target 5.76");
            assertApprox(helper, c4.getMaxHealth() - c4.getHealth(), 4.608, "4th target 4.608");

            ServerPlayer soloCaster = caster(helper, ArcanaSpells.CHAIN_LIGHTNING);
            soloCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -5.5)));
            Creeper solo = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, -5.5));
            aimAt(soloCaster, solo);
            SpellCasting.cast(soloCaster, ArcanaSpells.CHAIN_LIGHTNING);
            assertApprox(helper, solo.getMaxHealth() - solo.getHealth(), 9.0, "solo target hit once");
            helper.succeed();
        });

        TcMagicGameTests.test("chain_lightning/talent_paralyze_and_overload", helper -> {
            ServerPlayer paralyzeCaster = talentedCaster(helper, ArcanaSpells.CHAIN_LIGHTNING,
                    "bounces_1", "cooldown_2", "paralyze");
            Creeper c1 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 0.5));
            c1.setNoGravity(true);
            aimAt(paralyzeCaster, c1);
            SpellCasting.cast(paralyzeCaster, ArcanaSpells.CHAIN_LIGHTNING);
            helper.assertTrue(c1.hasEffect(MobEffects.SLOWNESS), "paralyze slowed");

            ServerPlayer victim = TestPlayers.spawn(helper, 4.5, 0, 0.5);
            TestPlayers.makeVulnerable(victim);
            c1.doHurtTarget(helper.getLevel(), victim);
            victim.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(c1), 4.0F);
            helper.assertValueEqual(victim.getHealth(), victim.getMaxHealth(), "paralyzed mob attack canceled");

            ServerPlayer overloadCaster = talentedCaster(helper, ArcanaSpells.CHAIN_LIGHTNING,
                    "bounces_1", "cooldown_2", "overload");
            overloadCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            Creeper o1 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 4.5));
            Creeper o2 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 6.5));
            o1.setNoGravity(true);
            o2.setNoGravity(true);
            aimAt(overloadCaster, o1);
            SpellCasting.cast(overloadCaster, ArcanaSpells.CHAIN_LIGHTNING);
            assertApprox(helper, o1.getMaxHealth() - o1.getHealth(), 9.0, "overload 1st 9.0");
            assertApprox(helper, o2.getMaxHealth() - o2.getHealth(), 9.0, "overload 2nd full 9.0");
            helper.succeed();
        });

        TcMagicGameTests.test("chain_lightning/talent_conductive_and_circuit", helper -> {
            ServerPlayer condCaster = talentedCaster(helper, ArcanaSpells.CHAIN_LIGHTNING,
                    "bounces_1", "cooldown_2", "overload", "radius_4", "bounces_5", "conductive");
            condCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -5.5)));
            Creeper wet = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, -5.5));
            helper.setBlock(new BlockPos(3, 0, -6), Blocks.WATER);
            wet.setNoGravity(true);
            aimAt(condCaster, wet);
            SpellCasting.cast(condCaster, ArcanaSpells.CHAIN_LIGHTNING);
            assertApprox(helper, wet.getMaxHealth() - wet.getHealth(), 13.5, "conductive +50% in water (9 -> 13.5)");

            ServerPlayer circuitCaster = talentedCaster(helper, ArcanaSpells.CHAIN_LIGHTNING,
                    "bounces_1", "cooldown_2", "overload", "radius_4", "bounces_5", "circuit");
            circuitCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            Creeper a = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 4.5));
            Creeper b = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 6.5));
            a.setNoGravity(true);
            b.setNoGravity(true);
            aimAt(circuitCaster, a);
            SpellCasting.cast(circuitCaster, ArcanaSpells.CHAIN_LIGHTNING);
            // With bounces = 5 (3 + 1 + 1), overload keeps 9.0, A and B each get hit twice = 18.0 damage
            assertApprox(helper, a.getMaxHealth() - a.getHealth(), 18.0, "circuit bounced back to A (2 hits)");
            assertApprox(helper, b.getMaxHealth() - b.getHealth(), 18.0, "circuit hit B twice");
            helper.succeed();
        });

        TcMagicGameTests.test("chain_lightning/talent_thunderstrike_and_static_field", helper -> {
            floor(helper);
            helper.setBlock(new BlockPos(4, -1, 0), Blocks.OAK_PLANKS);
            ServerPlayer strikeCaster = talentedCaster(helper, ArcanaSpells.CHAIN_LIGHTNING,
                    "bounces_1", "cooldown_2", "overload", "radius_4", "bounces_5", "conductive",
                    "cooldown_7", "range_8", "cooldown_9", "thunderstrike");
            IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 0.5));
            aimAt(strikeCaster, golem);
            SpellCasting.cast(strikeCaster, ArcanaSpells.CHAIN_LIGHTNING);
            // Iron golem is weak to lightning (1.5x): (9.0 + 13.5) * 1.5 = 33.75
            assertApprox(helper, golem.getMaxHealth() - golem.getHealth(), 33.75, "9.0 chain + 13.5 thunderstrike with 1.5x lightning weakness");
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 0, 0)).isAir(), "thunderstrike did not ignite planks");

            ServerPlayer fieldCaster = talentedCaster(helper, ArcanaSpells.CHAIN_LIGHTNING,
                    "bounces_1", "cooldown_2", "overload", "radius_4", "bounces_5", "conductive",
                    "cooldown_7", "range_8", "cooldown_9", "static_field");
            fieldCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            IronGolem carrier = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 4.5));
            aimAt(fieldCaster, carrier);
            SpellCasting.cast(fieldCaster, ArcanaSpells.CHAIN_LIGHTNING);
            Creeper laterEnemy = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 5.8));
            helper.runAfterDelay(25, () -> {
                assertApprox(helper, laterEnemy.getMaxHealth() - laterEnemy.getHealth(), 2.0, "static field shocked nearby hostile");
                helper.succeed();
            });
        });
    }

    private static void registerArcaneMissiles() {
        TcMagicGameTests.test("arcane_missiles/full_channel_early_release_and_no_target", helper -> {
            ServerPlayer noTarget = caster(helper, ArcanaSpells.ARCANE_MISSILES);
            noTarget.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.5, 1.0, 0.5)));
            helper.assertValueEqual(SpellCasting.cast(noTarget, ArcanaSpells.ARCANE_MISSILES), CastResult.NO_TARGET, "no target fails");
            helper.assertValueEqual(CastingGameTests.cooldown(noTarget, ArcanaSpells.ARCANE_MISSILES), 0L, "no cooldown on fail");

            ServerPlayer earlyCaster = caster(helper, ArcanaSpells.ARCANE_MISSILES);
            earlyCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            MagicData.update(earlyCaster, data -> data.withSelected(Optional.of(ArcanaSpells.ARCANE_MISSILES)));
            IronGolem earlyTarget = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 4.5));
            aimAt(earlyCaster, earlyTarget);
            helper.assertValueEqual(SpellCasting.pressUse(earlyCaster), CastResult.SUCCESS, "start early channel");

            ServerPlayer fullCaster = caster(helper, ArcanaSpells.ARCANE_MISSILES);
            fullCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            MagicData.update(fullCaster, data -> data.withSelected(Optional.of(ArcanaSpells.ARCANE_MISSILES)));
            IronGolem fullTarget = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, -4.5));
            aimAt(fullCaster, fullTarget);
            helper.assertValueEqual(SpellCasting.pressUse(fullCaster), CastResult.SUCCESS, "start full channel");

            helper.runAfterDelay(20, () -> {
                SpellCasting.releaseUse(earlyCaster);
                helper.assertTrue(CastingGameTests.cooldown(earlyCaster, ArcanaSpells.ARCANE_MISSILES) > 0L, "cooldown started on release");
                float damageAtRelease = earlyTarget.getMaxHealth() - earlyTarget.getHealth();
                helper.runAfterDelay(45, () -> {
                    helper.assertValueEqual(earlyTarget.getMaxHealth() - earlyTarget.getHealth(), damageAtRelease, "no missiles after release");
                    assertApprox(helper, fullTarget.getMaxHealth() - fullTarget.getHealth(), 24.0, "12 missiles * 2 = 24 damage");
                    helper.succeed();
                });
            });
        });

        TcMagicGameTests.test("arcane_missiles/talent_split_and_focus", helper -> {
            ServerPlayer splitCaster = talentedCaster(helper, ArcanaSpells.ARCANE_MISSILES,
                    "duration_1", "cooldown_2", "split");
            MagicData.update(splitCaster, data -> data.withSelected(Optional.of(ArcanaSpells.ARCANE_MISSILES)));
            Creeper main = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.5));
            Creeper near = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 2.5));
            aimAt(splitCaster, main);
            SpellCasting.pressUse(splitCaster);
            SpellCasting.releaseUse(splitCaster);
            assertApprox(helper, near.getMaxHealth() - near.getHealth(), 2.0, "split hit nearby creature");

            ServerPlayer focusCaster = talentedCaster(helper, ArcanaSpells.ARCANE_MISSILES,
                    "duration_1", "cooldown_2", "focus");
            focusCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            MagicData.update(focusCaster, data -> data.withSelected(Optional.of(ArcanaSpells.ARCANE_MISSILES)));
            IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 4.5));
            aimAt(focusCaster, golem);
            SpellCasting.pressUse(focusCaster);
            helper.runAfterDelay(11, () -> {
                SpellCasting.releaseUse(focusCaster);
                // Missiles at ticks 0, 5, 10: 2.0 + 2.2 + 2.4 = 6.6
                assertApprox(helper, golem.getMaxHealth() - golem.getHealth(), 6.6, "focus ramped +10% per missile");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("arcane_missiles/talent_arcane_charge_and_concussive_bolt", helper -> {
            ServerPlayer chargeCaster = talentedCaster(helper, ArcanaSpells.ARCANE_MISSILES,
                    "duration_1", "cooldown_2", "split", "power_4", "range_5", "arcane_charge");
            MagicData.update(chargeCaster, data -> data.withLearned(WizardingSpells.LUMOS)
                    .withSelected(Optional.of(ArcanaSpells.ARCANE_MISSILES))
                    .withCooldown(WizardingSpells.LUMOS, helper.getLevel().getGameTime() + 100L, helper.getLevel().getGameTime()));
            Creeper target = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.5));
            aimAt(chargeCaster, target);
            SpellCasting.pressUse(chargeCaster);
            SpellCasting.releaseUse(chargeCaster);
            helper.assertValueEqual(CastingGameTests.cooldown(chargeCaster, WizardingSpells.LUMOS), 96L, "arcane charge reduced other cooldown by 4t");

            ServerPlayer concCaster = talentedCaster(helper, ArcanaSpells.ARCANE_MISSILES,
                    "duration_1", "cooldown_2", "split", "power_4", "range_5", "concussive_bolt");
            concCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            MagicData.update(concCaster, data -> data.withSelected(Optional.of(ArcanaSpells.ARCANE_MISSILES)));
            Creeper knocked = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 4.5));
            aimAt(concCaster, knocked);
            SpellCasting.pressUse(concCaster);
            SpellCasting.releaseUse(concCaster);
            helper.assertTrue(knocked.getDeltaMovement().x > 0.1, "concussive bolt pushed target");
            ServerPlayer victim = TestPlayers.spawn(helper, 5.5, 0, 4.5);
            TestPlayers.makeVulnerable(victim);
            victim.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(knocked), 4.0F);
            helper.assertValueEqual(victim.getHealth(), victim.getMaxHealth(), "concussive bolt suppressed mob attack");
            helper.succeed();
        });

        TcMagicGameTests.test("arcane_missiles/talent_barrage_and_torrent", 140, helper -> {
            ServerPlayer barrageCaster = talentedCaster(helper, ArcanaSpells.ARCANE_MISSILES,
                    "duration_1", "cooldown_2", "focus", "power_4", "range_5", "arcane_charge",
                    "cooldown_7", "power_8", "duration_9", "barrage");
            MagicData.update(barrageCaster, data -> data.withSelected(Optional.of(ArcanaSpells.ARCANE_MISSILES)));
            IronGolem bTarget = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 0.5));
            bTarget.setNoGravity(true);
            aimAt(barrageCaster, bTarget);
            SpellCasting.pressUse(barrageCaster);
            SpellCasting.releaseUse(barrageCaster);
            // Base power (2 + 0.4 + 0.5 = 2.9); initial + 6 barrage = 7 hits with focus 1.0..1.6 = 2.9 * (1+1.1+1.2+1.3+1.4+1.5+1.6) = 26.39
            helper.assertTrue(bTarget.getMaxHealth() - bTarget.getHealth() > 24.0F,
                    "barrage fired 6 extra missiles on end: " + (bTarget.getMaxHealth() - bTarget.getHealth()));

            ServerPlayer torrentCaster = talentedCaster(helper, ArcanaSpells.ARCANE_MISSILES,
                    "duration_1", "cooldown_2", "split", "power_4", "range_5", "arcane_charge",
                    "cooldown_7", "power_8", "duration_9", "torrent");
            torrentCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            MagicData.update(torrentCaster, data -> data.withSelected(Optional.of(ArcanaSpells.ARCANE_MISSILES)));
            IronGolem tMain = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 4.5));
            IronGolem tNear = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 6.5));
            tMain.setNoGravity(true);
            tNear.setNoGravity(true);
            aimAt(torrentCaster, tMain);
            SpellCasting.pressUse(torrentCaster);
            // Duration is 3 + 0.5 + 1.0 = 4.5s = 90 ticks
            helper.runAfterDelay(88, () -> {
                float beforeTorrent = tNear.getHealth();
                helper.runAfterDelay(4, () -> {
                    // Torrent deals 5 * 2.9 = 14.5 to tNear at end
                    assertApprox(helper, beforeTorrent - tNear.getHealth(), 14.5, "torrent hit nearby golem for 5x damage");
                    helper.succeed();
                });
            });
        });
    }

    private static void registerLifeDrain() {
        TcMagicGameTests.test("life_drain/full_channel_and_early_death", 120, helper -> {
            floor(helper);
            ServerPlayer caster = caster(helper, ArcanaSpells.LIFE_DRAIN);
            TestPlayers.makeVulnerable(caster);
            caster.setHealth(10.0F);
            MagicData.update(caster, data -> data.withSelected(Optional.of(ArcanaSpells.LIFE_DRAIN)));
            Creeper creeper = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.5));
            aimAt(caster, creeper);
            SpellCasting.pressUse(caster);

            ServerPlayer killCaster = caster(helper, ArcanaSpells.LIFE_DRAIN);
            killCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            MagicData.update(killCaster, data -> data.withSelected(Optional.of(ArcanaSpells.LIFE_DRAIN)));
            Cow fragile = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 4.5));
            fragile.setHealth(1.0F);
            aimAt(killCaster, fragile);
            SpellCasting.pressUse(killCaster);
            helper.assertFalse(SpellCasting.isActive(killCaster, ArcanaSpells.LIFE_DRAIN), "channel ended immediately on target death");
            helper.assertTrue(CastingGameTests.cooldown(killCaster, ArcanaSpells.LIFE_DRAIN) > 0L, "cooldown started on target death");

            helper.runAfterDelay(82, () -> {
                assertApprox(helper, creeper.getMaxHealth() - creeper.getHealth(), 16.0, "8 pulses in 4s * 2.0 = 16 damage");
                assertApprox(helper, caster.getHealth() - 10.0F, 8.0, "50% of 16 = 8 healed");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("life_drain/talent_wither_and_transfuse", helper -> {
            ServerPlayer witherCaster = talentedCaster(helper, ArcanaSpells.LIFE_DRAIN,
                    "power_1", "range_2", "wither");
            MagicData.update(witherCaster, data -> data.withSelected(Optional.of(ArcanaSpells.LIFE_DRAIN)));
            Creeper target = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.5));
            aimAt(witherCaster, target);
            SpellCasting.pressUse(witherCaster);
            SpellCasting.releaseUse(witherCaster);
            helper.assertTrue(target.hasEffect(MobEffects.WITHER), "wither applied on channel end");

            ServerPlayer transfuseCaster = talentedCaster(helper, ArcanaSpells.LIFE_DRAIN,
                    "power_1", "range_2", "transfuse");
            transfuseCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            TestPlayers.makeVulnerable(transfuseCaster);
            transfuseCaster.setHealth(10.0F);
            ServerPlayer ally = TestPlayers.spawn(helper, 0.5, 0, 6.5);
            TestPlayers.makeVulnerable(ally);
            ally.setHealth(10.0F);
            MagicData.update(transfuseCaster, data -> data.withSelected(Optional.of(ArcanaSpells.LIFE_DRAIN)));
            Creeper victim = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 4.5));
            aimAt(transfuseCaster, victim);
            SpellCasting.pressUse(transfuseCaster);
            SpellCasting.releaseUse(transfuseCaster);
            helper.assertTrue(ally.getHealth() > 10.0F, "transfuse healed nearby ally");
            helper.succeed();
        });

        TcMagicGameTests.test("life_drain/talent_soul_siphon_and_enfeeble", helper -> {
            ServerPlayer siphonCaster = talentedCaster(helper, ArcanaSpells.LIFE_DRAIN,
                    "power_1", "range_2", "wither", "cooldown_4", "power_5", "soul_siphon");
            MagicData.update(siphonCaster, data -> data.withSelected(Optional.of(ArcanaSpells.LIFE_DRAIN)));
            Cow dying = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 0.5));
            dying.setHealth(1.0F);
            aimAt(siphonCaster, dying);
            SpellCasting.pressUse(siphonCaster);
            helper.assertValueEqual(siphonCaster.getAbsorptionAmount(), 6.0F, "soul siphon granted 6 absorption");
            long cd = CastingGameTests.cooldown(siphonCaster, ArcanaSpells.LIFE_DRAIN);
            // Base 12s - 1.5s = 10.5s = 210t; 50% refund = 105t
            helper.assertTrue(cd > 95L && cd <= 110L, "soul siphon refunded 50% cooldown: " + cd);

            ServerPlayer enfeebleCaster = talentedCaster(helper, ArcanaSpells.LIFE_DRAIN,
                    "power_1", "range_2", "wither", "cooldown_4", "power_5", "enfeeble");
            enfeebleCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            MagicData.update(enfeebleCaster, data -> data.withSelected(Optional.of(ArcanaSpells.LIFE_DRAIN)));
            IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 4.5));
            double normalSpeed = golem.getAttributeValue(Attributes.MOVEMENT_SPEED);
            aimAt(enfeebleCaster, golem);
            SpellCasting.pressUse(enfeebleCaster);
            helper.assertTrue(golem.getAttributeValue(Attributes.MOVEMENT_SPEED) < normalSpeed * 0.8, "enfeeble slowed target");
            ServerPlayer victim = TestPlayers.spawn(helper, 5.5, 0, 4.5);
            TestPlayers.makeVulnerable(victim);
            victim.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(golem), 10.0F);
            assertApprox(helper, victim.getMaxHealth() - victim.getHealth(), 7.0, "enfeeble reduced outgoing damage by 30%");
            SpellCasting.releaseUse(enfeebleCaster);
            helper.succeed();
        });

        TcMagicGameTests.test("life_drain/talent_mass_drain_and_overflow_charge", helper -> {
            ServerPlayer massCaster = talentedCaster(helper, ArcanaSpells.LIFE_DRAIN,
                    "power_1", "range_2", "wither", "cooldown_4", "power_5", "enfeeble",
                    "power_7", "cooldown_8", "range_9", "mass_drain");
            MagicData.update(massCaster, data -> data.withSelected(Optional.of(ArcanaSpells.LIFE_DRAIN)));
            Creeper m1 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 0.5));
            Creeper m2 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, 2.0));
            Creeper m3 = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(4.5, 0, -1.0));
            aimAt(massCaster, m1);
            SpellCasting.pressUse(massCaster);
            SpellCasting.releaseUse(massCaster);
            helper.assertTrue(m1.getHealth() < m1.getMaxHealth(), "mass drain hit 1");
            helper.assertTrue(m2.getHealth() < m2.getMaxHealth(), "mass drain hit 2");
            helper.assertTrue(m3.getHealth() < m3.getMaxHealth(), "mass drain hit 3");

            ServerPlayer overflowCaster = talentedCaster(helper, ArcanaSpells.LIFE_DRAIN,
                    "power_1", "range_2", "wither", "cooldown_4", "power_5", "enfeeble",
                    "power_7", "cooldown_8", "range_9", "overflow_charge");
            overflowCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, 4.5)));
            MagicData.update(overflowCaster, data -> data.withLearned(WizardingSpells.DIFFINDO)
                    .withSelected(Optional.of(ArcanaSpells.LIFE_DRAIN)));
            IronGolem source = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 4.5));
            aimAt(overflowCaster, source);
            SpellCasting.pressUse(overflowCaster);
            // Power = 4.0 + 0.6 + 0.8 + 0.8 = 6.2/s -> 3.1 per 0.5s pulse; heal_ratio = 0.5 -> overflow = 1.55 on tick 0
            SpellCasting.releaseUse(overflowCaster);
            IronGolem victim = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(4.5, 0, 6.5));
            aimAt(overflowCaster, victim);
            SpellCasting.cast(overflowCaster, WizardingSpells.DIFFINDO);
            assertApprox(helper, victim.getMaxHealth() - victim.getHealth(), 10.0 + 1.55, "overflow charge added to next spell damage");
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

    private static void equipFullIron(Creeper mob) {
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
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

    private static void aimAtBlock(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(Vec3.atCenterOf(pos)));
    }

    private static void assertApprox(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.05, what + " expected " + expected + " but was " + actual);
    }
}
