package tc.magiccraft.core.effect;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.network.SpellVisualPayload;

/** The part of being stunned that attribute modifiers cannot express: no attacking, no targeting. */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class StunHandler {
    /** Transient mark applied by spells/talents that suppress attacks without locking camera pose. */
    public static final Identifier MARK_NO_ATTACK = TcMagic.id("no_attack");
    private static final float STUNNED_HEAD_PITCH = 28.0F;
    private static final Map<UUID, float[]> LOCKED_ROTATIONS = new ConcurrentHashMap<>();
    private static final List<Consumer<LivingEntity>> RELEASE_HANDLERS = new CopyOnWriteArrayList<>();

    private StunHandler() {
    }

    public static void registerReleaseHandler(Consumer<LivingEntity> handler) {
        RELEASE_HANDLERS.add(handler);
    }

    public static void preventAttacks(LivingEntity entity, int durationTicks, @org.jspecify.annotations.Nullable LivingEntity caster) {
        SpellMarks.apply(entity, MARK_NO_ATTACK, durationTicks, 1.0, caster);
        if (entity instanceof Mob mob) {
            mob.setTarget(null);
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }

    private static boolean isAttackBlocked(LivingEntity entity) {
        return entity.hasEffect(MagicEffects.STUNNED) || SpellMarks.get(entity, MARK_NO_ATTACK).isPresent();
    }

    @SubscribeEvent
    static void onEffectAdded(MobEffectEvent.Added event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || !event.getEffectInstance().is(MagicEffects.STUNNED)) {
            return;
        }
        if (entity instanceof Mob mob) {
            clearMobAi(mob);
            float[] locked = new float[]{mob.getYRot(), mob.yHeadRot, mob.yBodyRot};
            LOCKED_ROTATIONS.put(mob.getUUID(), locked);
            lockMobPose(mob, locked);
        }
        if (entity.level() instanceof ServerLevel level) {
            int durationTicks = event.getEffectInstance().getDuration();
            SpellVisualPayload.broadcastNearby(level, entity.position(), -1,
                    SpellVisualPayload.Kind.STUN_START, entity.getId(),
                    new net.minecraft.world.phys.Vec3(durationTicks, 0.0, 0.0), 0xFFD166);
        }
    }

    @SubscribeEvent
    static void onEffectRemoved(MobEffectEvent.Remove event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide() && event.getEffect().is(MagicEffects.STUNNED)) {
            releaseStun(entity);
        }
    }

    @SubscribeEvent
    static void onEffectExpired(MobEffectEvent.Expired event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide() && event.getEffectInstance() != null && event.getEffectInstance().is(MagicEffects.STUNNED)) {
            releaseStun(entity);
        }
    }

    @SubscribeEvent
    static void onEntityTickPre(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide()) {
            if (mob.hasEffect(MagicEffects.STUNNED)) {
                clearMobAi(mob);
                LOCKED_ROTATIONS.computeIfAbsent(mob.getUUID(), ignored -> new float[]{mob.getYRot(), mob.yHeadRot, mob.yBodyRot});
            } else if (SpellMarks.get(mob, MARK_NO_ATTACK).isPresent()) {
                mob.setTarget(null);
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }

    @SubscribeEvent
    static void onEntityTickPost(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        if (!mob.hasEffect(MagicEffects.STUNNED)) {
            LOCKED_ROTATIONS.remove(mob.getUUID());
            return;
        }
        float[] locked = LOCKED_ROTATIONS.computeIfAbsent(mob.getUUID(), ignored -> new float[]{mob.getYRot(), mob.yHeadRot, mob.yBodyRot});
        lockMobPose(mob, locked);
    }

    @SubscribeEvent
    static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            LOCKED_ROTATIONS.remove(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LOCKED_ROTATIONS.clear();
    }

    @SubscribeEvent
    static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() != null && isAttackBlocked(event.getEntity())) {
            event.setNewAboutToBeSetTarget(null);
        }
    }

    /** Melee only: an arrow shot before the stun still lands. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().isDirect() && event.getSource().getEntity() instanceof LivingEntity attacker && isAttackBlocked(attacker)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onPlayerAttack(AttackEntityEvent event) {
        if (isAttackBlocked(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    private static void clearMobAi(Mob mob) {
        mob.setTarget(null);
        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        mob.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
        mob.getNavigation().stop();
    }

    private static void lockMobPose(Mob mob, float[] locked) {
        mob.setYRot(locked[0]);
        mob.yRotO = locked[0];
        mob.setYHeadRot(locked[1]);
        mob.yHeadRotO = locked[1];
        mob.setYBodyRot(locked[2]);
        mob.yBodyRotO = locked[2];
        mob.setXRot(STUNNED_HEAD_PITCH);
        mob.xRotO = STUNNED_HEAD_PITCH;
    }

    private static void releaseStun(LivingEntity entity) {
        LOCKED_ROTATIONS.remove(entity.getUUID());
        if (entity instanceof Mob mob) {
            mob.setXRot(0.0F);
            mob.xRotO = 0.0F;
        }
        if (entity.level() instanceof ServerLevel level) {
            SpellVisualPayload.broadcastNearby(level, entity.position(), -1,
                    SpellVisualPayload.Kind.STUN_END, entity.getId(), entity.position(), 0xFFD166);
        }
        for (Consumer<LivingEntity> handler : RELEASE_HANDLERS) {
            handler.accept(entity);
        }
    }
}
