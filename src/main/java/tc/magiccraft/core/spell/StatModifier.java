package tc.magiccraft.core.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * A change a talent makes to one stat of its spell. All additions apply first, then the
 * multipliers are summed: two modifiers with {@code multiply = 0.3} give +60%, not +69%.
 *
 * @param stat     id of the modified stat
 * @param add      flat amount, in the unit of the stat (seconds for time stats)
 * @param multiply fraction added to the multiplier, so 0.3 means +30%
 */
public record StatModifier(Identifier stat, double add, double multiply) {
    public static final Codec<StatModifier> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("stat").forGetter(StatModifier::stat),
            Codec.DOUBLE.optionalFieldOf("add", 0.0).forGetter(StatModifier::add),
            Codec.DOUBLE.optionalFieldOf("multiply", 0.0).forGetter(StatModifier::multiply))
            .apply(instance, StatModifier::new));

    public static final StreamCodec<ByteBuf, StatModifier> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, StatModifier::stat,
            ByteBufCodecs.DOUBLE, StatModifier::add,
            ByteBufCodecs.DOUBLE, StatModifier::multiply,
            StatModifier::new);

    public static StatModifier add(SpellStat stat, double amount) {
        return new StatModifier(stat.id(), amount, 0.0);
    }

    public static StatModifier multiply(SpellStat stat, double fraction) {
        return new StatModifier(stat.id(), 0.0, fraction);
    }
}
