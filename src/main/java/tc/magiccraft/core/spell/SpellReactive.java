package tc.magiccraft.core.spell;

import java.util.Set;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Implemented by entities that answer to spells in their own way, so that spells never need to
 * know a particular creature. Both hooks default to "behave like any other entity".
 */
public interface SpellReactive {
    /**
     * Called when a spell is about to apply its effect to this entity.
     *
     * @return true when this entity handled the spell itself: the spell then skips its own effect,
     *         and the cast still counts as successful and goes on cooldown
     */
    default boolean interceptSpell(CastContext context) {
        return false;
    }

    /**
     * Called when spell or basic-attack damage is about to be dealt to this entity, after element
     * affinity and before the critical roll.
     *
     * @param tags   the classification tags carried by the hit (a spell's effective tags, or the
     *               wand core's element for a basic attack)
     * @param damage the damage about to be dealt
     * @return the damage to deal instead; zero or less cancels the hit
     */
    default double modifySpellDamage(ServerPlayer caster, Set<Identifier> tags, double damage) {
        return damage;
    }
}
