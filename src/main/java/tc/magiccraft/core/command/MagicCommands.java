package tc.magiccraft.core.command;

import java.util.Collection;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.player.SpellLearning;
import tc.magiccraft.core.progression.MagicProgress;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.SpellText;

/** {@code /tcmagic} administrative commands for spells, magic level, and talents. */
@EventBusSubscriber(modid = TcMagic.MODID)
final class MagicCommands {
    private static final String PLAYERS = "players";
    private static final String SPELL = "spell";
    private static final String LEVEL = "level";
    private static final String AMOUNT = "amount";
    private static final DynamicCommandExceptionType UNKNOWN_SPELL = new DynamicCommandExceptionType(
            id -> Component.translatableEscape("commands.tcmagic.spell.unknown", id));

    private MagicCommands() {
    }

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("tcmagic")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("spell")
                        .then(Commands.literal("learn").then(spellArguments(true)))
                        .then(Commands.literal("forget").then(spellArguments(false))))
                .then(Commands.literal("progress")
                        .then(Commands.literal("setlevel")
                                .then(Commands.argument(PLAYERS, EntityArgument.players())
                                        .then(Commands.argument(LEVEL, IntegerArgumentType.integer(MagicProgress.MIN_LEVEL, MagicProgress.MAX_LEVEL))
                                                .executes(MagicCommands::setLevel)))))
                .then(Commands.literal("talent")
                        .then(Commands.literal("reset")
                                .then(Commands.argument(PLAYERS, EntityArgument.players())
                                        .executes(MagicCommands::resetTalents)))
                        .then(Commands.literal("bonus")
                                .then(Commands.argument(PLAYERS, EntityArgument.players())
                                        .then(Commands.argument(AMOUNT, IntegerArgumentType.integer(0))
                                                .executes(MagicCommands::setBonusPoints))))));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> spellArguments(boolean learn) {
        ArgumentType<Identifier> spellType = IdentifierArgument.id();
        return Commands.argument(PLAYERS, EntityArgument.players())
                .then(Commands.argument(SPELL, spellType)
                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(MagicRegistries.SPELLS.keySet(), builder))
                        .executes(context -> change(context, learn)));
    }

    private static int change(CommandContext<CommandSourceStack> context, boolean learn) throws CommandSyntaxException {
        Identifier spell = IdentifierArgument.getId(context, SPELL);
        if (!MagicRegistries.SPELLS.containsKey(spell)) {
            throw UNKNOWN_SPELL.create(spell);
        }
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, PLAYERS);
        int changed = 0;
        for (ServerPlayer player : players) {
            if (learn ? SpellLearning.learn(player, spell) : SpellLearning.forget(player, spell)) {
                changed++;
            }
        }
        String key = "commands.tcmagic.spell." + (learn ? "learn" : "forget");
        if (changed == 0) {
            context.getSource().sendFailure(Component.translatable(key + ".unchanged", SpellText.name(spell)));
            return 0;
        }
        int count = changed;
        context.getSource().sendSuccess(() -> Component.translatable(key + ".success", count, SpellText.name(spell)), true);
        return changed;
    }

    private static int setLevel(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        int targetLevel = IntegerArgumentType.getInteger(context, LEVEL);
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, PLAYERS);
        for (ServerPlayer player : players) {
            TalentProgress.setLevel(player, targetLevel);
        }
        int count = players.size();
        context.getSource().sendSuccess(() -> Component.translatable("commands.tcmagic.progress.setlevel.success", count, targetLevel), true);
        return count;
    }

    private static int resetTalents(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, PLAYERS);
        for (ServerPlayer player : players) {
            TalentProgress.resetAll(player);
        }
        int count = players.size();
        context.getSource().sendSuccess(() -> Component.translatable("commands.tcmagic.talent.reset.success", count), true);
        return count;
    }

    private static int setBonusPoints(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        int requested = IntegerArgumentType.getInteger(context, AMOUNT);
        int max = Math.max(0, MagicCore.SPELL_CONFIG.maxBonusTalentPoints());
        int applied = Math.min(requested, max);
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, PLAYERS);
        for (ServerPlayer player : players) {
            TalentProgress.setBonusPoints(player, applied);
        }
        int count = players.size();
        if (requested > max) {
            context.getSource().sendSuccess(() -> Component.translatable("commands.tcmagic.talent.bonus.clamped", count, applied, requested), true);
        } else {
            context.getSource().sendSuccess(() -> Component.translatable("commands.tcmagic.talent.bonus.success", count, applied), true);
        }
        return count;
    }
}
