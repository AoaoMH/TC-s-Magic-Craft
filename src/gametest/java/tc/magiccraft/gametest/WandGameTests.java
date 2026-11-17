package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredItem;
import tc.magiccraft.content.wizarding.WandCores;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicComponents;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.player.MagicData;

/** The wand items themselves: what they are, how they are crafted and how using one casts. */
final class WandGameTests {
    private static final Map<DeferredItem<WandItem>, Item> WOOD_MATERIALS = Map.of(
            WizardingItems.HOLLY_WAND, Items.SPRUCE_SAPLING,
            WizardingItems.VINE_WAND, Items.VINE,
            WizardingItems.HAWTHORN_WAND, Items.SWEET_BERRIES);
    private static final Map<Identifier, Item> CORE_MATERIALS = Map.of(
            WandCores.PHOENIX_FEATHER, Items.FEATHER,
            WandCores.UNICORN_HAIR, Items.STRING,
            WandCores.DRAGON_HEARTSTRING, Items.LEATHER);

    private WandGameTests() {
    }

    static void register() {
        TcMagicGameTests.test("wand/each_wand_is_a_plain_unstackable_wand", helper -> {
            for (DeferredItem<WandItem> wand : WizardingItems.WANDS) {
                ItemStack stack = new ItemStack(wand.get());
                String name = wand.getId().toString();
                helper.assertTrue(stack.is(MagicTags.WANDS), name + " is tagged as a wand");
                helper.assertValueEqual(stack.getMaxStackSize(), 1, "stack limit of " + name);
                helper.assertValueEqual(stack.get(DataComponents.ATTRIBUTE_MODIFIERS), ItemAttributeModifiers.EMPTY, "attribute modifiers of " + name);
                helper.assertFalse(stack.has(DataComponents.TOOL), name + " is not a tool");
                helper.assertFalse(stack.has(DataComponents.WEAPON), name + " is not a weapon");
                helper.assertValueEqual(stack.getDestroySpeed(Blocks.STONE.defaultBlockState()), 1.0F, "mining speed of " + name);
            }
            helper.succeed();
        });
        TcMagicGameTests.test("wand/lit_state_is_stored_on_the_stack", helper -> {
            ItemStack stack = new ItemStack(WizardingItems.HOLLY_WAND.get());
            helper.assertFalse(WandItem.isLit(stack), "a new wand is not lit");

            WandItem.setLit(stack, true);
            helper.assertTrue(WandItem.isLit(stack), "wand is lit after lighting it");
            helper.assertFalse(ItemStack.isSameItemSameComponents(stack, new ItemStack(WizardingItems.HOLLY_WAND.get())), "a lit wand differs from an unlit one");

            WandItem.setLit(stack, false);
            helper.assertTrue(ItemStack.isSameItemSameComponents(stack, new ItemStack(WizardingItems.HOLLY_WAND.get())), "a wand put out again equals a new one");
            helper.assertTrue(MagicComponents.LIT.get().ignoreSwapAnimation(), "lighting the wand does not replay the equip animation");
            helper.succeed();
        });
        TcMagicGameTests.test("wand/core_is_stored_on_the_stack", helper -> {
            ItemStack plain = new ItemStack(WizardingItems.HOLLY_WAND.get());
            helper.assertValueEqual(WandItem.core(plain), Optional.empty(), "core of a wand made without one");

            ItemStack phoenix = WizardingItems.wandStack(WizardingItems.HOLLY_WAND.get(), WandCores.PHOENIX_FEATHER);
            helper.assertValueEqual(WandItem.core(phoenix), Optional.of(WandCores.PHOENIX_FEATHER), "core of a phoenix feather wand");
            helper.assertTrue(phoenix.is(MagicTags.WANDS), "a wand with a core is still a wand");
            helper.assertFalse(
                    ItemStack.isSameItemSameComponents(phoenix, WizardingItems.wandStack(WizardingItems.HOLLY_WAND.get(), WandCores.UNICORN_HAIR)),
                    "wands of the same wood with different cores differ");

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
        WOOD_MATERIALS.forEach((wand, wood) -> CORE_MATERIALS.forEach((core, coreMaterial) -> TcMagicGameTests.test(
                "recipe/" + wand.getId().getPath() + "_" + core.getPath(), helper -> {
                    assertCrafts(helper, List.of(new ItemStack(wood), new ItemStack(coreMaterial), new ItemStack(Items.STICK), ItemStack.EMPTY),
                            WizardingItems.wandStack(wand.get(), core));
                    helper.succeed();
                })));
        TcMagicGameTests.test("recipe/wand_needs_both_wood_and_core", helper -> {
            ItemStack stick = new ItemStack(Items.STICK);
            helper.assertTrue(craft(helper, List.of(ItemStack.EMPTY, ItemStack.EMPTY, stick, ItemStack.EMPTY)).isEmpty(), "a stick alone makes nothing");
            helper.assertTrue(craft(helper, List.of(new ItemStack(Items.VINE), ItemStack.EMPTY, stick, ItemStack.EMPTY)).isEmpty(), "wood without a core makes nothing");
            helper.assertTrue(craft(helper, List.of(ItemStack.EMPTY, new ItemStack(Items.FEATHER), stick, ItemStack.EMPTY)).isEmpty(), "a core without wood makes nothing");
            helper.succeed();
        });
        TcMagicGameTests.test("wand/basic_cast_varies_by_wood_and_respects_protego", helper -> {
            ServerPlayer hollyCaster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            hollyCaster.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.HOLLY_WAND.get()));
            Zombie hollyTarget = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(6.5, 0, 0.5));
            hollyTarget.setNoGravity(true);
            hollyCaster.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, hollyTarget.getBoundingBox().getCenter());

            float beforeHolly = hollyTarget.getHealth();
            helper.assertValueEqual(SpellCasting.castBasic(hollyCaster), CastResult.SUCCESS, "holly basic cast");
            helper.assertValueEqual(beforeHolly - hollyTarget.getHealth(), WizardingItems.HOLLY_WAND.get().basicAttack().damage(), "holly instant damage");
            helper.assertValueEqual(SpellCasting.castBasic(hollyCaster), CastResult.ON_COOLDOWN, "basic cast cooldown gating");

            ServerPlayer vineCaster = TestPlayers.spawn(helper, 0.5, 0, 3.5);
            vineCaster.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.VINE_WAND.get()));
            Zombie vineTarget = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(6.5, 0, 3.5));
            vineTarget.setNoGravity(true);
            vineCaster.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, vineTarget.getBoundingBox().getCenter());
            helper.assertValueEqual(SpellCasting.castBasic(vineCaster), CastResult.SUCCESS, "vine basic cast");
            helper.assertTrue(vineTarget.hasEffect(MobEffects.SLOWNESS), "vine wand basic cast applies slowness");

            ServerPlayer hawthornCaster = TestPlayers.spawn(helper, 0.5, 0, 6.5);
            hawthornCaster.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WizardingItems.HAWTHORN_WAND.get()));
            ServerPlayer defender = TestPlayers.spawn(helper, 6.5, 0, 6.5);
            TestPlayers.holdWand(defender);
            TestPlayers.makeVulnerable(defender);
            MagicData.update(defender, data -> data.withLearned(WizardingSpells.PROTEGO));
            SpellCasting.pressUse(defender);
            hawthornCaster.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, defender.getBoundingBox().getCenter());
            SpellCasting.castBasic(hawthornCaster);
            helper.assertValueEqual(defender.getHealth(), defender.getMaxHealth(), "protego blocks instant basic cast");
            helper.succeed();
        });
    }

    /** A player who has learned the spells and holds the holly wand in the given hand only. */
    private static ServerPlayer wandHolder(GameTestHelper helper, InteractionHand hand, Identifier... spells) {
        ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
        player.setItemInHand(hand, new ItemStack(WizardingItems.HOLLY_WAND.get()));
        for (Identifier spell : spells) {
            MagicData.update(player, data -> data.withLearned(spell));
        }
        return player;
    }

    /** Presses the use key the way the server handles a client's use-item packet. */
    private static void use(ServerPlayer player, InteractionHand hand) {
        player.gameMode.useItem(player, player.level(), player.getItemInHand(hand), hand);
    }

    /** Lays the four stacks out on a 2x2 crafting grid, row by row. */
    private static Optional<ItemStack> craft(GameTestHelper helper, List<ItemStack> grid) {
        CraftingInput input = CraftingInput.of(2, 2, new ArrayList<>(grid));
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input));
    }

    private static void assertCrafts(GameTestHelper helper, List<ItemStack> grid, ItemStack expected) {
        assertSameStack(helper, craft(helper, grid), expected, "crafting result");
        List<ItemStack> mirrored = new ArrayList<>(grid);
        Collections.swap(mirrored, 0, 1);
        Collections.swap(mirrored, 2, 3);
        assertSameStack(helper, craft(helper, mirrored), expected, "crafting result when mirrored");
    }

    private static void assertSameStack(GameTestHelper helper, Optional<ItemStack> actual, ItemStack expected, String what) {
        helper.assertTrue(actual.isPresent() && ItemStack.matches(actual.get(), expected), what + " should be " + expected + " but was " + actual);
    }
}
