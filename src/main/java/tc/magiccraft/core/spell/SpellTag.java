package tc.magiccraft.core.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * A functional or elemental classification tag attached to a spell directly or granted by talents.
 */
public record SpellTag(Category category, int displayOrder) {
    public enum Category {
        FUNCTION,
        ELEMENT
    }

    public boolean isFunction() {
        return category == Category.FUNCTION;
    }

    public boolean isElement() {
        return category == Category.ELEMENT;
    }

    public static String translationKey(Identifier id) {
        return "spell_tag." + id.getNamespace() + "." + id.getPath();
    }

    public static Component displayName(Identifier id) {
        return Component.translatable(translationKey(id));
    }
}
