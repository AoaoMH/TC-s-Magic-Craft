package tc.magiccraft.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpellTrailsTest {
    @Test
    void beamPiercesFromTheTipThenStaysWhole() {
        long travel = WandCastAnimator.beamTravelMs();
        assertEquals(50L, travel);

        assertEquals(0.0F, BeamProfile.visibleStart(25L, travel), 1.0E-6F);
        assertEquals(0.5F, BeamProfile.visibleEnd(25L, travel), 1.0E-6F);
        for (long elapsed : new long[] {50L, 51L, 120L, 300L, 449L}) {
            assertEquals(0.0F, BeamProfile.visibleStart(elapsed, travel), 1.0E-6F);
            assertEquals(1.0F, BeamProfile.visibleEnd(elapsed, travel), 1.0E-6F);
        }
    }

    @Test
    void whiteCoreDiesBeforeTheColouredGlow() {
        long travel = WandCastAnimator.beamTravelMs();
        long duration = WandCastAnimator.boltBeamDurationMs(1.0);
        long core = WandCastAnimator.beamCoreMs(1.0);

        assertEquals(1.0F, BeamProfile.coreAlpha(0L, core), 1.0E-6F);
        assertEquals(0.5F, BeamProfile.coreAlpha(75L, core), 1.0E-6F);
        assertEquals(0.0F, BeamProfile.coreAlpha(150L, core), 1.0E-6F);
        assertEquals(0.0F, BeamProfile.coreAlpha(250L, core), 1.0E-6F);

        float glowAt250 = BeamProfile.glowAlpha(BeamProfile.dissipation(250L, travel, duration));
        assertEquals(Math.pow(0.5, 1.5), glowAt250, 1.0E-5);
        assertTrue(glowAt250 > 0.0F);
        assertEquals(1.0F, BeamProfile.glowAlpha(BeamProfile.dissipation(30L, travel, duration)), 1.0E-6F);
        assertEquals(0.0F, BeamProfile.glowAlpha(BeamProfile.dissipation(duration, travel, duration)), 1.0E-6F);
    }

    @Test
    void beamIsPinchedAtBothEndsAndSpreadsLikeSmoke() {
        assertEquals(0.0F, BeamProfile.lengthTaper(0.0F), 1.0E-6F);
        assertEquals(0.5F, BeamProfile.lengthTaper(0.06F), 1.0E-5F);
        assertEquals(1.0F, BeamProfile.lengthTaper(0.12F), 1.0E-5F);
        assertEquals(1.0F, BeamProfile.lengthTaper(0.5F), 1.0E-6F);
        assertEquals(1.0F, BeamProfile.lengthTaper(0.88F), 1.0E-5F);
        assertEquals(0.5F, BeamProfile.lengthTaper(0.94F), 1.0E-5F);
        assertEquals(0.0F, BeamProfile.lengthTaper(1.0F), 1.0E-6F);

        assertEquals(1.0F, BeamProfile.widthScale(0.0F), 1.0E-6F);
        assertEquals(1.3F, BeamProfile.widthScale(1.0F), 1.0E-6F);
        assertEquals(1.0F, BeamProfile.swayScale(0.0F), 1.0E-6F);
        assertEquals(1.25F, BeamProfile.swayScale(1.0F), 1.0E-6F);
    }

    @Test
    void bendsKeepTheirDirectionWhileTheBeamFades() {
        long seed = 0x5DEECE66DL;
        double early = 0.4 * BeamProfile.swayScale(0.1F);
        double late = 0.4 * BeamProfile.swayScale(0.9F);
        assertTrue(late > early);
        for (int i = 1; i < 24; i++) {
            double frac = i / 24.0;
            double[] first = BeamProfile.meanderOffset(frac, seed);
            double[] second = BeamProfile.meanderOffset(frac, seed);
            assertEquals(first[0], second[0], 0.0);
            assertEquals(first[1], second[1], 0.0);
            double cross = (first[0] * early) * (second[1] * late) - (first[1] * early) * (second[0] * late);
            double dot = (first[0] * early) * (second[0] * late) + (first[1] * early) * (second[1] * late);
            assertEquals(0.0, cross, 1.0E-12);
            assertTrue(dot >= 0.0);
        }
        double[] other = BeamProfile.meanderOffset(0.5, seed + 12345L);
        double[] same = BeamProfile.meanderOffset(0.5, seed);
        assertTrue(Math.abs(other[0] - same[0]) + Math.abs(other[1] - same[1]) > 1.0E-6);
        assertEquals(0.0, BeamProfile.meanderOffset(0.0, seed)[0], 1.0E-12);
        assertEquals(0.0, BeamProfile.meanderOffset(1.0, seed)[1], 1.0E-12);
    }

    @Test
    void lingerScaleStretchesLifetimeAndCoreTogether() {
        assertEquals(450L, WandCastAnimator.boltBeamDurationMs(1.0));
        assertTrue(WandCastAnimator.boltBeamDurationMs(1.0) >= 400L);
        assertEquals(900L, WandCastAnimator.boltBeamDurationMs(2.0));
        assertEquals(500L, WandCastAnimator.rayBeamDurationMs(1.0));
        assertEquals(1000L, WandCastAnimator.rayBeamDurationMs(2.0));
        assertEquals(150L, WandCastAnimator.beamCoreMs(1.0));
        assertEquals(300L, WandCastAnimator.beamCoreMs(2.0));
        assertTrue(WandCastAnimator.boltBeamDurationMs(1.0) > 300L, "a 0.3 s cadence still overlaps the previous beam");

        assertEquals(700L, WandCastAnimator.projectileWindowMs(1.0));
        assertEquals(1400L, WandCastAnimator.projectileWindowMs(2.0));
        assertEquals(450L, WandCastAnimator.projectileFadeoutMs(1.0));
        assertEquals(900L, WandCastAnimator.projectileFadeoutMs(2.0));
        assertEquals(48, WandCastAnimator.projectileMaxSamples(1.0));
    }

    @Test
    void wobbleScaleControlsBeamAndBoltSwayBounds() {
        assertEquals(0.16, SpellVisualRenderer.beamMaxSway(2.0, 1.0), 1.0E-9);
        assertEquals(0.40, SpellVisualRenderer.beamMaxSway(10.0, 1.0), 1.0E-9);
        assertEquals(0.55, SpellVisualRenderer.beamMaxSway(20.0, 1.0), 1.0E-9);
        assertEquals(0.0, SpellVisualRenderer.beamMaxSway(10.0, 0.0), 1.0E-9);

        assertEquals(0.28, SpellVisualRenderer.boltTrailSway(0.0F, 1.0), 1.0E-9);
        assertEquals(0.0, SpellVisualRenderer.boltTrailSway(0.0F, 0.0), 1.0E-9);
    }

    @Test
    void seeThroughOreBlockTintKeepsDarkOresReadableAndPreservesHueDifferences() {
        int coal = SpellVisualRenderer.seeThroughBlockTint(0x555B66, 228);
        int diamond = SpellVisualRenderer.seeThroughBlockTint(0x54E8FF, 228);
        int gold = SpellVisualRenderer.seeThroughBlockTint(0xFFD447, 228);

        assertEquals(228, (coal >>> 24) & 0xFF);
        assertEquals(228, (diamond >>> 24) & 0xFF);
        assertTrue(((coal >> 16) & 0xFF) >= 200, "coal ore tint should stay bright");
        assertNotEquals(diamond, gold);
        assertNotEquals(coal, diamond);
    }
}
