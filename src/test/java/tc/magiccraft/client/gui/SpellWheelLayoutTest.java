package tc.magiccraft.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SpellWheelLayoutTest {
    @Test
    void returnsMinusOneInsideDeadzoneOutsideLimitOrWhenEmpty() {
        assertEquals(-1, SpellWheelLayout.hoveredIndex(100, 100, 100, 100, 0, 20, 100));
        assertEquals(-1, SpellWheelLayout.hoveredIndex(105, 100, 100, 100, 4, 20, 100));
        assertEquals(-1, SpellWheelLayout.hoveredIndex(220, 100, 100, 100, 4, 20, 100));
    }

    @Test
    void picksExpectedQuadrantsClockwiseFromTop() {
        assertEquals(0, SpellWheelLayout.hoveredIndex(100, 40, 100, 100, 4, 20, 100));
        assertEquals(1, SpellWheelLayout.hoveredIndex(160, 100, 100, 100, 4, 20, 100));
        assertEquals(2, SpellWheelLayout.hoveredIndex(100, 160, 100, 100, 4, 20, 100));
        assertEquals(3, SpellWheelLayout.hoveredIndex(40, 100, 100, 100, 4, 20, 100));
    }

    @Test
    void handlesBoundaryAndSingleItem() {
        assertEquals(0, SpellWheelLayout.hoveredIndex(160, 100, 100, 100, 1, 20, 100));
        // Exactly 45 degrees clockwise from top (dx == +50, dy == -50) falls cleanly into index 1 for 4 slices.
        assertEquals(1, SpellWheelLayout.hoveredIndex(150, 50, 100, 100, 4, 20, 100));
    }

    @Test
    void centerAnglesMatchClockwiseSixSectorPieWheel() {
        assertEquals(-Math.PI / 2.0, SpellWheelLayout.centerAngle(0, 6), 1.0E-6);
        assertEquals(Math.PI / 2.0, SpellWheelLayout.centerAngle(3, 6), 1.0E-6);
        // Six slices inside wheel radii (41..117) hit evenly at 60-degree steps.
        for (int index = 0; index < 6; index++) {
            SpellWheelLayout.Point p = SpellWheelLayout.itemCenter(index, 6, 200, 150, 77);
            assertEquals(index, SpellWheelLayout.hoveredIndex(p.x(), p.y(), 200, 150, 6, 41, 117));
        }
    }
}
