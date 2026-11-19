package tc.magiccraft.core.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;

class SpellMarksTest {
    private static final Identifier MARK_SHORT = TcMagic.id("test_short");
    private static final Identifier MARK_LONG = TcMagic.id("test_long");

    @Test
    void purgesExpiredMarksAndRetainsActiveOnes() {
        SpellMarks marks = new SpellMarks();
        UUID casterId = UUID.randomUUID();
        marks.put(MARK_SHORT, 100L, 20, 2.0, casterId);
        marks.put(MARK_LONG, 100L, 60, 0.5, casterId);

        assertEquals(2.0, marks.get(MARK_SHORT, 119L).orElseThrow().value());
        assertEquals(casterId, marks.get(MARK_SHORT, 119L).orElseThrow().casterId());

        assertTrue(marks.get(MARK_SHORT, 120L).isEmpty());
        assertEquals(1, marks.size());
        assertEquals(0.5, marks.get(MARK_LONG, 159L).orElseThrow().value());

        assertTrue(marks.active(160L).isEmpty());
        assertEquals(0, marks.size());
    }
}
