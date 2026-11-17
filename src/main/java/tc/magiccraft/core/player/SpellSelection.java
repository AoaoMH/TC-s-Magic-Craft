package tc.magiccraft.core.player;

import java.util.Optional;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public final class SpellSelection {
    private SpellSelection() {
    }

    /**
     * Makes a spell the player's current one.
     *
     * @return false, changing nothing, when the player has not learned that spell
     */
    public static boolean select(ServerPlayer player, Identifier spell) {
        return bind(player, SpellSlot.RIGHT, Optional.of(spell));
    }

    /**
     * Binds a learned spell to one trigger slot, or clears that slot when {@code spell} is empty.
     *
     * @return false, changing nothing, when attempting to bind a spell the player has not learned
     */
    public static boolean bind(ServerPlayer player, SpellSlot slot, Optional<Identifier> spell) {
        if (spell.isPresent() && !MagicData.of(player).hasLearned(spell.get())) {
            return false;
        }
        MagicData.update(player, data -> data.withSlot(slot, spell));
        return true;
    }
}
