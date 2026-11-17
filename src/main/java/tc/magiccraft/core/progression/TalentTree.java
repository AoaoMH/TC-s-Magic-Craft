package tc.magiccraft.core.progression;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;

/**
 * Validated collection of talent nodes loaded from datapacks and synced to clients.
 */
public final class TalentTree {
    public static final Identifier DEFAULT_ID = TcMagic.id("default");
    public static final TalentTree EMPTY = new TalentTree(List.of());

    public static final StreamCodec<ByteBuf, TalentTree> STREAM_CODEC = TalentNode.STREAM_CODEC
            .apply(ByteBufCodecs.list())
            .map(TalentTree::new, tree -> List.copyOf(tree.nodes()));

    private final List<TalentNode> orderedNodes;
    private final Map<Identifier, TalentNode> byId;

    public TalentTree(List<TalentNode> nodes) {
        Map<Identifier, TalentNode> map = new LinkedHashMap<>();
        for (TalentNode node : nodes) {
            map.put(node.id(), node);
        }
        this.orderedNodes = List.copyOf(map.values());
        this.byId = Map.copyOf(map);
    }

    public List<TalentNode> nodes() {
        return orderedNodes;
    }

    public Optional<TalentNode> node(Identifier id) {
        return Optional.ofNullable(byId.get(id));
    }

    public boolean contains(Identifier id) {
        return byId.containsKey(id);
    }

    public boolean isEmpty() {
        return orderedNodes.isEmpty();
    }

    public Collection<Identifier> ids() {
        return byId.keySet();
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof TalentTree other && orderedNodes.equals(other.orderedNodes);
    }

    @Override
    public int hashCode() {
        return orderedNodes.hashCode();
    }

    public record RawTree(List<TalentNode> nodes) {
        public static final Codec<RawTree> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TalentNode.CODEC.listOf().fieldOf("nodes").forGetter(RawTree::nodes))
                .apply(instance, RawTree::new));
    }

    public static DataResult<TalentTree> parseAndValidate(JsonElement json) {
        return parseAndValidate(json, BuiltInRegistries.ATTRIBUTE::containsKey);
    }

    /**
     * Parses and validates a talent tree JSON using a custom attribute existence predicate so pure
     * unit tests can run without full registry bootstrap if needed.
     */
    public static DataResult<TalentTree> parseAndValidate(JsonElement json, Predicate<Identifier> attributeExists) {
        DataResult<RawTree> decoded = RawTree.CODEC.parse(JsonOps.INSTANCE, json);
        if (decoded.error().isPresent()) {
            return DataResult.error(() -> decoded.error().get().message());
        }
        return validate(decoded.getOrThrow(), attributeExists);
    }

    public static DataResult<TalentTree> validate(RawTree raw, Predicate<Identifier> attributeExists) {
        if (raw.nodes().isEmpty()) {
            return DataResult.error(() -> "Talent tree must contain at least one node");
        }
        Map<Identifier, TalentNode> nodesById = new LinkedHashMap<>();
        for (TalentNode node : raw.nodes()) {
            if (node.cost() < 1) {
                return DataResult.error(() -> "Talent node " + node.id() + " must have cost >= 1, got " + node.cost());
            }
            if (nodesById.putIfAbsent(node.id(), node) != null) {
                return DataResult.error(() -> "Duplicate talent node id: " + node.id());
            }
            for (TalentNode.ModifierSpec modifier : node.modifiers()) {
                if (!Double.isFinite(modifier.amount())) {
                    return DataResult.error(() -> "Talent node " + node.id() + " has non-finite modifier amount");
                }
                if (!attributeExists.test(modifier.attribute())) {
                    return DataResult.error(() -> "Talent node " + node.id() + " references unknown attribute " + modifier.attribute());
                }
            }
        }
        for (TalentNode node : raw.nodes()) {
            for (Identifier prereq : node.prerequisites()) {
                if (prereq.equals(node.id())) {
                    return DataResult.error(() -> "Talent node " + node.id() + " cannot depend on itself");
                }
                if (!nodesById.containsKey(prereq)) {
                    return DataResult.error(() -> "Talent node " + node.id() + " references missing prerequisite " + prereq);
                }
            }
        }
        Map<Identifier, Integer> visitState = new HashMap<>();
        for (Identifier id : nodesById.keySet()) {
            if (hasCycle(id, nodesById, visitState)) {
                return DataResult.error(() -> "Talent tree contains a prerequisite cycle involving " + id);
            }
        }
        return DataResult.success(new TalentTree(raw.nodes()));
    }

    private static boolean hasCycle(Identifier id, Map<Identifier, TalentNode> nodesById, Map<Identifier, Integer> state) {
        int mark = state.getOrDefault(id, 0);
        if (mark == 1) {
            return true;
        }
        if (mark == 2) {
            return false;
        }
        state.put(id, 1);
        TalentNode node = nodesById.get(id);
        if (node != null) {
            for (Identifier prereq : node.prerequisites()) {
                if (hasCycle(prereq, nodesById, state)) {
                    return true;
                }
            }
        }
        state.put(id, 2);
        return false;
    }
}
