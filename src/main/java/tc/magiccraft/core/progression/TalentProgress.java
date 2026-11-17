package tc.magiccraft.core.progression;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.network.SyncTalentTreePayload;
import tc.magiccraft.core.player.MagicData;

/**
 * Server-authoritative talent allocation, validation, modifier application, and datapack/level
 * reconciliation.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class TalentProgress {
    private static final String MODIFIER_PREFIX = "talent/";

    public enum NodeState {
        ALLOCATED,
        AVAILABLE,
        LOCKED
    }

    private TalentProgress() {
    }

    public static int spentPoints(MagicData data, TalentTree tree) {
        int spent = 0;
        for (Identifier id : data.talents()) {
            TalentNode node = tree.node(id).orElse(null);
            if (node != null) {
                spent += node.cost();
            }
        }
        return spent;
    }

    public static int remainingPoints(MagicData data, TalentTree tree) {
        return Math.max(0, MagicProgress.totalTalentPointsForLevel(data.level()) - spentPoints(data, tree));
    }

    public static NodeState stateOf(TalentNode node, MagicData data, TalentTree tree) {
        if (data.talents().contains(node.id())) {
            return NodeState.ALLOCATED;
        }
        if (remainingPoints(data, tree) < node.cost()) {
            return NodeState.LOCKED;
        }
        if (prerequisitesMet(node, data)) {
            return NodeState.AVAILABLE;
        }
        return NodeState.LOCKED;
    }

    public static boolean prerequisitesMet(TalentNode node, MagicData data) {
        if (node.prerequisites().isEmpty()) {
            return true;
        }
        for (Identifier prereq : node.prerequisites()) {
            if (data.talents().contains(prereq)) {
                return true;
            }
        }
        return false;
    }

    public static boolean allocate(ServerPlayer player, Identifier nodeId) {
        return allocate(player, nodeId, TalentTreeManager.current());
    }

    public static boolean allocate(ServerPlayer player, Identifier nodeId, TalentTree tree) {
        TalentNode node = tree.node(nodeId).orElse(null);
        if (node == null) {
            return false;
        }
        MagicData data = MagicData.of(player);
        if (stateOf(node, data, tree) != NodeState.AVAILABLE) {
            return false;
        }
        List<Identifier> updatedTalents = new ArrayList<>(data.talents());
        updatedTalents.add(nodeId);
        MagicData updated = MagicData.update(player, current -> current.withTalents(updatedTalents));
        applyModifiers(player, updated, tree);
        return true;
    }

    /**
     * Prunes talents removed from the active tree (refunding their points), resets all talents if
     * the player's level fell below spent points, and refreshes every attribute modifier.
     */
    public static MagicData reconcile(ServerPlayer player, TalentTree tree) {
        MagicData data = MagicData.of(player);
        List<Identifier> valid = new ArrayList<>(data.talents().size());
        Set<Identifier> seen = new HashSet<>();
        for (Identifier id : data.talents()) {
            if (tree.contains(id) && seen.add(id)) {
                valid.add(id);
            }
        }
        int spent = 0;
        for (Identifier id : valid) {
            spent += tree.node(id).map(TalentNode::cost).orElse(0);
        }
        if (spent > MagicProgress.totalTalentPointsForLevel(data.level())) {
            valid = List.of();
        }
        MagicData result = data;
        if (!valid.equals(data.talents())) {
            List<Identifier> finalValid = List.copyOf(valid);
            result = MagicData.update(player, current -> current.withTalents(finalValid));
        }
        applyModifiers(player, result, tree);
        return result;
    }

    public static int resetTalents(ServerPlayer player, TalentTree tree) {
        MagicData current = MagicData.of(player);
        int count = current.talents().size();
        if (count > 0) {
            current = MagicData.update(player, data -> data.withTalents(List.of()));
        }
        applyModifiers(player, current, tree);
        return count;
    }

    public static MagicData setLevel(ServerPlayer player, int newLevel, TalentTree tree) {
        int clamped = Math.clamp(newLevel, MagicProgress.MIN_LEVEL, MagicProgress.MAX_LEVEL);
        MagicData.update(player, data -> data.withProgress(clamped, 0));
        return reconcile(player, tree);
    }

    public static void applyModifiers(ServerPlayer player, MagicData data, TalentTree tree) {
        for (Holder<Attribute> holder : BuiltInRegistries.ATTRIBUTE.listElements().toList()) {
            AttributeInstance instance = player.getAttribute(holder);
            if (instance == null) {
                continue;
            }
            for (AttributeModifier existing : List.copyOf(instance.getModifiers())) {
                if (existing.id().getNamespace().equals(TcMagic.MODID) && existing.id().getPath().startsWith(MODIFIER_PREFIX)) {
                    instance.removeModifier(existing.id());
                }
            }
        }
        for (Identifier id : data.talents()) {
            TalentNode node = tree.node(id).orElse(null);
            if (node == null) {
                continue;
            }
            for (int index = 0; index < node.modifiers().size(); index++) {
                TalentNode.ModifierSpec spec = node.modifiers().get(index);
                Holder<Attribute> attr = BuiltInRegistries.ATTRIBUTE.get(spec.attribute()).orElse(null);
                if (attr == null) {
                    continue;
                }
                AttributeInstance instance = player.getAttribute(attr);
                if (instance != null) {
                    instance.addOrUpdateTransientModifier(new AttributeModifier(modifierId(id, index), spec.amount(), spec.operation()));
                }
            }
        }
    }

    public static Identifier modifierId(Identifier nodeId, int index) {
        return TcMagic.id(MODIFIER_PREFIX + nodeId.getNamespace() + "/" + nodeId.getPath() + "/" + index);
    }

    public static void syncTree(ServerPlayer player, TalentTree tree) {
        if (player.connection != null && player.connection.isAcceptingMessages() && player.connection.hasChannel(SyncTalentTreePayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new SyncTalentTreePayload(tree));
        }
    }

    @SubscribeEvent
    static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TalentTree tree = TalentTreeManager.current();
            reconcile(player, tree);
            syncTree(player, tree);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reconcile(player, TalentTreeManager.current());
        }
    }

    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reconcile(player, TalentTreeManager.current());
        }
    }

    @SubscribeEvent
    static void onDatapackSync(OnDatapackSyncEvent event) {
        TalentTree tree = TalentTreeManager.current();
        event.getRelevantPlayers().forEach(player -> {
            reconcile(player, tree);
            syncTree(player, tree);
        });
    }
}
