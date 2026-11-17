package tc.magiccraft.core.progression;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * One node in a data-driven talent tree.
 */
public record TalentNode(
        Identifier id,
        String name,
        String description,
        int x,
        int y,
        int cost,
        List<Identifier> prerequisites,
        List<ModifierSpec> modifiers,
        Optional<Identifier> icon) {
    public static final Codec<TalentNode> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(TalentNode::id),
            Codec.STRING.fieldOf("name").forGetter(TalentNode::name),
            Codec.STRING.optionalFieldOf("description", "").forGetter(TalentNode::description),
            Codec.INT.fieldOf("x").forGetter(TalentNode::x),
            Codec.INT.fieldOf("y").forGetter(TalentNode::y),
            Codec.INT.optionalFieldOf("cost", 1).forGetter(TalentNode::cost),
            Identifier.CODEC.listOf().optionalFieldOf("prerequisites", List.of()).forGetter(TalentNode::prerequisites),
            ModifierSpec.CODEC.listOf().optionalFieldOf("modifiers", List.of()).forGetter(TalentNode::modifiers),
            Identifier.CODEC.optionalFieldOf("icon").forGetter(TalentNode::icon))
            .apply(instance, TalentNode::new));

    public static final StreamCodec<ByteBuf, TalentNode> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, TalentNode::id,
            ByteBufCodecs.STRING_UTF8, TalentNode::name,
            ByteBufCodecs.STRING_UTF8, TalentNode::description,
            ByteBufCodecs.VAR_INT, TalentNode::x,
            ByteBufCodecs.VAR_INT, TalentNode::y,
            ByteBufCodecs.VAR_INT, TalentNode::cost,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), TalentNode::prerequisites,
            ModifierSpec.STREAM_CODEC.apply(ByteBufCodecs.list()), TalentNode::modifiers,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), TalentNode::icon,
            TalentNode::new);

    public TalentNode {
        prerequisites = List.copyOf(prerequisites);
        modifiers = List.copyOf(modifiers);
    }

    public record ModifierSpec(
            Identifier attribute,
            double amount,
            AttributeModifier.Operation operation) {
        public static final Codec<ModifierSpec> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("attribute").forGetter(ModifierSpec::attribute),
                Codec.DOUBLE.fieldOf("amount").forGetter(ModifierSpec::amount),
                AttributeModifier.Operation.CODEC.optionalFieldOf("operation", AttributeModifier.Operation.ADD_VALUE)
                        .forGetter(ModifierSpec::operation))
                .apply(instance, ModifierSpec::new));

        public static final StreamCodec<ByteBuf, ModifierSpec> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, ModifierSpec::attribute,
                ByteBufCodecs.DOUBLE, ModifierSpec::amount,
                AttributeModifier.Operation.STREAM_CODEC, ModifierSpec::operation,
                ModifierSpec::new);
    }
}
