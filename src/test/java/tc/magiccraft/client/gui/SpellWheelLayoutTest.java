package tc.magiccraft.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.item.WandBasicAttack;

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

    @Test
    void paginatesAcrossTwelveSlotsPerPage() {
        assertEquals(12, SpellWheelLayout.PAGE_SIZE);
        assertEquals(0, SpellWheelLayout.pageCount(0));
        assertEquals(1, SpellWheelLayout.pageCount(1));
        assertEquals(1, SpellWheelLayout.pageCount(12));
        assertEquals(2, SpellWheelLayout.pageCount(13));
        assertEquals(3, SpellWheelLayout.pageCount(26));

        assertEquals(0, SpellWheelLayout.clampPage(0, 0));
        assertEquals(0, SpellWheelLayout.clampPage(3, 0));
        assertEquals(0, SpellWheelLayout.clampPage(-1, 26));
        assertEquals(2, SpellWheelLayout.clampPage(5, 26));

        assertEquals(List.of(), SpellWheelLayout.pageSlice(List.of(), 0));
        assertEquals(List.of(0), SpellWheelLayout.pageSlice(range(1), 0));
        assertEquals(range(12), SpellWheelLayout.pageSlice(range(12), 0));
        assertEquals(range(12), SpellWheelLayout.pageSlice(range(13), 0));
        assertEquals(List.of(12), SpellWheelLayout.pageSlice(range(13), 1));

        List<Integer> twentySix = range(26);
        assertEquals(twentySix.subList(0, 12), SpellWheelLayout.pageSlice(twentySix, 0));
        assertEquals(twentySix.subList(12, 24), SpellWheelLayout.pageSlice(twentySix, 1));
        assertEquals(twentySix.subList(24, 26), SpellWheelLayout.pageSlice(twentySix, 2));
        assertEquals(twentySix.subList(24, 26), SpellWheelLayout.pageSlice(twentySix, 9));
    }

    @Test
    void wheelEntriesAlwaysIncludeBasicAttackFirstWithoutDuplicates() {
        assertEquals(List.of(WandBasicAttack.ID), SpellWheelLayout.wheelEntries(List.of()));

        Identifier lumos = TcMagic.id("lumos");
        Identifier stupefy = TcMagic.id("stupefy");
        assertEquals(
                List.of(WandBasicAttack.ID, lumos, stupefy),
                SpellWheelLayout.wheelEntries(List.of(lumos, WandBasicAttack.ID, stupefy)));
    }

    private static List<Integer> range(int count) {
        return IntStream.range(0, count).boxed().toList();
    }
}
