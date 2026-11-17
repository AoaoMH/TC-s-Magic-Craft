package tc.magiccraft.content.wizarding;

import java.util.List;

import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;

/**
 * The wand cores of this content pack. A core is only an id: the recipes put it on the wand, and the
 * item model definitions and language files give each one its colours and name.
 */
public final class WandCores {
    public static final Identifier PHOENIX_FEATHER = TcMagic.id("phoenix_feather");
    public static final Identifier UNICORN_HAIR = TcMagic.id("unicorn_hair");
    public static final Identifier DRAGON_HEARTSTRING = TcMagic.id("dragon_heartstring");
    public static final List<Identifier> ALL = List.of(PHOENIX_FEATHER, UNICORN_HAIR, DRAGON_HEARTSTRING);

    private WandCores() {
    }
}
