package tc.magiccraft.core.player;

import java.util.Optional;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import tc.magiccraft.core.item.WandBasicAttack;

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
     * Binds a learned spell or the wand's innate basic attack to one trigger slot, or clears that
     * slot when {@code spell} is empty.
     *
     * @return false, changing nothing, when attempting to bind an unlearned spell
     */
    public static boolean bind(ServerPlayer player, SpellSlot slot, Optional<Identifier> spell) {
        if (spell.isPresent() && !isBindable(player, spell.get())) {
            return false;
        }
        MagicData.update(player, data -> data.withSlot(slot, spell));
        return true;
    }

    public static boolean isBindable(ServerPlayer player, Identifier spell) {
        return WandBasicAttack.ID.equals(spell) || MagicData.of(player).hasLearned(spell);
    }
}
