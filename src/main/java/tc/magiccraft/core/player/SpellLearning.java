package tc.magiccraft.core.player;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public final class SpellLearning {
    private SpellLearning() {
    }

    /**
     * Teaches the player a spell. The first spell a player learns becomes their selected one.
     *
     * @return false, changing nothing, when the player already knows it
     */
    public static boolean learn(ServerPlayer player, Identifier spell) {
        if (MagicData.of(player).hasLearned(spell)) {
            return false;
        }
        MagicData.update(player, data -> data.withLearned(spell));
        return true;
    }

    /**
     * Makes the player forget a spell. Forgetting the selected spell leaves nothing selected.
     *
     * @return false, changing nothing, when the player does not know it
     */
    public static boolean forget(ServerPlayer player, Identifier spell) {
        if (!MagicData.of(player).hasLearned(spell)) {
            return false;
        }
        MagicData.update(player, data -> data.withForgotten(spell));
        return true;
    }
}
