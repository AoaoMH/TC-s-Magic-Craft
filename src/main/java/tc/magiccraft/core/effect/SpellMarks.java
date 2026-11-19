package tc.magiccraft.core.effect;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.player.MagicAttachments;

/**
 * Transient per-entity marks left by spells and talent perks, with automatic expiry cleanup and
 * handler dispatch for entity lifecycle events.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class SpellMarks {
    private static final Map<Identifier, BiConsumer<LivingFallEvent, Entry>> FALL_HANDLERS = new ConcurrentHashMap<>();
    private static final Map<Identifier, BiConsumer<LivingIncomingDamageEvent, Entry>> INCOMING_DAMAGE_HANDLERS = new ConcurrentHashMap<>();
    private static final Map<Identifier, BiConsumer<LivingIncomingDamageEvent, Entry>> OUTGOING_DAMAGE_HANDLERS = new ConcurrentHashMap<>();
    private static final Map<Identifier, BiConsumer<LivingDamageEvent.Post, Entry>> POST_DAMAGE_HANDLERS = new ConcurrentHashMap<>();
    private static final Map<Identifier, BiConsumer<LivingChangeTargetEvent, Entry>> TARGET_CHANGE_HANDLERS = new ConcurrentHashMap<>();

    private final Map<Identifier, Entry> entries = new LinkedHashMap<>();

    public record Entry(long expiresAtTick, double value, @Nullable UUID casterId) {
    }

    public void put(Identifier markId, long currentTick, int durationTicks, double value, @Nullable UUID casterId) {
        purgeExpired(currentTick);
        long expiresAtTick = currentTick + Math.max(1, durationTicks);
        entries.put(markId, new Entry(expiresAtTick, value, casterId));
    }

    public Optional<Entry> get(Identifier markId, long currentTick) {
        purgeExpired(currentTick);
        return Optional.ofNullable(entries.get(markId));
    }

    public void remove(Identifier markId) {
        entries.remove(markId);
    }

    public void clear() {
        entries.clear();
    }

    public void purgeExpired(long currentTick) {
        entries.values().removeIf(entry -> currentTick >= entry.expiresAtTick());
    }

    public Map<Identifier, Entry> active(long currentTick) {
        purgeExpired(currentTick);
        return Map.copyOf(entries);
    }

    public int size() {
        return entries.size();
    }

    public static void apply(Entity target, Identifier markId, int durationTicks, double value, @Nullable Entity caster) {
        if (target.level().isClientSide()) {
            return;
        }
        long now = target.level().getGameTime();
        UUID casterId = caster != null ? caster.getUUID() : null;
        target.getData(MagicAttachments.SPELL_MARKS).put(markId, now, durationTicks, value, casterId);
    }

    public static Optional<Entry> get(Entity target, Identifier markId) {
        if (!target.hasData(MagicAttachments.SPELL_MARKS)) {
            return Optional.empty();
        }
        return target.getData(MagicAttachments.SPELL_MARKS).get(markId, target.level().getGameTime());
    }

    public static void clear(Entity target, Identifier markId) {
        if (target.hasData(MagicAttachments.SPELL_MARKS)) {
            target.getData(MagicAttachments.SPELL_MARKS).remove(markId);
        }
    }

    public static void registerFallHandler(Identifier markId, BiConsumer<LivingFallEvent, Entry> handler) {
        FALL_HANDLERS.put(markId, handler);
    }

    public static void registerIncomingDamageHandler(Identifier markId, BiConsumer<LivingIncomingDamageEvent, Entry> handler) {
        INCOMING_DAMAGE_HANDLERS.put(markId, handler);
    }

    public static void registerOutgoingDamageHandler(Identifier markId, BiConsumer<LivingIncomingDamageEvent, Entry> handler) {
        OUTGOING_DAMAGE_HANDLERS.put(markId, handler);
    }

    public static void registerPostDamageHandler(Identifier markId, BiConsumer<LivingDamageEvent.Post, Entry> handler) {
        POST_DAMAGE_HANDLERS.put(markId, handler);
    }

    public static void registerTargetChangeHandler(Identifier markId, BiConsumer<LivingChangeTargetEvent, Entry> handler) {
        TARGET_CHANGE_HANDLERS.put(markId, handler);
    }

    @SubscribeEvent
    static void onLivingFall(LivingFallEvent event) {
        dispatch(event.getEntity(), FALL_HANDLERS, event);
    }

    @SubscribeEvent
    static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker != null) {
            dispatch(attacker, OUTGOING_DAMAGE_HANDLERS, event);
        }
        dispatch(event.getEntity(), INCOMING_DAMAGE_HANDLERS, event);
    }

    @SubscribeEvent
    static void onLivingDamagePost(LivingDamageEvent.Post event) {
        dispatch(event.getEntity(), POST_DAMAGE_HANDLERS, event);
    }

    @SubscribeEvent
    static void onLivingChangeTarget(LivingChangeTargetEvent event) {
        dispatch(event.getEntity(), TARGET_CHANGE_HANDLERS, event);
    }

    private static <E> void dispatch(Entity entity, Map<Identifier, BiConsumer<E, Entry>> handlers, E event) {
        if (entity.level().isClientSide() || !entity.hasData(MagicAttachments.SPELL_MARKS)) {
            return;
        }
        Map<Identifier, Entry> activeMarks = entity.getData(MagicAttachments.SPELL_MARKS).active(entity.level().getGameTime());
        for (Map.Entry<Identifier, Entry> entry : activeMarks.entrySet()) {
            BiConsumer<E, Entry> handler = handlers.get(entry.getKey());
            if (handler != null) {
                handler.accept(event, entry.getValue());
            }
        }
    }
}
