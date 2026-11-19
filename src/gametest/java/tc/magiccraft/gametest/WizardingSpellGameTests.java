package tc.magiccraft.gametest;

import java.util.List;
import java.util.Optional;
import java.util.Map;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSelection;
import tc.magiccraft.core.player.SpellSlot;
import tc.magiccraft.core.spell.SpellValues;

/** What each of the six wizarding spells does once it is cast. */
final class WizardingSpellGameTests {
    private static final int FLIGHT_TICKS = 8;
    private static final int LIGHT_UPDATE_TICKS = 3;
    /** What each wizarding spell book is crafted from besides a book. */
    private static final Map<Identifier, Item> BOOK_MATERIALS = Map.ofEntries(
            Map.entry(WizardingSpells.LUMOS, Items.GLOWSTONE_DUST),
            Map.entry(WizardingSpells.WINGARDIUM_LEVIOSA, Items.FEATHER),
            Map.entry(WizardingSpells.EXPELLIARMUS, Items.IRON_SWORD),
            Map.entry(WizardingSpells.STUPEFY, Items.REDSTONE),
            Map.entry(WizardingSpells.PROTEGO, Items.SHIELD),
            Map.entry(WizardingSpells.ACCIO, Items.STRING),
            Map.entry(WizardingSpells.INCENDIO, Items.FLINT_AND_STEEL),
            Map.entry(WizardingSpells.GLACIUS, Items.SNOWBALL),
            Map.entry(WizardingSpells.BOMBARDA, Items.GUNPOWDER),
            Map.entry(WizardingSpells.DIFFINDO, Items.SHEARS),
            Map.entry(WizardingSpells.DEPULSO, Items.PISTON));

    private WizardingSpellGameTests() {
    }

    static void register() {
        registerLumos();
        registerLevitation();
        registerExpelliarmus();
        registerStupefy();
        registerProtego();
        registerAccio();
        SpellLearningGameTests.registerBookRecipes(BOOK_MATERIALS);
    }

    private static void registerLumos() {
        TcMagicGameTests.test("lumos/lights_the_wand_and_the_caster_position", helper -> {
            ServerPlayer player = lumosCaster(helper);
            BlockPos head = BlockPos.containing(player.getEyePosition());

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.LUMOS), CastResult.SUCCESS, "cast");
            player.getInventory().tick();

            helper.assertTrue(WandItem.isLit(player.getMainHandItem()), "the wand tip is lit");
            helper.assertTrue(helper.getLevel().getBlockState(head).is(Blocks.LIGHT), "a light source sits at the caster's head");
            helper.runAfterDelay(LIGHT_UPDATE_TICKS, () -> {
                helper.assertValueEqual(helper.getLevel().getBrightness(LightLayer.BLOCK, head), 15, "block light at the caster's head");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("lumos/light_follows_the_caster", helper -> {
            ServerPlayer player = lumosCaster(helper);
            BlockPos start = BlockPos.containing(player.getEyePosition());
            SpellCasting.cast(player, WizardingSpells.LUMOS);

            player.snapTo(player.getX() + 5.0, player.getY(), player.getZ());

            helper.runAfterDelay(LIGHT_UPDATE_TICKS, () -> {
                BlockPos now = BlockPos.containing(player.getEyePosition());
                helper.assertTrue(helper.getLevel().getBlockState(now).is(Blocks.LIGHT), "a light source sits at the new position");
                helper.assertTrue(helper.getLevel().getBlockState(start).isAir(), "no light source is left where the caster started");
                helper.assertValueEqual(helper.getLevel().getBrightness(LightLayer.BLOCK, start), 15 - 5, "block light where the caster started, now lit only from five blocks away");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("lumos/casting_again_puts_it_out", helper -> {
            ServerPlayer player = lumosCaster(helper);
            BlockPos head = BlockPos.containing(player.getEyePosition());
            SpellCasting.cast(player, WizardingSpells.LUMOS);
            player.getInventory().tick();

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.LUMOS), CastResult.ENDED, "second cast");
            player.getInventory().tick();

            helper.assertFalse(WandItem.isLit(player.getMainHandItem()), "the wand tip is no longer lit");
            assertNoLightLeft(helper, player, head);
            helper.succeed();
        });
        TcMagicGameTests.test("lumos/a_lit_wand_goes_out_when_it_leaves_the_main_hand", helper -> {
            ServerPlayer player = lumosCaster(helper);
            SpellCasting.cast(player, WizardingSpells.LUMOS);
            player.getInventory().tick();
            ItemStack wand = player.getMainHandItem();

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.getInventory().setItem(9, wand);
            player.getInventory().tick();

            helper.assertFalse(WandItem.isLit(player.getInventory().getItem(9)), "the wand put away is no longer lit");
            helper.succeed();
        });
        TcMagicGameTests.test("lumos/logging_out_leaves_no_light", helper -> {
            ServerPlayer player = lumosCaster(helper);
            BlockPos head = BlockPos.containing(player.getEyePosition());
            SpellCasting.cast(player, WizardingSpells.LUMOS);

            TestPlayers.logOut(helper, player);

            assertNoLightLeft(helper, player, head);
            helper.succeed();
        });
        TcMagicGameTests.test("lumos/leftover_light_is_removed_at_login", helper -> {
            ServerPlayer player = lumosCaster(helper);
            BlockPos leftover = helper.absolutePos(new BlockPos(3, 1, 0));
            helper.getLevel().setBlockAndUpdate(leftover, Blocks.LIGHT.defaultBlockState());
            MagicData.update(player, data -> data.withLightPos(Optional.of(GlobalPos.of(helper.getLevel().dimension(), leftover))));

            ServerPlayer relogged = TestPlayers.relog(helper, player);

            assertNoLightLeft(helper, relogged, leftover);
            helper.succeed();
        });
        TcMagicGameTests.test("lumos/only_takes_the_place_of_air", helper -> {
            ServerPlayer player = lumosCaster(helper);
            BlockPos head = BlockPos.containing(player.getEyePosition());
            BlockPos feet = player.blockPosition();
            helper.getLevel().setBlockAndUpdate(head, Blocks.COBWEB.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(feet, Blocks.COBWEB.defaultBlockState());

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.LUMOS), CastResult.SUCCESS, "cast");

            helper.assertTrue(helper.getLevel().getBlockState(head).is(Blocks.COBWEB), "the block at the head is untouched");
            helper.assertTrue(helper.getLevel().getBlockState(feet).is(Blocks.COBWEB), "the block at the feet is untouched");
            helper.assertValueEqual(MagicData.of(player).lightPos(), Optional.empty(), "recorded light position");
            helper.succeed();
        });
        TcMagicGameTests.test("lumos/stays_lit_when_channeling_levitation", helper -> {
            floor(helper);
            ServerPlayer player = lumosCaster(helper);
            MagicData.update(player, data -> data.withLearned(WizardingSpells.WINGARDIUM_LEVIOSA));
            SpellSelection.bind(player, SpellSlot.HOTBAR_2, Optional.of(WizardingSpells.WINGARDIUM_LEVIOSA));
            Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 0, 0.5));
            aimAt(player, pig);

            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.SUCCESS, "lumos cast");
            player.getInventory().tick();
            helper.assertTrue(WandItem.isLit(player.getMainHandItem()), "wand is lit");

            helper.assertValueEqual(SpellCasting.castSlot(player, SpellSlot.HOTBAR_2), CastResult.SUCCESS, "levitation cast");
            helper.assertTrue(SpellCasting.isActive(player, WizardingSpells.LUMOS), "lumos remains active while channeling");
            helper.assertTrue(SpellCasting.isActive(player, WizardingSpells.WINGARDIUM_LEVIOSA), "levitation is active");
            helper.assertTrue(WandItem.isLit(player.getMainHandItem()), "wand stays lit");

            SpellCasting.releaseSlot(player, SpellSlot.HOTBAR_2);
            helper.assertTrue(SpellCasting.isActive(player, WizardingSpells.LUMOS), "lumos stays active after levitation ends");
            helper.succeed();
        });
        TcMagicGameTests.test("lumos/persists_when_wand_stowed_and_toggles_off_on_recast", helper -> {
            ServerPlayer player = lumosCaster(helper);
            BlockPos head = BlockPos.containing(player.getEyePosition());
            SpellCasting.cast(player, WizardingSpells.LUMOS);
            ItemStack wand = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.getInventory().setItem(9, wand);

            helper.runAfterDelay(25, () -> {
                helper.assertTrue(SpellCasting.isActive(player, WizardingSpells.LUMOS), "lumos remains active after stowing wand");
                helper.assertTrue(helper.getLevel().getBlockState(head).is(Blocks.LIGHT), "light source remains while wand is stowed");
                player.setItemInHand(InteractionHand.MAIN_HAND, player.getInventory().getItem(9));
                player.getInventory().setItem(9, ItemStack.EMPTY);
                helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.LUMOS), CastResult.ENDED, "recasting turns lumos off");
                assertNoLightLeft(helper, player, head);
                helper.succeed();
            });
        });
        TcMagicGameTests.test("lumos/avoids_solid_ceiling_in_two_block_tunnel", helper -> {
            floor(helper);
            ServerPlayer player = lumosCaster(helper);
            BlockPos head = BlockPos.containing(player.getEyePosition());
            BlockPos ceiling = head.above();
            helper.getLevel().setBlockAndUpdate(ceiling, Blocks.STONE.defaultBlockState());

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.LUMOS), CastResult.SUCCESS, "cast in 2-block tunnel");
            helper.runAfterDelay(LIGHT_UPDATE_TICKS, () -> {
                helper.assertTrue(helper.getLevel().getBlockState(ceiling).is(Blocks.STONE), "solid ceiling stone is untouched");
                helper.assertTrue(helper.getLevel().getBlockState(head).is(Blocks.LIGHT), "light stays in head air block");
                helper.assertValueEqual(helper.getLevel().getBrightness(LightLayer.BLOCK, head), 15, "full light inside tunnel");
                helper.succeed();
            });
        });
    }

    private static void registerLevitation() {
        TcMagicGameTests.test("levitation/lifts_and_follows_caster_aim_until_released", helper -> {
            floor(helper);
            ServerPlayer player = caster(helper, WizardingSpells.WINGARDIUM_LEVIOSA);
            Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 0, 0.5));
            double ground = pig.getY();
            aimAt(player, pig);

            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.SUCCESS, "cast");

            helper.runAfterDelay(15, () -> {
                helper.assertTrue(pig.getY() > ground + 0.9, "the pig floats well above the ground, at +" + (pig.getY() - ground));
                helper.assertTrue(pig.isNoGravity(), "the pig cannot fall while the channel lasts");
                Vec3 steerTarget = helper.absoluteVec(new Vec3(0.5, 2.5, 4.5));
                player.lookAt(EntityAnchorArgument.Anchor.EYES, steerTarget);
                helper.runAfterDelay(15, () -> {
                    Vec3 pos = pig.position();
                    Vec3 origin = helper.absoluteVec(new Vec3(0.5, 0, 0.5));
                    helper.assertTrue(pos.z - origin.z > 1.8 && pos.y > ground + 1.5,
                            "the pig moved toward the new aim direction: " + pos);
                    SpellCasting.releaseUse(player);
                    helper.assertFalse(pig.isNoGravity(), "the pig is subject to gravity again");
                    helper.runAfterDelay(35, () -> {
                        helper.assertTrue(pig.getY() < ground + 0.05 && pig.onGround(), "the pig is back on the ground, at +" + (pig.getY() - ground));
                        helper.succeed();
                    });
                });
            });
        });
        TcMagicGameTests.test("levitation/without_a_target_fails_and_starts_no_cooldown", helper -> {
            ServerPlayer player = caster(helper, WizardingSpells.WINGARDIUM_LEVIOSA);

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.WINGARDIUM_LEVIOSA), CastResult.NO_TARGET, "cast");

            helper.assertValueEqual(CastingGameTests.cooldown(player, WizardingSpells.WINGARDIUM_LEVIOSA), 0L, "cooldown");
            helper.succeed();
        });
        TcMagicGameTests.test("levitation/ignores_dropped_items", helper -> {
            ServerPlayer player = caster(helper, WizardingSpells.WINGARDIUM_LEVIOSA);
            ItemEntity item = helper.spawnItem(Items.DIAMOND, new Vec3(3.5, 1.5, 0.5));
            item.setNoGravity(true);
            aimAt(player, item);

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.WINGARDIUM_LEVIOSA), CastResult.NO_TARGET, "cast");
            helper.succeed();
        });
        TcMagicGameTests.test("levitation/immune_creatures_are_not_lifted", helper -> {
            ServerPlayer player = caster(helper, WizardingSpells.WINGARDIUM_LEVIOSA);
            Armadillo armadillo = floating(helper, EntityType.ARMADILLO, 3.5);
            aimAt(player, armadillo);

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.WINGARDIUM_LEVIOSA), CastResult.NO_TARGET, "cast");
            helper.succeed();
        });
        TcMagicGameTests.test("levitation/sustains_over_four_seconds", 140, helper -> {
            floor(helper);
            ServerPlayer player = caster(helper, WizardingSpells.WINGARDIUM_LEVIOSA);
            Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 0, 0.5));
            double ground = pig.getY();
            aimAt(player, pig);

            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.SUCCESS, "levitation begins");
            helper.runAfterDelay(85, () -> {
                helper.assertTrue(SpellCasting.isActive(player, WizardingSpells.WINGARDIUM_LEVIOSA), "levitation still active after 4.25s");
                helper.assertTrue(pig.isNoGravity(), "pig still floating after 4.25s");
                helper.assertTrue(pig.getY() > ground + 0.5, "pig remains lifted");
                SpellCasting.releaseUse(player);
                helper.assertFalse(pig.isNoGravity(), "gravity restored on release");
                helper.succeed();
            });
        });
    }

    private static void registerExpelliarmus() {
        TcMagicGameTests.test("expelliarmus/disarms_an_armed_skeleton", helper -> {
            ServerPlayer player = caster(helper, WizardingSpells.EXPELLIARMUS);
            player.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            Skeleton skeleton = floating(helper, EntityType.SKELETON, 3.5);
            skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            aimAt(player, skeleton);

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.EXPELLIARMUS), CastResult.SUCCESS, "instant cast");

            helper.assertValueEqual(skeleton.getMaxHealth() - skeleton.getHealth(), 5.0F, "base 5 damage on hit");
            helper.assertTrue(skeleton.getMainHandItem().isEmpty(), "the skeleton is disarmed instantaneously");
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, skeleton.getBoundingBox().inflate(4.0), drop -> drop.getItem().is(Items.BOW));
            helper.assertValueEqual(drops.size(), 1, "bows dropped near the skeleton");
            helper.succeed();
        });
        TcMagicGameTests.test("expelliarmus/empty_handed_target_still_starts_the_cooldown", helper -> {
            ServerPlayer player = caster(helper, WizardingSpells.EXPELLIARMUS);
            player.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            Skeleton skeleton = floating(helper, EntityType.SKELETON, 3.5);
            aimAt(player, skeleton);

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.EXPELLIARMUS), CastResult.SUCCESS, "cast");

            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, skeleton.getBoundingBox().inflate(4.0));
            helper.assertValueEqual(drops.size(), 0, "items dropped near the skeleton");
            helper.assertValueEqual(skeleton.getMaxHealth() - skeleton.getHealth(), 5.0F, "empty-handed target takes 5 damage");
            helper.assertTrue(skeleton.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "empty-handed target staggers with slowness");
            helper.assertValueEqual(CastingGameTests.cooldown(player, WizardingSpells.EXPELLIARMUS) > 0, true, "cooldown is running");
            helper.succeed();
        });
        TcMagicGameTests.test("expelliarmus/immune_creatures_keep_their_item", helper -> {
            ServerPlayer player = caster(helper, WizardingSpells.EXPELLIARMUS);
            player.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            Armadillo armadillo = floating(helper, EntityType.ARMADILLO, 3.5);
            armadillo.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            aimAt(player, armadillo);

            SpellCasting.cast(player, WizardingSpells.EXPELLIARMUS);

            helper.assertValueEqual(armadillo.getMaxHealth() - armadillo.getHealth(), 5.0F, "control-immune target still takes 5 damage");
            helper.assertTrue(armadillo.getMainHandItem().is(Items.STICK), "the armadillo still holds its stick");
            helper.succeed();
        });
        TcMagicGameTests.test("expelliarmus/blocked_by_protego_channel", helper -> {
            ServerPlayer attacker = caster(helper, WizardingSpells.EXPELLIARMUS);
            ServerPlayer defender = caster(helper, WizardingSpells.PROTEGO);
            defender.snapTo(defender.getX() + 4.0, defender.getY(), defender.getZ());
            SpellCasting.pressUse(defender);
            aimAt(attacker, defender);

            SpellCasting.cast(attacker, WizardingSpells.EXPELLIARMUS);
            helper.assertTrue(defender.getMainHandItem().is(Items.BLAZE_ROD), "protego deflects instant expelliarmus");
            helper.succeed();
        });
    }

    private static void registerStupefy() {
        TcMagicGameTests.test("stupefy/stunned_zombie_stays_put_until_it_wears_off", helper -> {
            floor(helper);
            ServerPlayer player = caster(helper, WizardingSpells.STUPEFY);
            player.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            player.snapTo(player.getX() - 5.0, player.getY(), player.getZ());
            Zombie stunned = helper.spawn(EntityType.ZOMBIE, new Vec3(-1.5, 0, 0.5));
            stunned.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
            helper.setBlock(new BlockPos(-2, 3, 0), Blocks.STONE);
            Zombie free = helper.spawn(EntityType.ZOMBIE, new Vec3(-1.5, 0, 4.5));
            helper.setBlock(new BlockPos(-2, 3, 4), Blocks.STONE);
            stunned.setTarget(helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 0, 0.5)));
            free.setTarget(helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 0, 4.5)));
            Vec3 freeStart = free.position();
            int stunTicks = WizardingSpells.get(WizardingSpells.STUPEFY).defaults().durationTicks();
            aimAt(player, stunned);

            SpellCasting.cast(player, WizardingSpells.STUPEFY);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertValueEqual(stunned.getMaxHealth() - stunned.getHealth(), 4.0F, "stupefy deals 4 base damage");
                helper.assertTrue(stunned.hasEffect(MagicEffects.STUNNED), "the zombie is stunned");
                helper.assertValueEqual(stunned.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.0, "movement speed while stunned");
                helper.assertValueEqual(stunned.getAttributeValue(Attributes.JUMP_STRENGTH), 0.0, "jump strength while stunned");
                Vec3 held = stunned.position();
                helper.runAfterDelay(stunTicks - FLIGHT_TICKS - 5, () -> {
                    helper.assertTrue(stunned.hasEffect(MagicEffects.STUNNED), "the zombie is still stunned");
                    helper.assertTrue(stunned.position().distanceTo(held) < 0.05, "the stunned zombie has not moved, but moved " + stunned.position().distanceTo(held));
                    helper.assertTrue(free.position().distanceTo(freeStart) > 1.0, "a zombie that was not stunned walked off, it moved " + free.position().distanceTo(freeStart));
                    helper.runAfterDelay(FLIGHT_TICKS + 10, () -> {
                        helper.assertFalse(stunned.hasEffect(MagicEffects.STUNNED), "the stun has worn off");
                        helper.assertTrue(stunned.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.0, "the zombie can move again");
                        helper.succeed();
                    });
                });
            });
        });
        TcMagicGameTests.test("stupefy/stunned_attacker_deals_no_melee_damage", helper -> {
            ServerLevel level = helper.getLevel();
            Zombie stunned = floating(helper, EntityType.ZOMBIE, 1.5);
            Zombie free = floating(helper, EntityType.ZOMBIE, 4.5);
            Pig victim = floating(helper, EntityType.PIG, 3.0);
            stunned.addEffect(new MobEffectInstance(MagicEffects.STUNNED, 100));

            victim.hurtServer(level, level.damageSources().mobAttack(stunned), 3.0F);
            helper.assertValueEqual(victim.getHealth(), victim.getMaxHealth(), "health after being hit by the stunned zombie");

            victim.hurtServer(level, level.damageSources().mobAttack(free), 3.0F);
            helper.assertValueEqual(victim.getHealth(), victim.getMaxHealth() - 3.0F, "health after being hit by the other zombie");
            helper.succeed();
        });
        TcMagicGameTests.test("stupefy/immune_creatures_are_not_stunned", helper -> {
            helper.assertTrue(EntityType.WITHER.builtInRegistryHolder().is(MagicTags.CONTROL_IMMUNE), "the wither is immune by default");
            helper.assertTrue(EntityType.ENDER_DRAGON.builtInRegistryHolder().is(MagicTags.CONTROL_IMMUNE), "the ender dragon is immune by default");
            WitherBoss wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(4.5, 0, -4.5));
            wither.setNoAi(true);
            // The game test data pack adds armadillos to the tag, the way a server's data pack would.
            Armadillo armadillo = helper.spawnWithNoFreeWill(EntityType.ARMADILLO, new Vec3(4.5, 1.0, 0.5));
            Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0.5, 4.5));
            List<LivingEntity> targets = List.of(wither, armadillo, cow);
            for (LivingEntity target : targets) {
                target.setNoGravity(true);
                ServerPlayer player = caster(helper, WizardingSpells.STUPEFY);
                player.snapTo(player.getX(), player.getY(), target.getZ());
                aimAt(player, target);
                SpellCasting.cast(player, WizardingSpells.STUPEFY);
            }

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertFalse(wither.hasEffect(MagicEffects.STUNNED), "the wither is not stunned");
                helper.assertFalse(armadillo.hasEffect(MagicEffects.STUNNED), "the armadillo, added to the tag, is not stunned");
                helper.assertTrue(cow.hasEffect(MagicEffects.STUNNED), "the cow, which is not immune, is stunned");
                wither.discard();
                helper.succeed();
            });
        });
        TcMagicGameTests.test("stupefy/locks_mob_head_and_body_rotation", helper -> {
            floor(helper);
            ServerPlayer player = caster(helper, WizardingSpells.STUPEFY);
            player.snapTo(player.getX() - 4.0, player.getY(), player.getZ());
            Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 0, 0.5));
            float initialYaw = 45.0F;
            zombie.setYRot(initialYaw);
            zombie.setYHeadRot(initialYaw);
            zombie.setYBodyRot(initialYaw);
            zombie.setTarget(player);
            aimAt(player, zombie);

            SpellCasting.cast(player, WizardingSpells.STUPEFY);
            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertTrue(zombie.hasEffect(MagicEffects.STUNNED), "zombie is stunned");
                float lockedHead = zombie.yHeadRot;
                float lockedBody = zombie.yBodyRot;
                // Move player to the side to tempt look AI; rotation must stay locked.
                player.snapTo(zombie.getX(), zombie.getY(), zombie.getZ() + 4.0);
                helper.runAfterDelay(25, () -> {
                    helper.assertTrue(Math.abs(zombie.yHeadRot - lockedHead) < 0.01F, "head yaw stayed locked");
                    helper.assertTrue(Math.abs(zombie.yBodyRot - lockedBody) < 0.01F, "body yaw stayed locked");
                    helper.assertTrue(Math.abs(zombie.getXRot() - 28.0F) < 0.01F, "head drooped in stunned pose");
                    helper.succeed();
                });
            });
        });
    }

    private static void registerProtego() {
        TcMagicGameTests.test("protego/arrows_bounce_off", helper -> {
            ServerPlayer shielded = caster(helper, WizardingSpells.PROTEGO);
            ServerPlayer exposed = TestPlayers.spawn(helper, 0.5, 0, 4.5);
            TestPlayers.makeVulnerable(shielded);
            TestPlayers.makeVulnerable(exposed);

            helper.assertValueEqual(SpellCasting.pressUse(shielded), CastResult.SUCCESS, "cast");
            shootArrowAt(helper, shielded);
            shootArrowAt(helper, exposed);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertValueEqual(shielded.getHealth(), shielded.getMaxHealth(), "health of the shielded player");
                helper.assertTrue(exposed.getHealth() < exposed.getMaxHealth(), "the player without a shield was hurt by the same arrow");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("protego/spells_bounce_off", helper -> {
            ServerPlayer shielded = caster(helper, WizardingSpells.PROTEGO);
            shielded.snapTo(shielded.getX() + 4.0, shielded.getY(), shielded.getZ());
            ServerPlayer exposed = TestPlayers.spawn(helper, 4.5, 0, 4.5);
            SpellCasting.pressUse(shielded);

            for (ServerPlayer victim : List.of(shielded, exposed)) {
                ServerPlayer attacker = caster(helper, WizardingSpells.STUPEFY);
                attacker.snapTo(attacker.getX(), attacker.getY(), victim.getZ());
                aimAt(attacker, victim);
                SpellCasting.cast(attacker, WizardingSpells.STUPEFY);
            }

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertFalse(shielded.hasEffect(MagicEffects.STUNNED), "the shielded player is not stunned");
                helper.assertTrue(exposed.hasEffect(MagicEffects.STUNNED), "the player without a shield is stunned by the same spell");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("protego/melee_still_hurts", helper -> {
            ServerPlayer shielded = caster(helper, WizardingSpells.PROTEGO);
            ServerPlayer attacker = TestPlayers.spawn(helper, 1.5, 0, 0.5);
            TestPlayers.makeVulnerable(shielded);
            SpellCasting.pressUse(shielded);

            shielded.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(attacker), 6.0F);
            helper.assertValueEqual(shielded.getMaxHealth() - shielded.getHealth(), 3.0F, "protego halves melee damage (6 -> 3)");

            shielded.setHealth(shielded.getMaxHealth());
            shielded.invulnerableTime = 0;
            shielded.hurtServer(helper.getLevel(), helper.getLevel().damageSources().explosion(null, null), 8.0F);
            helper.assertValueEqual(shielded.getMaxHealth() - shielded.getHealth(), 4.0F, "protego halves explosion damage (8 -> 4)");
            SpellCasting.releaseUse(shielded);
            helper.succeed();
        });
        TcMagicGameTests.test("protego/drops_on_release_with_short_cooldown", helper -> {
            ServerPlayer player = caster(helper, WizardingSpells.PROTEGO);
            SpellValues values = WizardingSpells.get(WizardingSpells.PROTEGO).defaults();

            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.SUCCESS, "protego channel starts");
            helper.assertTrue(player.hasEffect(MagicEffects.SHIELDED), "shield is active while held");
            helper.assertValueEqual(CastingGameTests.cooldown(player, WizardingSpells.PROTEGO), 0L, "no cooldown while held");

            SpellCasting.releaseUse(player);
            helper.assertFalse(player.hasEffect(MagicEffects.SHIELDED), "shield drops immediately when released");
            helper.assertValueEqual(CastingGameTests.cooldown(player, WizardingSpells.PROTEGO), (long) values.cooldownTicks(), "3s cooldown starts on release");
            helper.succeed();
        });
    }

    private static void registerAccio() {
        TcMagicGameTests.test("accio/pulls_items_ahead_but_not_behind", helper -> {
            floor(helper);
            ServerPlayer player = caster(helper, WizardingSpells.ACCIO);
            ItemEntity ahead = helper.spawnItem(Items.DIAMOND, new Vec3(6.5, 0, 0.5));
            ItemEntity offLine = helper.spawnItem(Items.EMERALD, new Vec3(5.5, 0, 2.0));
            ItemEntity behind = helper.spawnItem(Items.GOLD_INGOT, new Vec3(-3.5, 0, 0.5));
            Vec3 orbPos = helper.absoluteVec(new Vec3(7.0, 0.5, -0.5));
            ExperienceOrb orb = new ExperienceOrb(helper.getLevel(), orbPos.x, orbPos.y, orbPos.z, 5);
            helper.getLevel().addFreshEntity(orb);
            Vec3 behindStart = behind.position();
            aimAt(player, ahead);

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.ACCIO), CastResult.SUCCESS, "cast");

            helper.succeedWhen(() -> {
                helper.assertTrue(ahead.distanceTo(player) < 1.5, "the item ahead reaches the caster, it is " + ahead.distanceTo(player) + " away");
                helper.assertTrue(offLine.distanceTo(player) < 2.5, "the item beside the line of sight comes too, it is " + offLine.distanceTo(player) + " away");
                helper.assertTrue(orb.isRemoved() || orb.distanceTo(player) < 2.0, "base accio pulls XP orb toward caster");
                helper.assertTrue(behind.position().distanceTo(behindStart) < 0.05, "the item behind the caster stays where it is");
            });
        });
        TcMagicGameTests.test("accio/pulls_targeted_creature_to_front_and_ignores_immune", helper -> {
            floor(helper);
            ServerPlayer player = caster(helper, WizardingSpells.ACCIO);
            Skeleton skeleton = helper.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(12.5, 0, 0.5));
            ItemEntity nearbyItem = helper.spawnItem(Items.DIAMOND, new Vec3(6.5, 0, 1.5));
            Vec3 itemStart = nearbyItem.position();
            aimAt(player, skeleton);

            helper.assertValueEqual(SpellCasting.cast(player, WizardingSpells.ACCIO), CastResult.SUCCESS, "pull skeleton cast");
            helper.assertTrue(nearbyItem.position().distanceTo(itemStart) < 0.05, "targeting creature does not pull items");

            ServerPlayer bossCaster = caster(helper, WizardingSpells.ACCIO);
            bossCaster.snapTo(helper.absoluteVec(new Vec3(0.5, 0, -4.5)));
            WitherBoss wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new Vec3(8.5, 0, -4.5));
            wither.setNoAi(true);
            aimAt(bossCaster, wither);
            SpellCasting.cast(bossCaster, WizardingSpells.ACCIO);
            helper.assertValueEqual(wither.getDeltaMovement(), Vec3.ZERO, "control-immune wither is not pulled");
            wither.discard();

            helper.runAfterDelay(15, () -> {
                double dist = skeleton.position().subtract(player.position()).horizontalDistance();
                helper.assertTrue(dist >= 2.0 && dist <= 4.0, "skeleton pulled to ~3 blocks in front of caster: " + dist);
                helper.succeed();
            });
        });
    }

    /** A player at the test origin who knows the spell and holds something that counts as a wand. */
    private static ServerPlayer caster(GameTestHelper helper, Identifier spell) {
        return CastingGameTests.caster(helper, spell);
    }

    /** A caster holding a real wand, so that its lit state can be observed. */
    private static ServerPlayer lumosCaster(GameTestHelper helper) {
        ServerPlayer player = caster(helper, WizardingSpells.LUMOS);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.NOVICE_WAND.get()));
        return player;
    }

    /** A motionless mob hanging in the air on the caster's row, {@code distance} blocks along +X. */
    private static <T extends Mob> T floating(GameTestHelper helper, EntityType<T> type, double distance) {
        T mob = helper.spawnWithNoFreeWill(type, new Vec3(0.5 + distance, 0, 0.5));
        mob.setNoGravity(true);
        return mob;
    }

    /** Solid ground under the whole test area, for tests in which something has to stand, walk or fall. */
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

    private static void shootArrowAt(GameTestHelper helper, ServerPlayer target) {
        Vec3 chest = target.getBoundingBox().getCenter();
        Arrow arrow = new Arrow(helper.getLevel(), chest.x + 3.0, chest.y, chest.z, new ItemStack(Items.ARROW), null);
        arrow.shoot(-1.0, 0.0, 0.0, 1.5F, 0.0F);
        helper.getLevel().addFreshEntity(arrow);
    }

    private static void assertNoLightLeft(GameTestHelper helper, ServerPlayer player, BlockPos where) {
        helper.assertTrue(helper.getLevel().getBlockState(where).isAir(), "no light source is left behind");
        helper.assertValueEqual(MagicData.of(player).lightPos(), Optional.empty(), "recorded light position");
    }
}
