package tc.magiccraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.entity.SpellBolt;
import tc.magiccraft.core.network.SpellVisualPayload;

/**
 * Tracks per-player wand cast gestures, meandering spell missile trails, active levitation wraps,
 * stun halos, Protego bubble wards, and anti-wall wisp illumination on the client.
 */
public final class WandCastAnimator {
    private static final long FLICK_DURATION_MS = 320L;
    private static final long LIFT_DURATION_MS = 420L;
    private static final long BEAM_TRAVEL_MS = 50L;
    private static final long BOLT_BEAM_DURATION_MS = 450L;
    private static final long RAY_BEAM_DURATION_MS = 500L;
    private static final long BEAM_CORE_MS = 150L;
    private static final long LEVITATE_SHOT_DURATION_MS = 500L;
    private static final long DEFLECT_FLASH_MS = 280L;
    private static final long PROJECTILE_TRAIL_WINDOW_MS = 700L;
    private static final long PROJECTILE_FADEOUT_MS = 450L;
    private static final int PROJECTILE_MAX_SAMPLES = 48;
    private static final long WISP_HEARTBEAT_TIMEOUT_MS = 4500L;
    private static final float STUNNED_HEAD_PITCH = 28.0F;
    private static final Identifier LUMOS_ID = TcMagic.id("lumos");

    public enum MotionKind {
        NONE,
        FLICK,
        LIFT
    }

    public static final class PlayerMotion {
        MotionKind kind = MotionKind.NONE;
        long motionStartMillis;
        int comboIndex;
        boolean channelingLevitate;
        int levitateTargetId = -1;
        boolean channelingWard;
        long lastDeflectMillis;
        int color = 0x7CE8FF;
    }

    public record BeamEffect(
            Vec3 start,
            Vec3 end,
            int color,
            long startMillis,
            long travelMillis,
            long durationMillis,
            long coreMillis,
            float baseWidth,
            long seed,
            boolean impactBurst) {
    }

    public record TrailSample(Vec3 pos, long millis) {
    }

    public static final class BoltTrail {
        public final int entityId;
        public final int color;
        public final long seed;
        public final Deque<TrailSample> samples = new ArrayDeque<>();
        long lastSeenMillis;
        boolean active = true;

        BoltTrail(int entityId, int color, long seed, long now) {
            this.entityId = entityId;
            this.color = color;
            this.seed = seed;
            this.lastSeenMillis = now;
        }
    }

    public static final class StunVisual {
        public final int entityId;
        public final int color;
        public final long expireMillis;
        boolean poseCaptured;
        float lockedYaw;
        float lockedHeadYaw;
        float lockedBodyYaw;

        StunVisual(int entityId, int color, long expireMillis) {
            this.entityId = entityId;
            this.color = color;
            this.expireMillis = expireMillis;
        }
    }

    public static final class WispVisual {
        public final int playerId;
        public int color;
        public Vec3 smoothPos;
        long lastHeartbeatMillis;

        WispVisual(int playerId, int color, Vec3 smoothPos, long now) {
            this.playerId = playerId;
            this.color = color;
            this.smoothPos = smoothPos;
            this.lastHeartbeatMillis = now;
        }
    }

    private static final Map<Integer, PlayerMotion> MOTIONS = new HashMap<>();
    private static final List<BeamEffect> BEAMS = new ArrayList<>();
    private static final Map<Integer, BoltTrail> BOLT_TRAILS = new HashMap<>();
    private static final Map<Integer, StunVisual> STUN_VISUALS = new HashMap<>();
    private static final Map<Integer, WispVisual> WISP_VISUALS = new HashMap<>();
    private static long beamSequence;

    private WandCastAnimator() {
    }

    public static void onVisual(SpellVisualPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = Util.getMillis();
        PlayerMotion motion = MOTIONS.computeIfAbsent(payload.casterId(), ignored -> new PlayerMotion());
        Entity caster = mc.level.getEntity(payload.casterId());

        switch (payload.kind()) {
            case FLICK_BOLT -> {
                triggerFlick(motion, payload.color(), now);
                if (caster != null) {
                    Vec3 tip = wandTipWorldPos(mc, caster, 1.0F);
                    Vec3 end = payload.targetPos();
                    long durationMs = beamDurationMs(BOLT_BEAM_DURATION_MS, ClientConfig.trailLingerScale());
                    BEAMS.add(new BeamEffect(tip, end, payload.color(), now, BEAM_TRAVEL_MS, durationMs, beamCoreMs(ClientConfig.trailLingerScale()), 0.055F, nextSeed(now), true));
                    spawnImpactSparks(mc, end, payload.color(), 7);
                }
            }
            case CAST_FLICK -> triggerFlick(motion, payload.color(), now);
            case BEAM -> {
                triggerFlick(motion, payload.color(), now);
                if (caster != null) {
                    Vec3 tip = wandTipWorldPos(mc, caster, 1.0F);
                    Vec3 end = payload.targetPos();
                    long durationMs = beamDurationMs(RAY_BEAM_DURATION_MS, ClientConfig.trailLingerScale());
                    BEAMS.add(new BeamEffect(tip, end, payload.color(), now, BEAM_TRAVEL_MS, durationMs, beamCoreMs(ClientConfig.trailLingerScale()), 0.075F, nextSeed(now), true));
                    spawnImpactSparks(mc, end, payload.color(), 10);
                }
            }
            case LIGHT_LIFT -> {
                motion.kind = MotionKind.LIFT;
                motion.motionStartMillis = now;
                motion.color = payload.color();
                if (caster != null) {
                    Vec3 tip = wandTipWorldPos(mc, caster, 1.0F);
                    mc.level.addParticle(new DustParticleOptions(payload.color(), 0.7F), tip.x, tip.y, tip.z, 0.0, 0.03, 0.0);
                }
            }
            case LEVITATE_START -> {
                motion.channelingLevitate = true;
                motion.levitateTargetId = payload.targetId();
                motion.color = payload.color();
                if (caster != null) {
                    Vec3 tip = wandTipWorldPos(mc, caster, 1.0F);
                    long durationMs = beamDurationMs(LEVITATE_SHOT_DURATION_MS, ClientConfig.trailLingerScale());
                    BEAMS.add(new BeamEffect(tip, payload.targetPos(), payload.color(), now, BEAM_TRAVEL_MS, durationMs, beamCoreMs(ClientConfig.trailLingerScale()), 0.070F, nextSeed(now), true));
                    spawnImpactSparks(mc, payload.targetPos(), payload.color(), 8);
                }
            }
            case LEVITATE_END -> {
                motion.channelingLevitate = false;
                motion.levitateTargetId = -1;
            }
            case WARD_START -> {
                motion.channelingWard = true;
                motion.color = payload.color();
            }
            case WARD_END -> motion.channelingWard = false;
            case DEFLECT_SPARK -> {
                motion.lastDeflectMillis = now;
                Vec3 hit = payload.targetPos();
                for (int i = 0; i < 8; i++) {
                    double vx = (mc.level.getRandom().nextDouble() - 0.5) * 0.25;
                    double vy = (mc.level.getRandom().nextDouble() - 0.3) * 0.22;
                    double vz = (mc.level.getRandom().nextDouble() - 0.5) * 0.25;
                    mc.level.addParticle(ParticleTypes.END_ROD, hit.x, hit.y, hit.z, vx, vy, vz);
                }
            }
            case STUN_START -> {
                long durationMs = Math.max(1200L, Math.round(payload.targetX() * 50.0) + 600L);
                STUN_VISUALS.put(payload.targetId(), new StunVisual(payload.targetId(), payload.color(), now + durationMs));
            }
            case STUN_END -> {
                STUN_VISUALS.remove(payload.targetId());
                Entity target = mc.level.getEntity(payload.targetId());
                if (target instanceof Mob mob) {
                    mob.setXRot(0.0F);
                    mob.xRotO = 0.0F;
                }
            }
            case WISP_START -> {
                Vec3 initialPos = caster instanceof Player player ? findSafeWispTarget(mc, player, 1.0F) : payload.targetPos();
                WispVisual existing = WISP_VISUALS.get(payload.casterId());
                if (existing == null) {
                    WISP_VISUALS.put(payload.casterId(), new WispVisual(payload.casterId(), payload.color(), initialPos, now));
                } else {
                    existing.color = payload.color();
                    existing.lastHeartbeatMillis = now;
                }
            }
            case WISP_END -> WISP_VISUALS.remove(payload.casterId());
            case CRIT_HIT -> {
                Vec3 hit = payload.targetPos();
                spawnImpactSparks(mc, hit, payload.color(), 14);
                for (int i = 0; i < 10; i++) {
                    double vx = (mc.level.getRandom().nextDouble() - 0.5) * 0.35;
                    double vy = mc.level.getRandom().nextDouble() * 0.3;
                    double vz = (mc.level.getRandom().nextDouble() - 0.5) * 0.35;
                    mc.level.addParticle(ParticleTypes.CRIT, hit.x, hit.y, hit.z, vx, vy, vz);
                }
            }
            case CHAIN_ARC -> {
                Entity primary = mc.level.getEntity(payload.targetId());
                Vec3 start = primary != null ? primary.getBoundingBox().getCenter()
                        : (caster != null ? wandTipWorldPos(mc, caster, 1.0F) : payload.targetPos());
                Vec3 end = payload.targetPos();
                long durationMs = beamDurationMs(BOLT_BEAM_DURATION_MS, ClientConfig.trailLingerScale());
                BEAMS.add(new BeamEffect(start, end, payload.color(), now, BEAM_TRAVEL_MS, durationMs, beamCoreMs(ClientConfig.trailLingerScale()), 0.050F, nextSeed(now), true));
                spawnImpactSparks(mc, end, payload.color(), 7);
            }
            case WEAK_HIT -> {
                Vec3 hit = payload.targetPos();
                spawnImpactSparks(mc, hit, 0xFFE66D, 14);
                for (int i = 0; i < 12; i++) {
                    double vx = (mc.level.getRandom().nextDouble() - 0.5) * 0.42;
                    double vy = mc.level.getRandom().nextDouble() * 0.34;
                    double vz = (mc.level.getRandom().nextDouble() - 0.5) * 0.42;
                    mc.level.addParticle(ParticleTypes.ENCHANTED_HIT, hit.x, hit.y, hit.z, vx, vy, vz);
                }
            }
            case RESIST_HIT -> {
                Vec3 hit = payload.targetPos();
                DustParticleOptions muted = new DustParticleOptions(0x525760, 0.75F);
                for (int i = 0; i < 8; i++) {
                    double ox = (mc.level.getRandom().nextDouble() - 0.5) * 0.35;
                    double oy = (mc.level.getRandom().nextDouble() - 0.5) * 0.25;
                    double oz = (mc.level.getRandom().nextDouble() - 0.5) * 0.35;
                    mc.level.addParticle(muted, hit.x + ox, hit.y + oy, hit.z + oz, 0.0, -0.02, 0.0);
                }
                for (int i = 0; i < 6; i++) {
                    double vx = (mc.level.getRandom().nextDouble() - 0.5) * 0.06;
                    double vz = (mc.level.getRandom().nextDouble() - 0.5) * 0.06;
                    mc.level.addParticle(ParticleTypes.SMOKE, hit.x, hit.y, hit.z, vx, -0.03, vz);
                }
            }
            case OMEN -> {
                Vec3 center = payload.targetPos();
                DustParticleOptions omenDust = new DustParticleOptions(payload.color(), 1.15F);
                for (int i = 0; i < 18; i++) {
                    double angle = (Math.PI * 2.0 * i) / 18.0;
                    double px = center.x + Math.cos(angle) * 0.9;
                    double pz = center.z + Math.sin(angle) * 0.9;
                    mc.level.addParticle(omenDust, px, center.y + 0.15, pz, 0.0, 0.06, 0.0);
                }
                for (int i = 0; i < 10; i++) {
                    double ox = (mc.level.getRandom().nextDouble() - 0.5) * 1.2;
                    double oz = (mc.level.getRandom().nextDouble() - 0.5) * 1.2;
                    mc.level.addParticle(ParticleTypes.WITCH, center.x + ox, center.y + 0.1, center.z + oz, 0.0, 0.08, 0.0);
                    mc.level.addParticle(ParticleTypes.PORTAL, center.x + ox, center.y + 0.4, center.z + oz, 0.0, 0.12, 0.0);
                }
            }
        }
    }

    /** Per-client-tick maintenance for projectile ribbon trails, stun pose locking, and wisps. */
    public static void tickClient(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        long now = Util.getMillis();

        for (BoltTrail trail : BOLT_TRAILS.values()) {
            trail.active = false;
        }
        double lingerScale = ClientConfig.trailLingerScale();
        long windowMs = projectileWindowMs(lingerScale);
        int maxSamples = projectileMaxSamples(lingerScale);
        long fadeoutMs = projectileFadeoutMs(lingerScale);
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof SpellBolt bolt) {
                BoltTrail trail = BOLT_TRAILS.get(bolt.getId());
                if (trail == null) {
                    trail = new BoltTrail(bolt.getId(), bolt.trailColor(), nextSeed(now + bolt.getId()), now);
                    if (bolt.getOwner() != null) {
                        trail.samples.addLast(new TrailSample(wandTipWorldPos(mc, bolt.getOwner(), 1.0F), now));
                    }
                    BOLT_TRAILS.put(bolt.getId(), trail);
                }
                trail.active = true;
                trail.lastSeenMillis = now;
                trail.samples.addLast(new TrailSample(bolt.position(), now));
                while (trail.samples.size() > maxSamples || (!trail.samples.isEmpty() && now - trail.samples.peekFirst().millis() > windowMs)) {
                    if (trail.samples.size() <= 2) {
                        break;
                    }
                    trail.samples.removeFirst();
                }
            }
        }
        BOLT_TRAILS.entrySet().removeIf(entry -> !entry.getValue().active && now - entry.getValue().lastSeenMillis > fadeoutMs);

        Iterator<Map.Entry<Integer, StunVisual>> stunIt = STUN_VISUALS.entrySet().iterator();
        while (stunIt.hasNext()) {
            Map.Entry<Integer, StunVisual> entry = stunIt.next();
            StunVisual stun = entry.getValue();
            Entity target = mc.level.getEntity(entry.getKey());
            if (target == null || !target.isAlive() || now > stun.expireMillis) {
                stunIt.remove();
                continue;
            }
            if (target instanceof Mob mob) {
                if (!stun.poseCaptured) {
                    stun.lockedYaw = mob.getYRot();
                    stun.lockedHeadYaw = mob.yHeadRot;
                    stun.lockedBodyYaw = mob.yBodyRot;
                    stun.poseCaptured = true;
                }
                mob.setYRot(stun.lockedYaw);
                mob.yRotO = stun.lockedYaw;
                mob.setYHeadRot(stun.lockedHeadYaw);
                mob.yHeadRotO = stun.lockedHeadYaw;
                mob.setYBodyRot(stun.lockedBodyYaw);
                mob.yBodyRotO = stun.lockedBodyYaw;
                mob.setXRot(STUNNED_HEAD_PITCH);
                mob.xRotO = STUNNED_HEAD_PITCH;
            }
        }

        if (ClientMagicState.isSpellActive(LUMOS_ID)) {
            WispVisual localWisp = WISP_VISUALS.get(mc.player.getId());
            if (localWisp == null) {
                Vec3 safe = findSafeWispTarget(mc, mc.player, 1.0F);
                WISP_VISUALS.put(mc.player.getId(), new WispVisual(mc.player.getId(), 0xFFF2AA, safe, now));
            } else {
                localWisp.lastHeartbeatMillis = now;
            }
        } else {
            WISP_VISUALS.remove(mc.player.getId());
        }

        Iterator<Map.Entry<Integer, WispVisual>> wispIt = WISP_VISUALS.entrySet().iterator();
        while (wispIt.hasNext()) {
            Map.Entry<Integer, WispVisual> entry = wispIt.next();
            WispVisual wisp = entry.getValue();
            Entity owner = mc.level.getEntity(entry.getKey());
            if (!(owner instanceof Player player) || !player.isAlive() || now - wisp.lastHeartbeatMillis > WISP_HEARTBEAT_TIMEOUT_MS) {
                wispIt.remove();
                continue;
            }
            Vec3 targetPos = findSafeWispTarget(mc, player, 1.0F);
            double distSqr = wisp.smoothPos.distanceToSqr(targetPos);
            double blend = distSqr > 9.0 ? 0.65 : 0.26;
            wisp.smoothPos = wisp.smoothPos.lerp(targetPos, blend);
            if ((mc.level.getGameTime() + player.getId()) % 5 == 0) {
                mc.level.addParticle(new DustParticleOptions(wisp.color, 0.35F),
                        wisp.smoothPos.x + (mc.level.getRandom().nextDouble() - 0.5) * 0.08,
                        wisp.smoothPos.y + (mc.level.getRandom().nextDouble() - 0.5) * 0.08,
                        wisp.smoothPos.z + (mc.level.getRandom().nextDouble() - 0.5) * 0.08,
                        0.0, 0.006, 0.0);
            }
        }
    }

    /**
     * Finds a collision-free air spot for the Lumos wisp near the player's head, automatically
     * dropping to shoulder height inside 2-block-high mine tunnels so it never clips into ceilings.
     */
    public static Vec3 findSafeWispTarget(Minecraft mc, Player player, float partialTick) {
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getViewVector(partialTick).normalize();
        float yawRad = (player.getViewYRot(partialTick) + 90.0F) * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));

        List<Vec3> candidates = List.of(
                eye.add(right.scale(0.42)).subtract(look.scale(0.10)).add(0.0, 0.54, 0.0),
                eye.subtract(right.scale(0.42)).subtract(look.scale(0.10)).add(0.0, 0.54, 0.0),
                eye.add(right.scale(0.42)).add(look.scale(0.06)).add(0.0, 0.08, 0.0),
                eye.subtract(right.scale(0.42)).add(look.scale(0.06)).add(0.0, 0.08, 0.0),
                eye.subtract(look.scale(0.44)).add(0.0, 0.06, 0.0),
                eye.add(right.scale(0.28)).add(look.scale(0.24)).add(0.0, -0.05, 0.0),
                eye.add(0.0, -0.06, 0.0));
        if (mc.level != null) {
            for (Vec3 candidate : candidates) {
                if (mc.level.noCollision(AABB.ofSize(candidate, 0.34, 0.34, 0.34))) {
                    return candidate;
                }
            }
        }
        return candidates.getLast();
    }

    private static void triggerFlick(PlayerMotion motion, int color, long now) {
        motion.kind = MotionKind.FLICK;
        motion.motionStartMillis = now;
        motion.comboIndex = (motion.comboIndex + 1) & 3;
        motion.color = color;
    }

    private static long nextSeed(long now) {
        return now ^ (++beamSequence * 0x9E3779B97F4A7C15L);
    }

    public static boolean isWardActive(int entityId) {
        PlayerMotion motion = MOTIONS.get(entityId);
        return motion != null && motion.channelingWard;
    }

    public static float deflectFlash(int entityId, long now) {
        PlayerMotion motion = MOTIONS.get(entityId);
        if (motion == null || motion.lastDeflectMillis == 0L) {
            return 0.0F;
        }
        long elapsed = now - motion.lastDeflectMillis;
        if (elapsed < 0 || elapsed >= DEFLECT_FLASH_MS) {
            return 0.0F;
        }
        return 1.0F - (float) elapsed / DEFLECT_FLASH_MS;
    }

    public static List<BeamEffect> activeBeams(long now) {
        Iterator<BeamEffect> iterator = BEAMS.iterator();
        while (iterator.hasNext()) {
            BeamEffect beam = iterator.next();
            if (now - beam.startMillis() >= beam.durationMillis()) {
                iterator.remove();
            }
        }
        return List.copyOf(BEAMS);
    }

    public static Map<Integer, PlayerMotion> snapshotMotions() {
        return Map.copyOf(MOTIONS);
    }

    public static List<BoltTrail> snapshotBoltTrails() {
        return List.copyOf(BOLT_TRAILS.values());
    }

    public static List<StunVisual> snapshotStuns() {
        return List.copyOf(STUN_VISUALS.values());
    }

    public static List<WispVisual> snapshotWisps() {
        return List.copyOf(WISP_VISUALS.values());
    }

    static long beamDurationMs(long baseDurationMs, double lingerScale) {
        return Math.max(BEAM_TRAVEL_MS + 1L, Math.round(baseDurationMs * lingerScale));
    }

    static long beamCoreMs(double lingerScale) {
        return Math.max(1L, Math.round(BEAM_CORE_MS * lingerScale));
    }

    static long boltBeamDurationMs(double lingerScale) {
        return beamDurationMs(BOLT_BEAM_DURATION_MS, lingerScale);
    }

    static long rayBeamDurationMs(double lingerScale) {
        return beamDurationMs(RAY_BEAM_DURATION_MS, lingerScale);
    }

    static long beamTravelMs() {
        return BEAM_TRAVEL_MS;
    }

    static long projectileWindowMs(double lingerScale) {
        return Math.max(50L, Math.round(PROJECTILE_TRAIL_WINDOW_MS * lingerScale));
    }

    static long projectileFadeoutMs(double lingerScale) {
        return Math.max(50L, Math.round(PROJECTILE_FADEOUT_MS * lingerScale));
    }

    static int projectileMaxSamples(double lingerScale) {
        return (int) Math.max(PROJECTILE_MAX_SAMPLES, Math.round(PROJECTILE_MAX_SAMPLES * lingerScale));
    }

    public static void reset() {
        MOTIONS.clear();
        BEAMS.clear();
        BOLT_TRAILS.clear();
        STUN_VISUALS.clear();
        WISP_VISUALS.clear();
    }

    /**
     * Smooth first-person wand motion replacing the vanilla downward melee chop.
     *
     * @return true when a custom wand pose was applied
     */
    public static boolean applyFirstPersonTransform(
            PoseStack poseStack,
            LocalPlayer player,
            HumanoidArm arm,
            ItemStack item,
            float partialTick,
            float equipProcess) {
        PlayerMotion motion = MOTIONS.get(player.getId());
        if (motion == null) {
            return false;
        }
        long now = Util.getMillis();
        int invert = arm == HumanoidArm.RIGHT ? 1 : -1;

        if (motion.channelingWard) {
            float deflect = deflectFlash(player.getId(), now);
            poseStack.translate(invert * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);
            poseStack.translate(invert * -0.22F, 0.16F + deflect * 0.04F, 0.05F - deflect * 0.06F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-18.0F - deflect * 10.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(invert * (42.0F + deflect * 8.0F)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(invert * 54.0F));
            return true;
        }

        if (motion.channelingLevitate) {
            float swirl = now * 0.0045F;
            poseStack.translate(invert * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);
            poseStack.translate(invert * (-0.08F + 0.025F * Mth.cos(swirl)), 0.12F + 0.025F * Mth.sin(swirl), -0.18F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-34.0F + 4.0F * Mth.cos(swirl)));
            poseStack.mulPose(Axis.YP.rotationDegrees(invert * (8.0F + 6.0F * Mth.sin(swirl))));
            poseStack.mulPose(Axis.ZP.rotationDegrees(invert * -8.0F));
            return true;
        }

        if (motion.kind == MotionKind.FLICK) {
            long elapsed = now - motion.motionStartMillis;
            if (elapsed >= 0 && elapsed < FLICK_DURATION_MS) {
                float t = (float) elapsed / FLICK_DURATION_MS;
                // Fast snap-out followed by smooth ease-back
                float snap = Mth.sin((float) Math.pow(t, 0.6) * Mth.PI);
                poseStack.translate(invert * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);
                switch (motion.comboIndex) {
                    case 0 -> {
                        poseStack.translate(invert * (0.10F * snap), 0.13F * snap, -0.18F * snap);
                        poseStack.mulPose(Axis.XP.rotationDegrees(-32.0F * snap));
                        poseStack.mulPose(Axis.YP.rotationDegrees(invert * -16.0F * snap));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(invert * -24.0F * snap));
                    }
                    case 1 -> {
                        poseStack.translate(invert * (-0.20F * snap), 0.06F * snap, -0.16F * snap);
                        poseStack.mulPose(Axis.XP.rotationDegrees(-26.0F * snap));
                        poseStack.mulPose(Axis.YP.rotationDegrees(invert * 26.0F * snap));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(invert * 26.0F * snap));
                    }
                    case 2 -> {
                        poseStack.translate(invert * (0.04F * snap), 0.20F * snap, -0.20F * snap);
                        poseStack.mulPose(Axis.XP.rotationDegrees(-40.0F * snap));
                        poseStack.mulPose(Axis.YP.rotationDegrees(invert * -6.0F * snap));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(invert * -12.0F * snap));
                    }
                    default -> {
                        poseStack.translate(invert * (-0.10F * snap), 0.09F * snap, -0.26F * snap);
                        poseStack.mulPose(Axis.XP.rotationDegrees(-46.0F * snap));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(invert * 10.0F * snap));
                    }
                }
                return true;
            }
            motion.kind = MotionKind.NONE;
        } else if (motion.kind == MotionKind.LIFT) {
            long elapsed = now - motion.motionStartMillis;
            if (elapsed >= 0 && elapsed < LIFT_DURATION_MS) {
                float t = (float) elapsed / LIFT_DURATION_MS;
                float arc = Mth.sin(t * Mth.PI);
                poseStack.translate(invert * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);
                poseStack.translate(invert * (-0.06F * arc), 0.20F * arc, -0.10F * arc);
                poseStack.mulPose(Axis.XP.rotationDegrees(-34.0F * arc));
                poseStack.mulPose(Axis.ZP.rotationDegrees(invert * 10.0F * arc));
                return true;
            }
            motion.kind = MotionKind.NONE;
        }
        return false;
    }

    /**
     * Third-person arm posing for casting, channeling, and Protego ward stance.
     * Pairs with the [-75, 0, 0] wand display transform so raising the arm aligns the wand
     * straight along the caster's aim direction.
     */
    public static void applyThirdPersonPose(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        ModelPart armPart = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float sign = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        PlayerMotion motion = state instanceof AvatarRenderState avatar ? MOTIONS.get(avatar.id) : null;
        long now = Util.getMillis();

        if (motion != null && motion.channelingWard) {
            float deflect = deflectFlash(state instanceof AvatarRenderState avatar ? avatar.id : -1, now);
            armPart.xRot = model.head.xRot - 1.02F - deflect * 0.14F;
            armPart.yRot = model.head.yRot + sign * (-0.48F - deflect * 0.10F);
            armPart.zRot = sign * 0.42F;
            return;
        }

        if (motion != null && motion.channelingLevitate) {
            float swirl = now * 0.0045F;
            armPart.xRot = model.head.xRot - 1.31F + 0.05F * Mth.sin(swirl);
            armPart.yRot = model.head.yRot - sign * 0.05F + 0.05F * Mth.cos(swirl);
            armPart.zRot = sign * -0.04F;
            return;
        }

        if (motion != null && motion.kind == MotionKind.FLICK) {
            long elapsed = now - motion.motionStartMillis;
            if (elapsed >= 0 && elapsed < FLICK_DURATION_MS) {
                float t = (float) elapsed / FLICK_DURATION_MS;
                float snap = Mth.sin((float) Math.pow(t, 0.6) * Mth.PI);
                float yawSide = (motion.comboIndex % 2 == 0 ? -0.14F : 0.16F) * snap;
                float rollSide = (motion.comboIndex % 2 == 0 ? -0.22F : 0.22F) * snap;
                armPart.xRot = model.head.xRot - 1.31F - 0.14F * snap;
                armPart.yRot = model.head.yRot + sign * yawSide;
                armPart.zRot = sign * rollSide;
                return;
            }
        } else if (motion != null && motion.kind == MotionKind.LIFT) {
            long elapsed = now - motion.motionStartMillis;
            if (elapsed >= 0 && elapsed < LIFT_DURATION_MS) {
                float arc = Mth.sin(((float) elapsed / LIFT_DURATION_MS) * Mth.PI);
                armPart.xRot = model.head.xRot - 1.36F - 0.34F * arc;
                armPart.yRot = model.head.yRot - sign * 0.06F;
                armPart.zRot = sign * 0.10F * arc;
                return;
            }
        }

        // Natural lowered ready stance with wand angled forward-downward
        armPart.xRot = armPart.xRot * 0.5F - 0.22F;
        armPart.yRot = 0.0F;
    }

    public static Vec3 wandTipWorldPos(Minecraft mc, Entity entity, float partialTick) {
        boolean firstPerson = entity == mc.player && mc.options.getCameraType().isFirstPerson();
        return WandTipOffsets.resolveWorldPos(entity, partialTick, firstPerson, true);
    }

    private static void spawnImpactSparks(Minecraft mc, Vec3 end, int color, int count) {
        if (mc.level == null) {
            return;
        }
        DustParticleOptions dust = new DustParticleOptions(color, 0.6F);
        for (int i = 0; i < count; i++) {
            double vx = (mc.level.getRandom().nextDouble() - 0.5) * 0.18;
            double vy = (mc.level.getRandom().nextDouble() - 0.5) * 0.18;
            double vz = (mc.level.getRandom().nextDouble() - 0.5) * 0.18;
            mc.level.addParticle(dust, end.x, end.y, end.z, vx, vy, vz);
        }
    }
}
