package tc.magiccraft.core.spell;

import java.util.Set;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicTags;

/**
 * One accepted cast: who cast which spell, with the values that applied at that moment.
 */
public record CastContext(
        ServerPlayer caster,
        Identifier spellId,
        Spell spell,
        SpellValues values,
        Set<Identifier> perks,
        Set<Identifier> tags) {
    public CastContext {
        perks = Set.copyOf(perks);
        tags = Set.copyOf(tags);
    }

    public CastContext(ServerPlayer caster, Identifier spellId, Spell spell, SpellValues values) {
        this(caster, spellId, spell, values, Set.of(), spell.tags());
    }

    public ServerLevel level() {
        return caster.level();
    }

    public boolean has(Identifier perkId) {
        return perks.contains(perkId);
    }

    public boolean hasTag(Identifier tagId) {
        return tags.contains(tagId);
    }

    /** Scales a fixed damage or healing number from a perk using the caster's spell power. */
    public double scaleDamage(double rawAmount) {
        return MagicAttributes.factorsOf(caster).scaleDamage(rawAmount);
    }

    /** Whether this cast is allowed to deal damage to {@code target} (never self; obeys PvP). */
    public boolean canDamage(Entity target) {
        if (target == caster) {
            return false;
        }
        return !(target instanceof Player) || level().isPvpAllowed();
    }

    /** Whether this cast is allowed to apply control, movement, or disarming effects to {@code target}. */
    public boolean canControl(Entity target) {
        if (!canDamage(target)) {
            return false;
        }
        if (target.is(MagicTags.CONTROL_IMMUNE)) {
            return false;
        }
        return true;
    }
}
