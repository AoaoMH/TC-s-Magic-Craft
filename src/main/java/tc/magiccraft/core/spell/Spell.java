package tc.magiccraft.core.spell;

import java.util.Set;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * A registered spell. Implement one of the form interfaces rather than this one directly.
 */
public sealed interface Spell permits SustainedSpell, ProjectileSpell, SelfSpell, RaySpell {
    CastForm form();

    /** Values used unless the server config overrides them. */
    SpellValues defaults();

    /** Base classification tags granted to every caster of this spell. */
    default Set<Identifier> tags() {
        return Set.of();
    }

    /** Theme RGB color shared by cast glyphs and visuals. */
    default int themeColor() {
        return 0x7CE8FF;
    }

    /** Behavior perk identifiers that talent options for this spell are allowed to reference. */
    default Set<Identifier> perks() {
        return Set.of();
    }

    /**
     * Disruptive spells move, control or disarm their target. They never affect other players
     * while PvP is off, and never affect entities tagged as immune.
     */
    default boolean disruptive() {
        return false;
    }

    /** Whether the spell may be cast again while on cooldown (e.g. Apparate Snap Back). */
    default boolean canRecastWhileOnCooldown(ServerPlayer player) {
        return false;
    }
}
