package tc.magiccraft.core.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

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
                List.of(TcMagic.id("talent_a"), TcMagic.id("talent_b")),
                Optional.of(GlobalPos.of(Level.NETHER, new BlockPos(12, -40, 3000))));

        assertEquals(data, roundTrip(data));
    }

    @Test
    void emptyDataDecodesToEmptyData() {
        assertEquals(MagicData.EMPTY, roundTrip(MagicData.EMPTY));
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
                .withSlot(SpellSlot.LEFT, Optional.of(a));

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
    }

    private static MagicData roundTrip(MagicData data) {
        ByteBuf buffer = Unpooled.buffer();
        MagicData.STREAM_CODEC.encode(buffer, data);
        MagicData decoded = MagicData.STREAM_CODEC.decode(buffer);
        assertEquals(0, buffer.readableBytes(), "bytes left unread");
        return decoded;
    }
}
