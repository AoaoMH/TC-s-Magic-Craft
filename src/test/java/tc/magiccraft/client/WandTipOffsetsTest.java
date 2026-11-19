package tc.magiccraft.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.TcMagicTest;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.core.item.WandItem;

class WandTipOffsetsTest {
    @Test
    void everyTierHasDistinctStaffOffsetsLongerThanNoviceWand() {
        WandTipOffsets.TierOffsets novice = WandTipOffsets.forItemId(WizardingItems.NOVICE_WAND.getId());
        assertEquals(WandTipOffsets.DEFAULT, novice);
        assertEquals(WandTipOffsets.DEFAULT, WandTipOffsets.forItemId(TcMagic.id("unknown")));

        Set<WandTipOffsets.TierOffsets> seen = new HashSet<>();
        seen.add(novice);
        for (var wand : WizardingItems.WANDS) {
            Identifier id = wand.getId();
            WandTipOffsets.TierOffsets offsets = WandTipOffsets.forItemId(id);
            if (!id.equals(WizardingItems.NOVICE_WAND.getId())) {
                seen.add(offsets);
                assertTrue(offsets.firstPersonCast().forward() > novice.firstPersonCast().forward(), id.toString());
                assertTrue(offsets.thirdPersonCast().forward() > novice.thirdPersonCast().forward(), id.toString());
                assertTrue(offsets.thirdPersonIdle().forward() > novice.thirdPersonIdle().forward(), id.toString());
                assertTrue(offsets.thirdPersonIdle().up() < novice.thirdPersonIdle().up(), id.toString());
            }
        }
        assertEquals(WizardingItems.WANDS.size(), seen.size());

        for (var affixWand : WizardingItems.AFFIX_WANDS) {
            Identifier id = affixWand.getId();
            assertTrue(WandTipOffsets.isRegistered(id), "missing WandTipOffsets entry for " + id);
            WandTipOffsets.TierOffsets offsets = WandTipOffsets.forItemId(id);
            if (id.equals(WizardingItems.ELDER_WAND.getId())) {
                assertEquals(novice, offsets);
            } else {
                assertTrue(offsets.firstPersonCast().forward() > novice.firstPersonCast().forward(), id.toString());
                assertTrue(offsets.thirdPersonCast().forward() > novice.thirdPersonCast().forward(), id.toString());
            }
        }
    }

    @Test
    void everyTierAndAffixWandRegistersRenderExtensions() {
        TcMagicTest.ensureDefaultComponentsBound();
        List<WandItem> registered = WandRenderExtensions.targetWands();
        assertEquals(WizardingItems.ALL_WANDS.size(), registered.size());
        for (var holder : WizardingItems.ALL_WANDS) {
            assertTrue(registered.contains(holder.get()), "missing render extension for " + holder.getId());
        }
    }
}
