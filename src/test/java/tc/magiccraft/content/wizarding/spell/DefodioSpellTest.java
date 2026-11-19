package tc.magiccraft.content.wizarding.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class DefodioSpellTest {
    @Test
    void breakerIdsAreNegativeAndDistinctForNonNegativeEntityIds() {
        Set<Integer> seen = new HashSet<>();
        int[] samples = {0, 1, 2, 3, 42, 999, 65535, 1_000_000, Integer.MAX_VALUE - 1};
        for (int entityId : samples) {
            int breakerId = DefodioSpell.breakerId(entityId);
            assertTrue(breakerId < 0, "breakerId must be negative for entityId=" + entityId);
            assertTrue(seen.add(breakerId), "duplicate breakerId for entityId=" + entityId);
        }
    }

    @Test
    void requiredTicksMatchHardnessAnd3x3Multiplier() {
        assertEquals(6, DefodioSpell.requiredTicks(1.5F, 1.0, false));
        assertEquals(15, DefodioSpell.requiredTicks(1.5F, 1.0, true));
        assertEquals(2, DefodioSpell.requiredTicks(0.0F, 1.0, false));
        assertEquals(3, DefodioSpell.requiredTicks(1.5F, 2.0, false));
    }
}
