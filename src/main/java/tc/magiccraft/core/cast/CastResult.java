package tc.magiccraft.core.cast;

import java.util.Locale;

import net.minecraft.network.chat.Component;

public enum CastResult {
    /** The spell took effect. */
    SUCCESS,
    /** A running toggle or channel of this spell was switched off instead of cast. */
    ENDED,
    NOT_ALIVE,
    SPECTATOR,
    NO_WAND,
    NO_SPELL_SELECTED,
    NOT_LEARNED,
    UNKNOWN_SPELL,
    ON_COOLDOWN,
    NO_TARGET;

    public boolean isSuccess() {
        return this == SUCCESS;
    }

    public boolean isFailure() {
        return this != SUCCESS && this != ENDED;
    }

    /** The reason shown to the player when the cast was refused. */
    public Component message() {
        return Component.translatable("message.tcmagic.cast." + name().toLowerCase(Locale.ROOT));
    }
}
