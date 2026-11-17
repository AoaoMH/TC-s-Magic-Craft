package tc.magiccraft.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.player.MagicData;

class MagicProgressTest {
    @Test
    void carriesOverOverflowProficiencyOnLevelUp() {
        int needed = MagicProgress.requiredProficiency(1);
        MagicData nearLevel = MagicData.EMPTY.withProgress(1, needed - 5);

        MagicProgress.ProgressResult result = MagicProgress.grantProficiency(nearLevel, 12);
        assertEquals(1, result.levelsGained());
        assertEquals(2, result.updated().level());
        assertEquals(7, result.updated().proficiency());
    }

    @Test
    void crossesMultipleLevelsInOneAward() {
        int neededTotal = MagicProgress.requiredProficiency(1) + MagicProgress.requiredProficiency(2);
        MagicProgress.ProgressResult result = MagicProgress.grantProficiency(MagicData.EMPTY, neededTotal + 15);

        assertEquals(2, result.levelsGained());
        assertEquals(3, result.updated().level());
        assertEquals(15, result.updated().proficiency());
        assertEquals(2, MagicProgress.totalTalentPointsForLevel(result.updated().level()));
    }

    @Test
    void stopsGainingAtMaxLevel() {
        MagicData capped = MagicData.EMPTY.withProgress(MagicProgress.MAX_LEVEL, 0);
        MagicProgress.ProgressResult result = MagicProgress.grantProficiency(capped, 500);

        assertEquals(0, result.levelsGained());
        assertEquals(MagicProgress.MAX_LEVEL, result.updated().level());
        assertEquals(0, result.updated().proficiency());
    }

    @Test
    void computesNodeStatesAcrossPrerequisitesAndPoints() {
        Identifier rootId = TcMagic.id("root");
        Identifier branchId = TcMagic.id("branch");
        Identifier costlyId = TcMagic.id("costly");
        TalentTree tree = new TalentTree(List.of(
                new TalentNode(rootId, "root", "", 0, 0, 1, List.of(),
                        List.of(new TalentNode.ModifierSpec(TcMagic.id("spell_power"), 0.1, AttributeModifier.Operation.ADD_VALUE)),
                        Optional.empty()),
                new TalentNode(branchId, "branch", "", 50, 0, 1, List.of(rootId), List.of(), Optional.empty()),
                new TalentNode(costlyId, "costly", "", 100, 0, 2, List.of(rootId), List.of(), Optional.empty())));

        TalentNode root = tree.node(rootId).orElseThrow();
        TalentNode branch = tree.node(branchId).orElseThrow();
        TalentNode costly = tree.node(costlyId).orElseThrow();

        MagicData level1 = MagicData.EMPTY.withProgress(1, 0);
        assertEquals(TalentProgress.NodeState.LOCKED, TalentProgress.stateOf(root, level1, tree));

        MagicData level2 = MagicData.EMPTY.withProgress(2, 0);
        assertEquals(TalentProgress.NodeState.AVAILABLE, TalentProgress.stateOf(root, level2, tree));
        assertEquals(TalentProgress.NodeState.LOCKED, TalentProgress.stateOf(branch, level2, tree));

        MagicData level3WithRoot = MagicData.EMPTY.withProgress(3, 0).withTalents(List.of(rootId));
        assertEquals(1, TalentProgress.remainingPoints(level3WithRoot, tree));
        assertEquals(TalentProgress.NodeState.ALLOCATED, TalentProgress.stateOf(root, level3WithRoot, tree));
        assertEquals(TalentProgress.NodeState.AVAILABLE, TalentProgress.stateOf(branch, level3WithRoot, tree));
        assertEquals(TalentProgress.NodeState.LOCKED, TalentProgress.stateOf(costly, level3WithRoot, tree));
    }
}
