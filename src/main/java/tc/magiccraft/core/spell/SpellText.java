package tc.magiccraft.core.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** Where the display texts of a spell come from: {@code spell.<namespace>.<path>} in the language files. */
public final class SpellText {
    private SpellText() {
    }

    public static String nameKey(Identifier spell) {
        return Util.makeDescriptionId("spell", spell);
    }

    public static Component name(Identifier spell) {
        return Component.translatable(nameKey(spell));
    }

    public static Component description(Identifier spell) {
        return Component.translatable(nameKey(spell) + ".description");
    }
}
