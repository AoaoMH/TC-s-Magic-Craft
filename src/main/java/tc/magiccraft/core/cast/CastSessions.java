package tc.magiccraft.core.cast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.network.ActiveSpellPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSlot;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * Tracks each player's running sustained spells. Toggle spells (such as Lumos) persist
 * independently alongside channels and instant casts, while at most one channel runs per player.
 * Kept in memory only: a running effect never survives logout, death or a server stop.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
final class CastSessions {
    private static final Map<UUID, Map<Identifier, ActiveCast>> ACTIVE = new HashMap<>();

    private CastSessions() {
    }

    record ActiveCast(
            @Nullable SpellSlot slot,
            CastContext context,
            SustainedSpell.Effect effect,
            long startedAtTick,
            long endGameTime,
            AtomicBoolean skipCooldownOnEnd,
            AtomicReference<Double> cooldownScale) {
    }

    static @Nullable ActiveCast get(ServerPlayer player, Identifier spellId) {
        Map<Identifier, ActiveCast> sessions = ACTIVE.get(player.getUUID());
        return sessions != null ? sessions.get(spellId) : null;
    }

    static boolean isActive(ServerPlayer player, Identifier spellId) {
        return get(player, spellId) != null;
    }

    static Optional<CastContext> activeContext(ServerPlayer player, Identifier spellId) {
        ActiveCast active = get(player, spellId);
        return active != null ? Optional.of(active.context()) : Optional.empty();
    }

    static boolean lightsWand(ServerPlayer player) {
        Map<Identifier, ActiveCast> sessions = ACTIVE.get(player.getUUID());
        if (sessions == null || sessions.isEmpty()) {
            return false;
        }
        for (ActiveCast active : sessions.values()) {
            if (active.effect().lightsWand()) {
                return true;
            }
        }
        return false;
    }

    static void start(@Nullable SpellSlot slot, CastContext context, SustainedSpell.Effect effect) {
        ServerPlayer caster = context.caster();
        if (context.spell().form() == CastForm.CHANNEL) {
            endChannels(caster, SustainedSpell.EndReason.INTERRUPTED);
        }
        if (isActive(caster, context.spellId())) {
            end(caster, context.spellId(), SustainedSpell.EndReason.INTERRUPTED);
        }
        long now = context.level().getGameTime();
        boolean timed = context.values().durationTicks() > 0 && effect.expiresWithDuration();
        long endGameTime = timed ? now + context.values().durationTicks() : Long.MAX_VALUE;
        ACTIVE.computeIfAbsent(caster.getUUID(), ignored -> new LinkedHashMap<>())
                .put(context.spellId(), new ActiveCast(slot, context, effect, now, endGameTime, new AtomicBoolean(false), new AtomicReference<>(1.0)));
        syncActiveSpells(caster);
    }

    static void end(ServerPlayer player, Identifier spellId) {
        end(player, spellId, SustainedSpell.EndReason.MANUAL);
    }

    static void end(ServerPlayer player, Identifier spellId, SustainedSpell.EndReason reason) {
        Map<Identifier, ActiveCast> sessions = ACTIVE.get(player.getUUID());
        if (sessions == null) {
            return;
        }
        ActiveCast active = sessions.remove(spellId);
        if (active == null) {
            return;
        }
        if (sessions.isEmpty()) {
            ACTIVE.remove(player.getUUID());
        }
        try {
            active.effect().end(reason);
        } finally {
            if (!active.skipCooldownOnEnd().get()) {
                SpellCasting.startCooldown(active.context(), active.cooldownScale().get());
            }
            syncActiveSpells(player);
        }
    }

    static void skipNextCooldown(ServerPlayer player, Identifier spellId) {
        ActiveCast active = get(player, spellId);
        if (active != null) {
            active.skipCooldownOnEnd().set(true);
        }
    }

    static void scaleNextCooldown(ServerPlayer player, Identifier spellId, double scale) {
        ActiveCast active = get(player, spellId);
        if (active != null) {
            active.cooldownScale().set(Math.max(0.0, scale));
        }
    }

    static long activeElapsedTicks(ServerPlayer player, Identifier spellId) {
        ActiveCast active = get(player, spellId);
        if (active == null) {
            return -1L;
        }
        return Math.max(0L, player.level().getGameTime() - active.startedAtTick());
    }

    static void endChannelForSlot(ServerPlayer player, SpellSlot slot) {
        Map<Identifier, ActiveCast> sessions = ACTIVE.get(player.getUUID());
        if (sessions == null) {
            return;
        }
        for (ActiveCast active : List.copyOf(sessions.values())) {
            if (active.slot() == slot && active.context().spell().form() == CastForm.CHANNEL) {
                end(player, active.context().spellId(), SustainedSpell.EndReason.MANUAL);
            }
        }
    }

    static void endChannels(ServerPlayer player, SustainedSpell.EndReason reason) {
        Map<Identifier, ActiveCast> sessions = ACTIVE.get(player.getUUID());
        if (sessions == null) {
            return;
        }
        for (ActiveCast active : List.copyOf(sessions.values())) {
            if (active.context().spell().form() == CastForm.CHANNEL) {
                end(player, active.context().spellId(), reason);
            }
        }
    }

    static void endAll(ServerPlayer player) {
        Map<Identifier, ActiveCast> sessions = ACTIVE.get(player.getUUID());
        if (sessions == null) {
            return;
        }
        for (Identifier spellId : List.copyOf(sessions.keySet())) {
            end(player, spellId, SustainedSpell.EndReason.INTERRUPTED);
        }
    }

    private static boolean shouldContinue(@Nullable ServerPlayer current, ActiveCast active) {
        ServerPlayer player = active.context().caster();
        MagicData data = MagicData.of(player);
        Identifier spellId = active.context().spellId();
        boolean learned = data.hasLearned(spellId);
        boolean slotStillValid = active.context().spell().form() == CastForm.TOGGLE
                || active.slot() == null
                || data.spellIn(active.slot()).filter(spellId::equals).isPresent();
        boolean requiresWand = !(active.context().spell() instanceof SustainedSpell sustained) || sustained.requiresHeldWand();
        boolean wandCondition = !requiresWand || player.getMainHandItem().is(MagicTags.WANDS);
        return current == player
                && player.isAlive()
                && !player.isSpectator()
                && wandCondition
                && learned
                && slotStillValid
                && player.level().getGameTime() < active.endGameTime()
                && active.effect().tick();
    }

    private static void syncActiveSpells(ServerPlayer player) {
        if (player.connection != null && player.connection.isAcceptingMessages() && player.connection.hasChannel(ActiveSpellPayload.TYPE)) {
            Map<Identifier, ActiveCast> sessions = ACTIVE.get(player.getUUID());
            List<Identifier> ids = sessions == null ? List.of() : new ArrayList<>(sessions.keySet());
            PacketDistributor.sendToPlayer(player, new ActiveSpellPayload(ids));
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (Map<Identifier, ActiveCast> sessions : List.copyOf(ACTIVE.values())) {
            for (ActiveCast active : List.copyOf(sessions.values())) {
                ServerPlayer caster = active.context().caster();
                ServerPlayer current = event.getServer().getPlayerList().getPlayer(caster.getUUID());
                if (current == caster && caster.level().getGameTime() >= active.endGameTime()) {
                    end(caster, active.context().spellId(), SustainedSpell.EndReason.EXPIRED);
                } else if (!shouldContinue(current, active)) {
                    end(caster, active.context().spellId(), SustainedSpell.EndReason.INTERRUPTED);
                }
            }
        }
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            endAll(player);
            SpellCasting.clearBasicCooldown(player.getUUID());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        SpellCasting.clearAllBasicCooldowns();
    }
}
