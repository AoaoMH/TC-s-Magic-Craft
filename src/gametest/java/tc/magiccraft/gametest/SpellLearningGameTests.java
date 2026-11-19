package tc.magiccraft.gametest;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import tc.magiccraft.core.MagicItems;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.spell.SpellText;

/** How players come to know spells: spell books and the administrator commands. */
final class SpellLearningGameTests {
    private SpellLearningGameTests() {
    }

    static void register() {
        TcMagicGameTests.test("book/teaches_its_spell_and_is_used_up", helper -> {
            ServerPlayer player = reader(helper, TestSpells.SELF_A);

            read(player);

            helper.assertValueEqual(MagicData.of(player).learnedSpells(), List.of(TestSpells.SELF_A), "learned spells");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the book is used up");
            helper.succeed();
        });
        TcMagicGameTests.test("book/known_spell_keeps_the_book", helper -> {
            ServerPlayer player = reader(helper, TestSpells.SELF_A);
            MagicData before = MagicData.update(player, data -> data.withLearned(TestSpells.SELF_A));

            read(player);

            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "books left in hand");
            helper.assertValueEqual(MagicData.of(player), before, "magic data");
            helper.succeed();
        });
        TcMagicGameTests.test("book/only_the_first_spell_learned_is_selected", helper -> {
            ServerPlayer player = reader(helper, TestSpells.SELF_B);
            read(player);
            helper.assertValueEqual(MagicData.of(player).selectedSpell(), Optional.of(TestSpells.SELF_B), "selected spell after the first book");

            player.setItemInHand(InteractionHand.MAIN_HAND, MagicItems.spellBook(TestSpells.SELF_A));
            read(player);

            helper.assertValueEqual(MagicData.of(player).learnedSpells(), List.of(TestSpells.SELF_B, TestSpells.SELF_A), "learned spells");
            helper.assertValueEqual(MagicData.of(player).selectedSpell(), Optional.of(TestSpells.SELF_B), "selected spell after the second book");
            helper.succeed();
        });
        TcMagicGameTests.test("book/is_named_after_its_spell", helper -> {
            ItemStack book = MagicItems.spellBook(TestSpells.SELF_A);
            ItemStack other = MagicItems.spellBook(TestSpells.SELF_B);

            helper.assertTrue(book.getHoverName().toString().contains(SpellText.nameKey(TestSpells.SELF_A)), "the name mentions the spell: " + book.getHoverName());
            helper.assertFalse(ItemStack.isSameItemSameComponents(book, other), "books of different spells do not stack");
            helper.succeed();
        });
        TcMagicGameTests.test("book/unknown_spell_does_nothing", helper -> {
            ServerPlayer player = reader(helper, TcMagicGameTests.id("no_such_spell"));

            read(player);

            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "books left in hand");
            helper.assertValueEqual(MagicData.of(player), MagicData.EMPTY, "magic data");
            helper.succeed();
        });
        TcMagicGameTests.test("command/learn_teaches_the_spell", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);

            run(helper, admin(helper), "tcmagic spell learn " + player.getScoreboardName() + " " + TestSpells.SELF_A);

            helper.assertValueEqual(MagicData.of(player).learnedSpells(), List.of(TestSpells.SELF_A), "learned spells");
            helper.succeed();
        });
        TcMagicGameTests.test("command/forgetting_the_selected_spell_selects_nothing", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            MagicData.update(player, data -> data.withLearned(TestSpells.SELF_A).withLearned(TestSpells.SELF_B));

            run(helper, admin(helper), "tcmagic spell forget " + player.getScoreboardName() + " " + TestSpells.SELF_A);

            helper.assertValueEqual(MagicData.of(player).learnedSpells(), List.of(TestSpells.SELF_B), "learned spells");
            helper.assertValueEqual(MagicData.of(player).selectedSpell(), Optional.empty(), "selected spell");
            helper.succeed();
        });
        TcMagicGameTests.test("command/unknown_spell_is_refused", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);

            run(helper, admin(helper), "tcmagic spell learn " + player.getScoreboardName() + " " + TcMagicGameTests.id("no_such_spell"));

            helper.assertValueEqual(MagicData.of(player), MagicData.EMPTY, "magic data");
            helper.succeed();
        });
        TcMagicGameTests.test("command/players_without_permission_are_refused", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            MagicData before = MagicData.update(player, data -> data.withLearned(TestSpells.SELF_B));

            run(helper, player.createCommandSourceStack(), "tcmagic spell learn " + player.getScoreboardName() + " " + TestSpells.SELF_A);
            run(helper, player.createCommandSourceStack(), "tcmagic spell forget " + player.getScoreboardName() + " " + TestSpells.SELF_B);

            helper.assertValueEqual(MagicData.of(player), before, "magic data");
            helper.succeed();
        });
    }

    /** Verifies each spell's shapeless spell book crafting recipe against its expected material. */
    static void registerBookRecipes(Map<Identifier, Item> materials) {
        materials.forEach((spell, ingredient) -> TcMagicGameTests.test("recipe/spell_book_" + spell.getPath(), helper -> {
            CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(ingredient)));
            Optional<ItemStack> crafted = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                    .map(recipe -> recipe.value().assemble(input));
            helper.assertTrue(crafted.isPresent() && ItemStack.matches(crafted.get(), MagicItems.spellBook(spell)),
                    "crafting result for " + spell + ": " + crafted);
            helper.succeed();
        }));
    }

    /** A player holding a book of the given spell. */
    private static ServerPlayer reader(GameTestHelper helper, Identifier spell) {
        ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, MagicItems.spellBook(spell));
        return player;
    }

    private static void read(ServerPlayer player) {
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static CommandSourceStack admin(GameTestHelper helper) {
        return helper.getLevel().getServer().createCommandSourceStack().withSuppressedOutput();
    }

    private static void run(GameTestHelper helper, CommandSourceStack source, String command) {
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, command);
    }
}
