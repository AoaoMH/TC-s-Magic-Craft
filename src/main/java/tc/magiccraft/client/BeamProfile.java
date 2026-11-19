package tc.magiccraft.client;

/**
 * Pure timing and shape curves of an instant spell beam: it pierces to the hit point within the
 * travel time, then stays in place while the whole length fades together.
 */
final class BeamProfile {
    static final float END_TAPER = 0.12F;
    static final float GLOW_FADE_POWER = 1.5F;
    static final float WIDTH_SPREAD = 0.30F;
    static final float SWAY_SPREAD = 0.25F;

    private BeamProfile() {
    }

    /** The visible stretch always begins at the wand tip. */
    static float visibleStart(long elapsedMs, long travelMs) {
        return 0.0F;
    }

    /** Far end of the visible stretch: grows during the pierce, then stays at the hit point. */
    static float visibleEnd(long elapsedMs, long travelMs) {
        if (elapsedMs >= travelMs) {
            return 1.0F;
        }
        return clamp01((float) Math.max(0L, elapsedMs) / Math.max(1L, travelMs));
    }

    /** Normalised time inside the fade phase; zero while the beam is still piercing. */
    static float dissipation(long elapsedMs, long travelMs, long durationMs) {
        long fadeMs = Math.max(1L, durationMs - travelMs);
        return clamp01((float) (elapsedMs - travelMs) / fadeMs);
    }

    /** White core: brightest at the instant of the cast and gone after {@code coreMs}. */
    static float coreAlpha(long elapsedMs, long coreMs) {
        return clamp01(1.0F - (float) Math.max(0L, elapsedMs) / Math.max(1L, coreMs));
    }

    /** Coloured glow: identical along the whole length, easing out over the fade phase. */
    static float glowAlpha(float dissipation) {
        return (float) Math.pow(1.0F - clamp01(dissipation), GLOW_FADE_POWER);
    }

    /** Width along the beam: pinched to zero within the first and last 12 percent, even between. */
    static float lengthTaper(float frac) {
        float clamped = clamp01(frac);
        float edge = Math.min(clamped, 1.0F - clamped);
        return clamp01(edge / END_TAPER);
    }

    /** The glow widens like smoke while it fades. */
    static float widthScale(float dissipation) {
        return 1.0F + WIDTH_SPREAD * clamp01(dissipation);
    }

    /** The bends drift outwards while the beam fades; their direction never changes. */
    static float swayScale(float dissipation) {
        return 1.0F + SWAY_SPREAD * clamp01(dissipation);
    }

    /**
     * Sideways offset of the beam at {@code frac}, as fractions of the maximum sway on the two
     * axes perpendicular to the beam. Depends on the seed only, so the shape never slides.
     */
    static double[] meanderOffset(double frac, long seed) {
        double envelope = Math.sin(frac * Math.PI);
        double s1 = ((seed & 0xFFFFL) / 65535.0) * Math.PI * 2.0;
        double s2 = (((seed >> 16) & 0xFFFFL) / 65535.0) * Math.PI * 2.0;
        double ox = (Math.sin(frac * 11.0 + s1) * 0.65 + Math.cos(frac * 23.0 + s2) * 0.35) * envelope;
        double oy = (Math.cos(frac * 13.0 + s2) * 0.65 + Math.sin(frac * 19.0 + s1) * 0.35) * envelope;
        return new double[] {ox, oy};
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
