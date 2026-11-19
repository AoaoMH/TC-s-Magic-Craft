package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredItem;
import tc.magiccraft.content.wizarding.WandCores;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicComponents;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.player.MagicData;

/** The wand items, tier/core attribute scaling, core-driven basic attacks, and crafting/smithing recipes. */
final class WandGameTests {
    private static final Map<Identifier, Item> CORE_MATERIALS = Map.of(
            WandCores.PHOENIX_FEATHER, Items.FEATHER,
            WandCores.UNICORN_HAIR, Items.STRING,
            WandCores.DRAGON_HEARTSTRING, Items.LEATHER,
            WandCores.THESTRAL_TAIL_HAIR, Items.PHANTOM_MEMBRANE,
            WandCores.THUNDERBIRD_TAIL_FEATHER, Items.LIGHTNING_ROD);

    private WandGameTests() {
    }

    static void register() {
        TcMagicGameTests.test("wand/each_wand_is_a_plain_unstackable_wand", helper -> {
            for (DeferredItem<WandItem> wand : WizardingItems.WANDS) {
                ItemStack stack = new ItemStack(wand.get());
                String name = wand.getId().toString();
                helper.assertTrue(stack.is(MagicTags.WANDS), name + " is tagged as a wand");
                helper.assertValueEqual(stack.getMaxStackSize(), 1, "stack limit of " + name);
                if (wand == WizardingItems.NOVICE_WAND) {
                    helper.assertValueEqual(stack.get(DataComponents.ATTRIBUTE_MODIFIERS), ItemAttributeModifiers.EMPTY, "attribute modifiers of " + name);
                } else {
                    helper.assertFalse(stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().isEmpty(), name + " has tier attribute modifiers");
                }
                helper.assertFalse(stack.has(DataComponents.TOOL), name + " is not a tool");
                helper.assertFalse(stack.has(DataComponents.WEAPON), name + " is not a weapon");
                helper.assertValueEqual(stack.getDestroySpeed(Blocks.STONE.defaultBlockState()), 1.0F, "mining speed of " + name);
            }
            helper.succeed();
        });
        TcMagicGameTests.test("wand/lit_state_is_stored_on_the_stack", helper -> {
            ItemStack stack = new ItemStack(WizardingItems.NOVICE_WAND.get());
            helper.assertFalse(WandItem.isLit(stack), "a new wand is not lit");

            WandItem.setLit(stack, true);
            helper.assertTrue(WandItem.isLit(stack), "wand is lit after lighting it");
            helper.assertFalse(ItemStack.isSameItemSameComponents(stack, new ItemStack(WizardingItems.NOVICE_WAND.get())), "a lit wand differs from an unlit one");

            WandItem.setLit(stack, false);
            helper.assertTrue(ItemStack.isSameItemSameComponents(stack, new ItemStack(WizardingItems.NOVICE_WAND.get())), "a wand put out again equals a new one");
            helper.assertTrue(MagicComponents.LIT.get().ignoreSwapAnimation(), "lighting the wand does not replay the equip animation");
            helper.succeed();
        });
        TcMagicGameTests.test("wand/core_is_stored_on_the_stack", helper -> {
            ItemStack plain = new ItemStack(WizardingItems.NOVICE_WAND.get());
            helper.assertValueEqual(WandItem.core(plain), Optional.empty(), "core of a wand made without one");

            ItemStack phoenix = WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.PHOENIX_FEATHER);
            helper.assertValueEqual(WandItem.core(phoenix), Optional.of(WandCores.PHOENIX_FEATHER), "core of a phoenix feather wand");
            helper.assertTrue(phoenix.is(MagicTags.WANDS), "a wand with a core is still a wand");
            helper.assertFalse(
                    ItemStack.isSameItemSameComponents(phoenix, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.UNICORN_HAIR)),
                    "wands of the same tier with different cores differ");

            WandItem.setLit(phoenix, true);
            helper.assertValueEqual(WandItem.core(phoenix), Optional.of(WandCores.PHOENIX_FEATHER), "core of a lit wand");
            helper.succeed();
        });
        TcMagicGameTests.test("wand/use_in_main_hand_casts_selected_spell", helper -> {
            ServerPlayer player = wandHolder(helper, InteractionHand.MAIN_HAND, TestSpells.SELF_A);

            use(player, InteractionHand.MAIN_HAND);

            helper.assertValueEqual(TestSpells.count(player, TestSpells.SELF_A, "apply"), 1, "times the spell took effect");
            helper.succeed();
        });
        TcMagicGameTests.test("wand/use_in_off_hand_only_casts_nothing", helper -> {
            ServerPlayer player = wandHolder(helper, InteractionHand.OFF_HAND, TestSpells.SELF_A);

            use(player, InteractionHand.OFF_HAND);

            helper.assertValueEqual(TestSpells.count(player, TestSpells.SELF_A, "apply"), 0, "times the spell took effect");
            helper.assertValueEqual(CastingGameTests.cooldown(player, TestSpells.SELF_A), 0L, "cooldown");
            helper.succeed();
        });
        TcMagicGameTests.test("wand/all_five_tiers_can_cast_the_same_spell", helper -> {
            for (DeferredItem<WandItem> tier : WizardingItems.WANDS) {
                ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
                MagicData.update(player, data -> data.withLearned(TestSpells.SELF_A));
                equip(player, InteractionHand.MAIN_HAND, new ItemStack(tier.get()));
                helper.assertValueEqual(SpellCasting.cast(player, TestSpells.SELF_A), CastResult.SUCCESS, "cast with " + tier.getId());
            }
            helper.succeed();
        });
        TcMagicGameTests.test("wand/holding_use_key_casts_once", helper -> {
            ServerPlayer player = wandHolder(helper, InteractionHand.MAIN_HAND, TestSpells.TOGGLE);

            use(player, InteractionHand.MAIN_HAND);

            helper.assertTrue(player.isUsingItem(), "the wand stays in use while the key is held");
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(SpellCasting.isActive(player, TestSpells.TOGGLE), "toggle is still on");
                helper.assertValueEqual(TestSpells.count(player, TestSpells.TOGGLE, "begin"), 1, "times the spell began");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("wand/releasing_use_key_ends_channel", helper -> {
            ServerPlayer player = wandHolder(helper, InteractionHand.MAIN_HAND, TestSpells.CHANNEL);
            use(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(SpellCasting.isActive(player, TestSpells.CHANNEL), "channel is running while the key is held");

            player.releaseUsingItem();

            helper.assertFalse(SpellCasting.isActive(player, TestSpells.CHANNEL), "channel ended when the key was let go");
            helper.assertValueEqual(TestSpells.count(player, TestSpells.CHANNEL, "end"), 1, "times the effect was ended");
            helper.succeed();
        });

        registerAttributeBonusTests();
        registerBasicAttackTests();
        registerAffixAndBlankTests();
        registerRecipeTests();
    }

    private static void registerAttributeBonusTests() {
        TcMagicGameTests.test("wand/tier_bonuses_apply_only_in_main_hand", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);

            equip(player, InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.ARCHMAGE_STAFF.get()));
            assertApprox(helper, MagicAttributes.spellPower(player), 2.2, "archmage spell power");
            assertApprox(helper, MagicAttributes.effectiveCooldownReduction(player), 0.15, "archmage cooldown reduction");

            equip(player, InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            assertApprox(helper, MagicAttributes.spellPower(player), 1.0, "spell power after switching to non-wand");
            assertApprox(helper, MagicAttributes.effectiveCooldownReduction(player), 0.0, "cooldown reduction after switching to non-wand");

            equip(player, InteractionHand.OFF_HAND, new ItemStack(WizardingItems.ARCHMAGE_STAFF.get()));
            assertApprox(helper, MagicAttributes.spellPower(player), 1.0, "off-hand wand gives no spell power");
            assertApprox(helper, MagicAttributes.effectiveCooldownReduction(player), 0.0, "off-hand wand gives no cooldown reduction");
            helper.succeed();
        });
        TcMagicGameTests.test("wand/core_bonuses_stack_with_tier_and_coreless_gives_none", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);

            equip(player, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.APPRENTICE_STAFF.get(), WandCores.DRAGON_HEARTSTRING));
            assertApprox(helper, MagicAttributes.spellPower(player), 1.35, "apprentice + dragon heartstring spell power");

            equip(player, InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.APPRENTICE_STAFF.get()));
            assertApprox(helper, MagicAttributes.spellPower(player), 1.25, "coreless apprentice spell power");
            assertApprox(helper, MagicAttributes.effectiveCooldownReduction(player), 0.0, "coreless cooldown reduction");
            assertApprox(helper, MagicAttributes.castRangeMultiplier(player), 1.0, "coreless cast range");
            assertApprox(helper, MagicAttributes.effectDuration(player), 1.0, "coreless effect duration");
            assertApprox(helper, MagicAttributes.effectArea(player), 1.0, "coreless effect area");
            assertApprox(helper, MagicAttributes.critChance(player), 0.05, "coreless crit chance");

            equip(player, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.PHOENIX_FEATHER));
            assertApprox(helper, MagicAttributes.critChance(player), 0.10, "phoenix feather crit chance");

            equip(player, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.UNICORN_HAIR));
            assertApprox(helper, MagicAttributes.effectDuration(player), 1.15, "unicorn hair effect duration");

            equip(player, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.THESTRAL_TAIL_HAIR));
            assertApprox(helper, MagicAttributes.castRangeMultiplier(player), 1.15, "thestral tail hair cast range");

            equip(player, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.THUNDERBIRD_TAIL_FEATHER));
            assertApprox(helper, MagicAttributes.effectArea(player), 1.15, "thunderbird tail feather effect area");
            helper.succeed();
        });
    }

    private static void registerBasicAttackTests() {
        TcMagicGameTests.test("wand/basic_attack_differs_by_core_and_respects_protego", helper -> {
            ServerPlayer phoenixCaster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            equip(phoenixCaster, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.PHOENIX_FEATHER));
            disableCrit(phoenixCaster);
            Zombie phoenixTarget = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 0, 0.5));
            phoenixTarget.setNoGravity(true);
            phoenixCaster.lookAt(EntityAnchorArgument.Anchor.EYES, phoenixTarget.getBoundingBox().getCenter());

            float beforePhoenix = phoenixTarget.getHealth();
            helper.assertValueEqual(SpellCasting.castBasic(phoenixCaster), CastResult.SUCCESS, "phoenix basic cast");
            float phoenixDamage = beforePhoenix - phoenixTarget.getHealth();
            helper.assertTrue(phoenixTarget.isOnFire(), "phoenix basic cast ignites target");
            helper.assertValueEqual(SpellCasting.castBasic(phoenixCaster), CastResult.ON_COOLDOWN, "phoenix immediate cooldown");

            ServerPlayer dragonCaster = TestPlayers.spawn(helper, 0.5, 0, 4.5);
            dragonCaster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            equip(dragonCaster, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.DRAGON_HEARTSTRING));
            Zombie dragonTarget = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 0, 4.5));
            dragonTarget.setNoGravity(true);
            dragonCaster.lookAt(EntityAnchorArgument.Anchor.EYES, dragonTarget.getBoundingBox().getCenter());

            float beforeDragon = dragonTarget.getHealth();
            helper.assertValueEqual(SpellCasting.castBasic(dragonCaster), CastResult.SUCCESS, "dragon basic cast");
            float dragonDamage = beforeDragon - dragonTarget.getHealth();
            helper.assertTrue(dragonDamage > phoenixDamage, "dragon deals more single-hit damage than phoenix");
            helper.assertTrue(dragonTarget.getDeltaMovement().x > phoenixTarget.getDeltaMovement().x, "dragon knocks target farther back");

            ServerPlayer unicornCaster = TestPlayers.spawn(helper, 0.5, 0, 8.5);
            equip(unicornCaster, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.UNICORN_HAIR));
            Zombie unicornTarget = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 0, 8.5));
            unicornTarget.setNoGravity(true);
            unicornCaster.lookAt(EntityAnchorArgument.Anchor.EYES, unicornTarget.getBoundingBox().getCenter());
            helper.assertValueEqual(SpellCasting.castBasic(unicornCaster), CastResult.SUCCESS, "unicorn basic cast");
            helper.assertTrue(unicornTarget.hasEffect(MobEffects.SLOWNESS), "unicorn basic cast applies slowness");

            ServerPlayer corelessCaster = TestPlayers.spawn(helper, 0.5, 0, -3.5);
            corelessCaster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            equip(corelessCaster, InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.NOVICE_WAND.get()));
            Zombie corelessTarget = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 0, -3.5));
            corelessTarget.setNoGravity(true);
            corelessCaster.lookAt(EntityAnchorArgument.Anchor.EYES, corelessTarget.getBoundingBox().getCenter());
            float beforeCoreless = corelessTarget.getHealth();
            helper.assertValueEqual(SpellCasting.castBasic(corelessCaster), CastResult.SUCCESS, "coreless basic cast");
            helper.assertTrue(beforeCoreless - corelessTarget.getHealth() > 0.0F, "coreless wand deals default basic attack damage");
            helper.assertFalse(corelessTarget.isOnFire(), "coreless wand does not ignite");
            helper.assertFalse(corelessTarget.hasEffect(MobEffects.SLOWNESS), "coreless wand does not slow");

            ServerPlayer shieldAttacker = TestPlayers.spawn(helper, 0.5, 0, -7.5);
            equip(shieldAttacker, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.DRAGON_HEARTSTRING));
            ServerPlayer defender = TestPlayers.spawn(helper, 5.5, 0, -7.5);
            TestPlayers.holdWand(defender);
            TestPlayers.makeVulnerable(defender);
            MagicData.update(defender, data -> data.withLearned(WizardingSpells.PROTEGO));
            SpellCasting.pressUse(defender);
            shieldAttacker.lookAt(EntityAnchorArgument.Anchor.EYES, defender.getBoundingBox().getCenter());
            SpellCasting.castBasic(shieldAttacker);
            helper.assertValueEqual(defender.getHealth(), defender.getMaxHealth(), "protego blocks instant basic cast");

            helper.runAfterDelay(7, () -> {
                helper.assertValueEqual(SpellCasting.castBasic(phoenixCaster), CastResult.SUCCESS, "phoenix ready after 6 ticks");
                helper.assertValueEqual(SpellCasting.castBasic(dragonCaster), CastResult.ON_COOLDOWN, "dragon still on cooldown at 7 ticks");
                helper.succeed();
            });
        });

        TcMagicGameTests.test("wand/same_core_on_archmage_scales_damage_by_spell_power", helper -> {
            ServerPlayer noviceCaster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            ItemStack novicePhoenix = WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.PHOENIX_FEATHER);
            equip(noviceCaster, InteractionHand.MAIN_HAND, novicePhoenix);
            disableCrit(noviceCaster);
            Cow noviceTarget = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(5.5, 0, 0.5));
            noviceTarget.setNoGravity(true);
            noviceCaster.lookAt(EntityAnchorArgument.Anchor.EYES, noviceTarget.getBoundingBox().getCenter());

            ServerPlayer archmageCaster = TestPlayers.spawn(helper, 0.5, 0, 4.5);
            ItemStack archmagePhoenix = WizardingItems.wandStack(WizardingItems.ARCHMAGE_STAFF.get(), WandCores.PHOENIX_FEATHER);
            equip(archmageCaster, InteractionHand.MAIN_HAND, archmagePhoenix);
            disableCrit(archmageCaster);
            Cow archmageTarget = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(5.5, 0, 4.5));
            archmageTarget.setNoGravity(true);
            archmageCaster.lookAt(EntityAnchorArgument.Anchor.EYES, archmageTarget.getBoundingBox().getCenter());

            WandBasicAttack noviceAttack = WandItem.basicAttack(novicePhoenix);
            WandBasicAttack archmageAttack = WandItem.basicAttack(archmagePhoenix);
            helper.assertValueEqual(archmageAttack.cooldownTicks(), noviceAttack.cooldownTicks(), "same core cooldown across tiers");
            helper.assertValueEqual(archmageAttack.range(), noviceAttack.range(), "same core range across tiers");

            float beforeNovice = noviceTarget.getHealth();
            float beforeArchmage = archmageTarget.getHealth();
            SpellCasting.castBasic(noviceCaster);
            SpellCasting.castBasic(archmageCaster);
            float noviceTaken = beforeNovice - noviceTarget.getHealth();
            float archmageTaken = beforeArchmage - archmageTarget.getHealth();
            assertApprox(helper, noviceTaken, 2.0, "novice phoenix damage on unarmored target");
            assertApprox(helper, archmageTaken, noviceTaken * 2.2, "archmage deals 2.2x damage of novice");
            helper.succeed();
        });

        TcMagicGameTests.test("wand/thestral_core_pierces_up_to_three_targets", helper -> {
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            equip(caster, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.THESTRAL_TAIL_HAIR));

            Creeper first = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 0.5));
            Creeper second = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(6.5, 0, 0.5));
            Creeper third = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(9.5, 0, 0.5));
            Creeper fourth = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(12.5, 0, 0.5));
            for (Creeper creeper : List.of(first, second, third, fourth)) {
                creeper.setNoGravity(true);
            }
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(3.5, caster.getEyeHeight(), 0.5)));

            helper.assertValueEqual(SpellCasting.castBasic(caster), CastResult.SUCCESS, "pierce cast");
            helper.assertTrue(first.getHealth() < first.getMaxHealth(), "first creeper hit");
            helper.assertTrue(second.getHealth() < second.getMaxHealth(), "second creeper hit");
            helper.assertTrue(third.getHealth() < third.getMaxHealth(), "third creeper hit");
            helper.assertValueEqual(fourth.getHealth(), fourth.getMaxHealth(), "fourth creeper untouched");
            helper.succeed();
        });

        TcMagicGameTests.test("wand/thunderbird_core_chains_to_nearby_target", helper -> {
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            caster.getAttribute(MagicAttributes.CRIT_CHANCE).setBaseValue(0.0);
            equip(caster, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.THUNDERBIRD_TAIL_FEATHER));

            Cow primary = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(5.5, 0, 0.5));
            Cow nearby = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(5.5, 0, 3.5));
            Cow far = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(5.5, 0, 6.5));
            for (Cow cow : List.of(primary, nearby, far)) {
                cow.setNoGravity(true);
            }
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, primary.getBoundingBox().getCenter());

            helper.assertValueEqual(SpellCasting.castBasic(caster), CastResult.SUCCESS, "chain cast");
            float primaryTaken = primary.getMaxHealth() - primary.getHealth();
            float nearbyTaken = nearby.getMaxHealth() - nearby.getHealth();
            assertApprox(helper, primaryTaken, 2.5, "primary cow took 2.5 damage");
            assertApprox(helper, nearbyTaken, 1.5, "nearby cow took 60% chained damage");
            helper.assertValueEqual(far.getHealth(), far.getMaxHealth(), "far cow out of chain range");
            helper.succeed();
        });

        TcMagicGameTests.test("wand/basic_attack_carries_core_element", helper -> {
            ServerPlayer iceCaster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            disableCrit(iceCaster);
            equip(iceCaster, InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.UNICORN_HAIR));
            Blaze iceTarget = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(5.5, 0, 0.5));
            iceTarget.setNoGravity(true);
            iceCaster.lookAt(EntityAnchorArgument.Anchor.EYES, iceTarget.getBoundingBox().getCenter());

            ServerPlayer plainCaster = TestPlayers.spawn(helper, 0.5, 0, 4.5);
            disableCrit(plainCaster);
            equip(plainCaster, InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.NOVICE_WAND.get()));
            Blaze plainTarget = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(5.5, 0, 4.5));
            plainTarget.setNoGravity(true);
            plainCaster.lookAt(EntityAnchorArgument.Anchor.EYES, plainTarget.getBoundingBox().getCenter());

            SpellCasting.castBasic(iceCaster);
            SpellCasting.castBasic(plainCaster);
            assertApprox(helper, iceTarget.getMaxHealth() - iceTarget.getHealth(), 4.5, "unicorn hair (ice) deals 1.5x to blaze (3 -> 4.5)");
            assertApprox(helper, plainTarget.getMaxHealth() - plainTarget.getHealth(), 3.0, "coreless wand deals neutral 1.0x to blaze");
            helper.succeed();
        });
    }

    private static void registerAffixAndBlankTests() {
        TcMagicGameTests.test("wand/affix_wand_casts_and_applies_affix_to_matching_tags_only", helper -> {
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            equip(caster, InteractionHand.MAIN_HAND, WizardingItems.defaultStack(WizardingItems.EMBER_STAFF));
            disableCrit(caster);
            MagicData.update(caster, data -> data.withLearned(WizardingSpells.INCENDIO).withLearned(WizardingSpells.GLACIUS));

            Creeper fireTarget = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 0.5));
            fireTarget.setNoGravity(true);
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, fireTarget.getBoundingBox().getCenter());
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.INCENDIO), CastResult.SUCCESS, "cast incendio with ember staff");

            ServerPlayer iceCaster = TestPlayers.spawn(helper, 0.5, 0, 5.5);
            equip(iceCaster, InteractionHand.MAIN_HAND, WizardingItems.defaultStack(WizardingItems.EMBER_STAFF));
            disableCrit(iceCaster);
            MagicData.update(iceCaster, data -> data.withLearned(WizardingSpells.GLACIUS));
            Creeper iceTarget = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 5.5));
            iceTarget.setNoGravity(true);
            iceCaster.lookAt(EntityAnchorArgument.Anchor.EYES, iceTarget.getBoundingBox().getCenter());
            helper.assertValueEqual(SpellCasting.cast(iceCaster, WizardingSpells.GLACIUS), CastResult.SUCCESS, "cast glacius with ember staff");

            equip(iceCaster, InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.NOVICE_WAND.get()));
            equip(iceCaster, InteractionHand.OFF_HAND, WizardingItems.defaultStack(WizardingItems.EMBER_STAFF));
            MagicData.update(iceCaster, data -> data.withLearned(WizardingSpells.INCENDIO));
            Creeper offhandTarget = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(3.5, 0, 10.5));
            offhandTarget.setNoGravity(true);
            iceCaster.lookAt(EntityAnchorArgument.Anchor.EYES, offhandTarget.getBoundingBox().getCenter());
            helper.assertValueEqual(SpellCasting.cast(iceCaster, WizardingSpells.INCENDIO), CastResult.SUCCESS, "cast incendio with ember in off-hand");

            helper.runAfterDelay(4, () -> {
                assertApprox(helper, fireTarget.getMaxHealth() - fireTarget.getHealth(), 15.6, "incendio with ember staff deals 8 * 1.5 * 1.3 = 15.6");
                assertApprox(helper, iceTarget.getMaxHealth() - iceTarget.getHealth(), 10.5, "glacius is scaled only by spell power (7 * 1.5)");
                assertApprox(helper, offhandTarget.getMaxHealth() - offhandTarget.getHealth(), 8.0, "off-hand ember staff does not buff incendio");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("wand/talent_added_tag_triggers_prospector_affix", helper -> {
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            equip(caster, InteractionHand.MAIN_HAND, WizardingItems.defaultStack(WizardingItems.PROSPECTOR_STAFF));
            MagicData.update(caster, data -> data.withLearned(WizardingSpells.ACCIO));

            MagicData.update(caster, data -> data
                    .withSpellTalents(WizardingSpells.ACCIO, List.of("range_1", "cooldown_2", "entangle")));
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.ACCIO), CastResult.SUCCESS, "accio without scavenger");
            long baseCooldown = CastingGameTests.cooldown(caster, WizardingSpells.ACCIO);
            helper.assertValueEqual(baseCooldown, 64L, "accio cooldown without gathering tag ((4.0 - 0.8)s)");

            MagicData.update(caster, data -> data
                    .withCooldown(WizardingSpells.ACCIO, 0L, helper.getLevel().getGameTime())
                    .withSpellTalents(WizardingSpells.ACCIO, List.of("range_1", "cooldown_2", "scavenger")));
            helper.assertValueEqual(SpellCasting.cast(caster, WizardingSpells.ACCIO), CastResult.SUCCESS, "accio with scavenger");
            long modifiedCooldown = CastingGameTests.cooldown(caster, WizardingSpells.ACCIO);
            helper.assertTrue(modifiedCooldown < baseCooldown - 10L, "prospector affix shortens accio cooldown once scavenger adds gathering tag: " + modifiedCooldown);
            helper.succeed();
        });
        TcMagicGameTests.test("wand/staff_blank_cannot_cast", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            MagicData.update(player, data -> data.withLearned(TestSpells.SELF_A));
            equip(player, InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.APPRENTICE_STAFF_BLANK.get()));

            helper.assertFalse(player.getMainHandItem().is(MagicTags.WANDS), "staff blank is not tagged as a wand");
            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.NO_WAND, "staff blank cannot cast spells");
            helper.assertValueEqual(SpellCasting.castBasic(player), CastResult.NO_WAND, "staff blank cannot fire basic attack");
            helper.assertValueEqual(TestSpells.count(player, TestSpells.SELF_A, "apply"), 0, "spell did not execute");
            helper.succeed();
        });
    }

    private static void registerRecipeTests() {
        CORE_MATERIALS.forEach((core, coreMaterial) -> TcMagicGameTests.test(
                "recipe/novice_wand_" + core.getPath(), helper -> {
                    assertCrafts3x3(helper, List.of(
                                    ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(coreMaterial),
                                    ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY,
                                    new ItemStack(Items.STICK), ItemStack.EMPTY, ItemStack.EMPTY),
                            WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), core));
                    helper.succeed();
                }));
        TcMagicGameTests.test("recipe/wand_needs_core_material", helper -> {
            helper.assertTrue(craft3x3(helper, List.of(
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                    ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY,
                    new ItemStack(Items.STICK), ItemStack.EMPTY, ItemStack.EMPTY)).isEmpty(), "sticks alone make nothing");
            helper.assertTrue(craft3x3(helper, List.of(
                    new ItemStack(Items.FEATHER), new ItemStack(Items.STICK), new ItemStack(Items.STICK),
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY)).isEmpty(), "shapeless arrangement does not craft novice wand");
            helper.succeed();
        });
        TcMagicGameTests.test("recipe/crafting_creates_staff_blanks_in_staff_shape", helper -> {
            assertCrafts3x3(helper, List.of(
                    ItemStack.EMPTY, new ItemStack(WizardingItems.MOONDEW_DROP.get()), new ItemStack(Items.AMETHYST_SHARD),
                    ItemStack.EMPTY, new ItemStack(Items.STICK), new ItemStack(WizardingItems.MOONDEW_DROP.get()),
                    new ItemStack(Items.STICK), ItemStack.EMPTY, ItemStack.EMPTY),
                    new ItemStack(WizardingItems.APPRENTICE_STAFF_BLANK.get()));
            assertCrafts3x3(helper, List.of(
                    ItemStack.EMPTY, new ItemStack(WizardingItems.DEMENTOR_SHROUD.get()), new ItemStack(Items.DIAMOND),
                    ItemStack.EMPTY, new ItemStack(Items.BLAZE_ROD), new ItemStack(WizardingItems.TENTACULA_LEAF.get()),
                    new ItemStack(WizardingItems.TROLL_TUSK.get()), ItemStack.EMPTY, ItemStack.EMPTY),
                    new ItemStack(WizardingItems.UMBRAL_STAFF_BLANK.get()));
            assertCrafts3x3(helper, List.of(
                    ItemStack.EMPTY, new ItemStack(WizardingItems.MOONSTONE.get()), new ItemStack(WizardingItems.ECLIPSE_CORE.get()),
                    ItemStack.EMPTY, new ItemStack(Items.BLAZE_ROD), new ItemStack(WizardingItems.MOONSTONE.get()),
                    new ItemStack(Items.NETHERITE_INGOT), ItemStack.EMPTY, ItemStack.EMPTY),
                    new ItemStack(WizardingItems.ARCHMAGE_STAFF_BLANK.get()));
            helper.succeed();
        });
        TcMagicGameTests.test("recipe/smithing_upgrades_all_tiers_and_preserves_core", helper -> {
            ItemStack noviceUnicorn = WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.UNICORN_HAIR);
            ItemStack apprentice = smith(helper, ItemStack.EMPTY, noviceUnicorn, new ItemStack(WizardingItems.APPRENTICE_STAFF_BLANK.get())).orElseThrow();
            assertSameStack(helper, Optional.of(apprentice), WizardingItems.wandStack(WizardingItems.APPRENTICE_STAFF.get(), WandCores.UNICORN_HAIR), "apprentice upgrade");

            ItemStack runed = smith(helper, ItemStack.EMPTY, apprentice, new ItemStack(WizardingItems.RUNED_STAFF_BLANK.get())).orElseThrow();
            assertSameStack(helper, Optional.of(runed), WizardingItems.wandStack(WizardingItems.RUNED_STAFF.get(), WandCores.UNICORN_HAIR), "runed upgrade");

            ItemStack umbral = smith(helper, ItemStack.EMPTY, runed, new ItemStack(WizardingItems.UMBRAL_STAFF_BLANK.get())).orElseThrow();
            assertSameStack(helper, Optional.of(umbral), WizardingItems.wandStack(WizardingItems.UMBRAL_STAFF.get(), WandCores.UNICORN_HAIR), "umbral upgrade");

            ItemStack archmage = smith(helper, ItemStack.EMPTY, umbral, new ItemStack(WizardingItems.ARCHMAGE_STAFF_BLANK.get())).orElseThrow();
            assertSameStack(helper, Optional.of(archmage), WizardingItems.wandStack(WizardingItems.ARCHMAGE_STAFF.get(), WandCores.UNICORN_HAIR), "archmage upgrade");

            helper.assertTrue(smith(helper, ItemStack.EMPTY, noviceUnicorn, new ItemStack(WizardingItems.RUNED_STAFF_BLANK.get())).isEmpty(), "cannot skip tiers");
            helper.assertTrue(smith(helper, ItemStack.EMPTY, archmage, new ItemStack(WizardingItems.ARCHMAGE_STAFF_BLANK.get())).isEmpty(), "archmage cannot upgrade further");
            helper.assertTrue(smith(helper, ItemStack.EMPTY, WizardingItems.defaultStack(WizardingItems.EMBER_STAFF), new ItemStack(WizardingItems.UMBRAL_STAFF_BLANK.get())).isEmpty(), "affix wand cannot upgrade");
            helper.succeed();
        });
        TcMagicGameTests.test("recipe/smithing_swaps_and_adds_wand_core", helper -> {
            ItemStack runedPhoenix = WizardingItems.wandStack(WizardingItems.RUNED_STAFF.get(), WandCores.PHOENIX_FEATHER);
            Optional<ItemStack> swapped = smith(helper, ItemStack.EMPTY, runedPhoenix, new ItemStack(Items.LEATHER));
            assertSameStack(helper, swapped, WizardingItems.wandStack(WizardingItems.RUNED_STAFF.get(), WandCores.DRAGON_HEARTSTRING), "swapped core on runed staff");

            ItemStack corelessUmbral = new ItemStack(WizardingItems.UMBRAL_STAFF.get());
            Optional<ItemStack> infused = smith(helper, ItemStack.EMPTY, corelessUmbral, new ItemStack(Items.FEATHER));
            assertSameStack(helper, infused, WizardingItems.wandStack(WizardingItems.UMBRAL_STAFF.get(), WandCores.PHOENIX_FEATHER), "coreless umbral staff infused with phoenix feather");

            ItemStack noviceUnicorn = WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.UNICORN_HAIR);
            Optional<ItemStack> fittedTroll = smith(helper, ItemStack.EMPTY, noviceUnicorn, new ItemStack(WizardingItems.TROLL_WHISKER.get()));
            assertSameStack(helper, fittedTroll, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.TROLL_WHISKER), "fitted troll whisker core");

            ItemStack emberPhoenix = WizardingItems.defaultStack(WizardingItems.EMBER_STAFF);
            Optional<ItemStack> emberUnicorn = smith(helper, ItemStack.EMPTY, emberPhoenix, new ItemStack(Items.STRING));
            assertSameStack(helper, emberUnicorn, WizardingItems.wandStack(WizardingItems.EMBER_STAFF.get(), WandCores.UNICORN_HAIR), "affix wand can swap core");
            helper.succeed();
        });
    }

    /** A player who has learned the spells and holds the novice wand in the given hand only. */
    private static ServerPlayer wandHolder(GameTestHelper helper, InteractionHand hand, Identifier... spells) {
        ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
        equip(player, hand, new ItemStack(WizardingItems.NOVICE_WAND.get()));
        for (Identifier spell : spells) {
            MagicData.update(player, data -> data.withLearned(spell));
        }
        return player;
    }

    private static void equip(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        player.setItemInHand(hand, stack);
        player.doTick();
    }

    private static void disableCrit(ServerPlayer player) {
        var attr = player.getAttribute(MagicAttributes.CRIT_CHANCE);
        attr.setBaseValue(0.0);
        Identifier modId = TcMagic.id("test_disable_crit");
        attr.removeModifier(modId);
        attr.addTransientModifier(new AttributeModifier(
                modId, -1.0, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void assertApprox(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 1.0E-4, what + " expected " + expected + " but was " + actual);
    }

    /** Presses the use key the way the server handles a client's use-item packet. */
    private static void use(ServerPlayer player, InteractionHand hand) {
        player.gameMode.useItem(player, player.level(), player.getItemInHand(hand), hand);
    }

    /** Lays the nine stacks out on a 3x3 crafting grid, row by row. */
    private static Optional<ItemStack> craft3x3(GameTestHelper helper, List<ItemStack> grid) {
        CraftingInput input = CraftingInput.of(3, 3, new ArrayList<>(grid));
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input));
    }

    private static Optional<ItemStack> smith(GameTestHelper helper, ItemStack template, ItemStack base, ItemStack addition) {
        SmithingRecipeInput input = new SmithingRecipeInput(template, base, addition);
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.SMITHING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input));
    }

    private static void assertCrafts3x3(GameTestHelper helper, List<ItemStack> grid, ItemStack expected) {
        assertSameStack(helper, craft3x3(helper, grid), expected, "crafting result");
        List<ItemStack> mirrored = new ArrayList<>(grid);
        Collections.swap(mirrored, 0, 2);
        Collections.swap(mirrored, 3, 5);
        Collections.swap(mirrored, 6, 8);
        assertSameStack(helper, craft3x3(helper, mirrored), expected, "crafting result when mirrored");
    }

    private static void assertSameStack(GameTestHelper helper, Optional<ItemStack> actual, ItemStack expected, String what) {
        helper.assertTrue(actual.isPresent() && ItemStack.matches(actual.get(), expected), what + " should be " + expected + " but was " + actual);
    }
}
