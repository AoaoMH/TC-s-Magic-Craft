package tc.magiccraft.core.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import tc.magiccraft.TcMagic;

class MagicDataTest {
    @Test
    void syncedDataDecodesToWhatWasEncoded() {
        Identifier first = TcMagic.id("first");
        Identifier second = TcMagic.id("second");
        MagicData data = new MagicData(
                List.of(first, second),
                Optional.of(second),
                Optional.of(first),
                List.of(Optional.of(first), Optional.empty(), Optional.of(second), Optional.empty(), Optional.empty()),
                Map.of(first, 123456789L, second, 40L),
                Map.of(first, 200, second, 100),
                7,
                130,
                Map.of(first, List.of("opt_1", "opt_2"), second, List.of("opt_a")),
                Optional.of(GlobalPos.of(Level.NETHER, new BlockPos(12, -40, 3000))),
                4);

        assertEquals(data, roundTrip(data));
        JsonElement encoded = MagicData.CODEC.codec().encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        assertTrue(encoded.getAsJsonObject().has("spell_talents"));
        assertTrue(encoded.getAsJsonObject().has("bonus_talent_points"));
        MagicData codecDecoded = MagicData.CODEC.codec().parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(data, codecDecoded);
        assertEquals(4, codecDecoded.bonusTalentPoints());
    }

    @Test
    void emptyDataDecodesToEmptyData() {
        assertEquals(MagicData.EMPTY, roundTrip(MagicData.EMPTY));
    }

    @Test
    void legacyTalentsFieldIsIgnoredWhenDecodingSavedData() {
        JsonObject legacy = new JsonObject();
        JsonArray learned = new JsonArray();
        learned.add("tcmagic:first");
        legacy.add("learned_spells", learned);
        legacy.addProperty("level", 12);
        legacy.addProperty("proficiency", 25);
        JsonArray oldTalents = new JsonArray();
        oldTalents.add("tcmagic:arcane_awakening");
        oldTalents.add("tcmagic:potency_1");
        legacy.add("talents", oldTalents);

        DataResult<MagicData> result = MagicData.CODEC.codec().parse(JsonOps.INSTANCE, legacy);
        assertTrue(result.isSuccess(), () -> result.error().map(DataResult.Error::message).orElse(""));
        MagicData decoded = result.getOrThrow();
        assertEquals(12, decoded.level());
        assertEquals(25, decoded.proficiency());
        assertEquals(List.of(TcMagic.id("first")), decoded.learnedSpells());
        assertEquals(Map.of(), decoded.spellTalents());
        assertEquals(0, decoded.bonusTalentPoints());
    }

    @Test
    void cooldownProgressTracksRemainingFraction() {
        Identifier spell = TcMagic.id("stupefy");
        MagicData data = MagicData.EMPTY.withCooldown(spell, 300L, 100L);
        assertEquals(1.0F, data.cooldownProgress(spell, 100L), 1.0E-4F);
        assertEquals(0.5F, data.cooldownProgress(spell, 200L), 1.0E-4F);
        assertEquals(0.0F, data.cooldownProgress(spell, 300L), 1.0E-4F);
    }

    @Test
    void learningAutoFillsEmptyHotbarAndForgettingClearsAllSlots() {
        Identifier a = TcMagic.id("a");
        Identifier b = TcMagic.id("b");
        MagicData learned = MagicData.EMPTY.withLearned(a).withLearned(b)
                .withSlot(SpellSlot.LEFT, Optional.of(a))
                .withSpellTalents(a, List.of("opt_1"))
                .withSpellTalents(b, List.of("opt_1", "opt_2"));

        assertEquals(Optional.of(a), learned.spellIn(SpellSlot.RIGHT));
        assertEquals(Optional.of(a), learned.spellIn(SpellSlot.LEFT));
        assertEquals(Optional.of(a), learned.spellIn(SpellSlot.HOTBAR_1));
        assertEquals(Optional.of(b), learned.spellIn(SpellSlot.HOTBAR_2));
        assertEquals(List.of(SpellSlot.LEFT, SpellSlot.RIGHT, SpellSlot.HOTBAR_1), learned.slotsFor(a));

        MagicData forgotten = learned.withForgotten(a);
        assertTrue(forgotten.spellIn(SpellSlot.LEFT).isEmpty());
        assertTrue(forgotten.spellIn(SpellSlot.RIGHT).isEmpty());
        assertTrue(forgotten.spellIn(SpellSlot.HOTBAR_1).isEmpty());
        assertEquals(Optional.of(b), forgotten.spellIn(SpellSlot.HOTBAR_2));
        assertEquals(List.of(), forgotten.talentsFor(a));
        assertEquals(List.of("opt_1", "opt_2"), forgotten.talentsFor(b));
    }

    private static MagicData roundTrip(MagicData data) {
        ByteBuf buffer = Unpooled.buffer();
        MagicData.STREAM_CODEC.encode(buffer, data);
        MagicData decoded = MagicData.STREAM_CODEC.decode(buffer);
        assertEquals(0, buffer.readableBytes(), "bytes left unread");
        return decoded;
    }
}
