package tc.magiccraft.core.item;

import java.util.List;
import java.util.Set;

import net.minecraft.resources.Identifier;
import tc.magiccraft.core.spell.StatModifier;

/**
 * Fixed spell-modifying affix carried by unique staffs. An empty {@code tags} set applies to all
 * spells; otherwise the affix applies when a spell's effective tags intersect {@code tags}.
 */
public record WandAffix(Set<Identifier> tags, List<StatModifier> modifiers) {
    public WandAffix {
        tags = Set.copyOf(tags);
        modifiers = List.copyOf(modifiers);
    }

    public boolean appliesTo(Set<Identifier> effectiveTags) {
        return tags.isEmpty() || effectiveTags.stream().anyMatch(tags::contains);
    }
}
