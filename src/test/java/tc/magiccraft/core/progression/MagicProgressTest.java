package tc.magiccraft.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.network.SyncConfigPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.StatModifier;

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
        assertEquals(
                MagicProgress.totalTalentPointsForLevel(1) + 2,
                MagicProgress.totalTalentPointsForLevel(result.updated().level()));
    }

    @Test
    void stopsGainingAtMaxLevel() {
        assertEquals(40, MagicProgress.MAX_LEVEL);
        MagicData capped = MagicData.EMPTY.withProgress(MagicProgress.MAX_LEVEL, 0);
        MagicProgress.ProgressResult result = MagicProgress.grantProficiency(capped, 500);

        assertEquals(0, result.levelsGained());
        assertEquals(MagicProgress.MAX_LEVEL, result.updated().level());
        assertEquals(0, result.updated().proficiency());
        assertEquals(0, MagicProgress.requiredProficiency(MagicProgress.MAX_LEVEL));
    }

    @Test
    void reachesTheCapFromTheLevelBelowAndDropsTheOverflow() {
        MagicData almost = MagicData.EMPTY.withProgress(MagicProgress.MAX_LEVEL - 1, 0);
        int needed = MagicProgress.requiredProficiency(MagicProgress.MAX_LEVEL - 1);

        MagicProgress.ProgressResult result = MagicProgress.grantProficiency(almost, needed + 999);

        assertEquals(1, result.levelsGained());
        assertEquals(40, result.updated().level());
        assertEquals(0, result.updated().proficiency());
    }

    @Test
    void levelCurveKeepsItsFormulaUpToTheCap() {
        int total = 0;
        for (int level = MagicProgress.MIN_LEVEL; level < MagicProgress.MAX_LEVEL; level++) {
            assertEquals(100 + 50 * (level - 1), MagicProgress.requiredProficiency(level));
            total += MagicProgress.requiredProficiency(level);
        }
        assertEquals(40950, total);
    }

    @Test
    void talentPointsEqualTheMagicLevel() {
        assertEquals(1, MagicProgress.totalTalentPointsForLevel(1));
        assertEquals(10, MagicProgress.totalTalentPointsForLevel(10));
        assertEquals(40, MagicProgress.totalTalentPointsForLevel(40));
        assertEquals(40, MagicProgress.totalTalentPointsForLevel(41));
        assertEquals(1, MagicProgress.totalTalentPointsForLevel(0));
    }

    @Test
    void totalTalentPointsIncludeBonusPointsAndConfigPayloadRoundTrips() {
        MagicData base = MagicData.EMPTY.withProgress(40, 0).withBonusTalentPoints(10);
        assertEquals(50, MagicProgress.totalTalentPoints(base));
        assertEquals(50, TalentProgress.remainingPoints(base));

        SyncConfigPayload payload = new SyncConfigPayload(12);
        ByteBuf buf = Unpooled.buffer();
        SyncConfigPayload.STREAM_CODEC.encode(buf, payload);
        SyncConfigPayload decoded = SyncConfigPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(payload, decoded);
    }

    @Test
    void computesOptionStatesAcrossLevelsExclusionsAndPoints() {
        Identifier spellId = TcMagic.id("test_spell");
        SpellTalents track = new SpellTalents(List.of(
                new SpellTalents.Level(List.of(
                        new SpellTalents.Option("a1", List.of(StatModifier.add(SpellStat.DURATION, 2.0)), Optional.empty(), List.of()),
                        new SpellTalents.Option("b1", List.of(StatModifier.add(SpellStat.COOLDOWN, -1.0)), Optional.empty(), List.of()))),
                new SpellTalents.Level(List.of(
                        new SpellTalents.Option("only2", List.of(StatModifier.add(SpellStat.RANGE, 4.0)), Optional.empty(), List.of())))));
        Map<Identifier, SpellTalents> definitions = Map.of(spellId, track);

        MagicData unlearned = MagicData.EMPTY.withProgress(2, 0);
        assertEquals(TalentProgress.OptionState.UNAVAILABLE, TalentProgress.stateOf(spellId, 1, "a1", unlearned, definitions));

        MagicData level1 = unlearned.withProgress(1, 0).withLearned(spellId);
        assertEquals(TalentProgress.OptionState.AVAILABLE, TalentProgress.stateOf(spellId, 1, "a1", level1, definitions));
        assertEquals(TalentProgress.OptionState.AVAILABLE, TalentProgress.stateOf(spellId, 1, "b1", level1, definitions));
        assertEquals(TalentProgress.OptionState.UNAVAILABLE, TalentProgress.stateOf(spellId, 2, "only2", level1, definitions));

        MagicData spentAllAtLevel1 = level1.withSpellTalents(spellId, List.of("a1"));
        assertEquals(0, TalentProgress.remainingPoints(spentAllAtLevel1));
        assertEquals(TalentProgress.OptionState.SELECTED, TalentProgress.stateOf(spellId, 1, "a1", spentAllAtLevel1, definitions));
        assertEquals(TalentProgress.OptionState.EXCLUDED, TalentProgress.stateOf(spellId, 1, "b1", spentAllAtLevel1, definitions));
        assertEquals(TalentProgress.OptionState.UNAVAILABLE, TalentProgress.stateOf(spellId, 2, "only2", spentAllAtLevel1, definitions));

        MagicData level2WithPoint = spentAllAtLevel1.withProgress(2, 0);
        assertEquals(1, TalentProgress.remainingPoints(level2WithPoint));
        assertEquals(TalentProgress.OptionState.AVAILABLE, TalentProgress.stateOf(spellId, 2, "only2", level2WithPoint, definitions));

        MagicData withInvalidTail = level2WithPoint.withProgress(4, 0).withSpellTalents(spellId, List.of("a1", "missing_option"));
        MagicData reconciled = TalentProgress.reconcileData(withInvalidTail, definitions);
        assertEquals(List.of("a1"), reconciled.talentsFor(spellId));
        assertEquals(3, TalentProgress.remainingPoints(reconciled));
    }
}
