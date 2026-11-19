package tc.magiccraft.core.progression;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import tc.magiccraft.core.player.MagicData;

/**
 * Magic level curve (levels 1 to 40), proficiency carry-over, and level-up notifications.
 */
public final class MagicProgress {
    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 40;
    private static final int BASE_PROFICIENCY_PER_LEVEL = 100;
    private static final int STEP_PROFICIENCY_PER_LEVEL = 50;

    private MagicProgress() {
    }

    public record ProgressResult(MagicData updated, int levelsGained) {
    }

    /** Proficiency needed to advance from {@code level} to {@code level + 1}, or 0 at max level. */
    public static int requiredProficiency(int level) {
        if (level < MIN_LEVEL) {
            return BASE_PROFICIENCY_PER_LEVEL;
        }
        if (level >= MAX_LEVEL) {
            return 0;
        }
        return BASE_PROFICIENCY_PER_LEVEL + STEP_PROFICIENCY_PER_LEVEL * (level - 1);
    }

    /** Total talent points a player of {@code level} has: one per magic level. */
    public static int totalTalentPointsForLevel(int level) {
        return Math.clamp(level, MIN_LEVEL, MAX_LEVEL);
    }

    /** Total talent points available to a player: magic level plus permanent bonus talent points. */
    public static int totalTalentPoints(MagicData data) {
        return totalTalentPointsForLevel(data.level()) + Math.max(0, data.bonusTalentPoints());
    }

    /** Pure level-up math: applies {@code amount} proficiency with overflow carry-over up to the level cap. */
    public static ProgressResult grantProficiency(MagicData data, int amount) {
        int level = Math.clamp(data.level(), MIN_LEVEL, MAX_LEVEL);
        if (level >= MAX_LEVEL) {
            MagicData clamped = data.level() == MAX_LEVEL && data.proficiency() == 0
                    ? data
                    : data.withProgress(MAX_LEVEL, 0);
            return new ProgressResult(clamped, 0);
        }
        int proficiency = Math.max(0, data.proficiency()) + Math.max(0, amount);
        int levelsGained = 0;
        while (level < MAX_LEVEL) {
            int needed = requiredProficiency(level);
            if (proficiency < needed) {
                break;
            }
            proficiency -= needed;
            level++;
            levelsGained++;
        }
        if (level >= MAX_LEVEL) {
            level = MAX_LEVEL;
            proficiency = 0;
        }
        MagicData updated = data.withProgress(level, proficiency);
        return new ProgressResult(updated, levelsGained);
    }

    /** Grants already-scaled proficiency to {@code player} and announces any level-ups. */
    public static int awardProficiency(ServerPlayer player, int amount) {
        if (amount <= 0) {
            return 0;
        }
        MagicData current = MagicData.of(player);
        ProgressResult result = grantProficiency(current, amount);
        if (!result.updated().equals(current)) {
            MagicData.update(player, ignored -> result.updated());
        }
        if (result.levelsGained() > 0) {
            player.sendSystemMessage(Component.translatable("message.tcmagic.level_up", result.updated().level()));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.85F, 1.0F);
        }
        return result.levelsGained();
    }
}
