package tc.magiccraft.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client-only visual preferences such as the skill hotbar placement. */
public final class ClientConfig {
    public enum HudLayout {
        LEFT_VERTICAL,
        BOTTOM_RIGHT,
        ABOVE_HOTBAR
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<HudLayout> HUD_LAYOUT;
    public static final ModConfigSpec.BooleanValue SHOW_EMPTY_SLOTS;
    public static final ModConfigSpec.DoubleValue TRAIL_LINGER_SCALE;
    public static final ModConfigSpec.DoubleValue TRAIL_WOBBLE_SCALE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("hud");
        HUD_LAYOUT = builder.comment("Where the wand skill bar is drawn on screen.")
                .defineEnum("layout", HudLayout.LEFT_VERTICAL);
        SHOW_EMPTY_SLOTS = builder.comment("Whether unbound skill bar slots remain visible as empty frames.")
                .define("show_empty_slots", true);
        builder.pop();
        builder.push("trails");
        TRAIL_LINGER_SCALE = builder.comment("Multiplier on how long beam and projectile spell trails linger.")
                .defineInRange("trail_linger_scale", 1.0, 0.25, 4.0);
        TRAIL_WOBBLE_SCALE = builder.comment("Multiplier on the meandering wobble amplitude of spell trails.")
                .defineInRange("trail_wobble_scale", 1.0, 0.0, 3.0);
        builder.pop();
        SPEC = builder.build();
    }

    private ClientConfig() {
    }

    public static HudLayout hudLayout() {
        return SPEC.isLoaded() ? HUD_LAYOUT.get() : HudLayout.LEFT_VERTICAL;
    }

    public static boolean showEmptySlots() {
        return !SPEC.isLoaded() || SHOW_EMPTY_SLOTS.get();
    }

    public static double trailLingerScale() {
        return SPEC.isLoaded() ? TRAIL_LINGER_SCALE.get() : 1.0;
    }

    public static double trailWobbleScale() {
        return SPEC.isLoaded() ? TRAIL_WOBBLE_SCALE.get() : 1.0;
    }
}
