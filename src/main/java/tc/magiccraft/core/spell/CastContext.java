package tc.magiccraft.core.spell;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import tc.magiccraft.core.MagicTags;

/**
 * One accepted cast: who cast which spell, with the values that applied at that moment.
 */
public record CastContext(ServerPlayer caster, Identifier spellId, Spell spell, SpellValues values) {
    public ServerLevel level() {
        return caster.level();
    }

    /** Whether this cast is allowed to affect the given entity at all. */
    public boolean canAffect(Entity target) {
        if (!spell.disruptive()) {
            return true;
        }
        if (target.is(MagicTags.CONTROL_IMMUNE)) {
            return false;
        }
        return !(target instanceof Player) || target == caster || level().isPvpAllowed();
    }
}
