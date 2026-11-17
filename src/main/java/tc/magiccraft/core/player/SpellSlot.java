package tc.magiccraft.core.player;

import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/**
 * Every trigger slot a player can bind a learned spell to: left click, right click, or one of the
 * five quick-cast hotbar slots.
 */
public enum SpellSlot implements StringRepresentable {
    LEFT(-1),
    RIGHT(-1),
    HOTBAR_1(0),
    HOTBAR_2(1),
    HOTBAR_3(2),
    HOTBAR_4(3),
    HOTBAR_5(4);

    public static final int HOTBAR_COUNT = 5;
    public static final List<SpellSlot> HOTBAR = List.of(HOTBAR_1, HOTBAR_2, HOTBAR_3, HOTBAR_4, HOTBAR_5);
    public static final Codec<SpellSlot> CODEC = StringRepresentable.fromEnum(SpellSlot::values);
    private static final IntFunction<SpellSlot> BY_ID = ByIdMap.continuous(SpellSlot::ordinal, values(), ByIdMap.OutOfBoundsStrategy.CLAMP);
    public static final StreamCodec<ByteBuf, SpellSlot> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, SpellSlot::ordinal);

    private final int hotbarIndex;

    SpellSlot(int hotbarIndex) {
        this.hotbarIndex = hotbarIndex;
    }

    public boolean isHotbar() {
        return hotbarIndex >= 0;
    }

    /** Zero-based index in the quick-cast hotbar, or -1 for mouse slots. */
    public int hotbarIndex() {
        return hotbarIndex;
    }

    public static @Nullable SpellSlot byHotbarIndex(int index) {
        return index >= 0 && index < HOTBAR.size() ? HOTBAR.get(index) : null;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
