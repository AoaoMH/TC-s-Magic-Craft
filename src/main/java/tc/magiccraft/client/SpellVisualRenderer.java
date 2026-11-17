package tc.magiccraft.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import tc.magiccraft.TcMagic;

/**
 * Renders Hogwarts-Legacy-style meandering tapering spell trails, Wingardium Leviosa purple
 * telekinetic wraps, Stupefy dizziness halos, transparent Protego bubble wards, and Lumos wisps.
 */
public final class SpellVisualRenderer {
    private static final ContextKey<SpellRenderSnapshot> SNAPSHOT_KEY = new ContextKey<>(TcMagic.id("spell_visuals"));
    private static final int MEANDER_SEGMENTS = 16;

    public record LevitationWrapData(Vec3 center, float width, float height, int color) {
    }

    public record StunHaloData(Vec3 headPos, float radius, int color) {
    }

    public record WispData(Vec3 pos, int color, long seed) {
    }

    public record BoltTrailData(List<Vec3> points, int color, float fade, long seed) {
    }

    public record WardData(Vec3 center, float rx, float ry, float deflectFlash, int color, boolean firstPersonSelf) {
    }

    public record SpellRenderSnapshot(
            Vec3 cameraPos,
            long nowMillis,
            List<WandCastAnimator.BeamEffect> beams,
            List<BoltTrailData> boltTrails,
            List<LevitationWrapData> levitationWraps,
            List<StunHaloData> stunHalos,
            List<WispData> wisps,
            List<WardData> wards) {
    }

    @SubscribeEvent
    public void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = Util.getMillis();
        float partialTick = event.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 cameraPos = event.getCamera().position();
        boolean isFirstPerson = mc.options.getCameraType().isFirstPerson();

        List<WandCastAnimator.BeamEffect> beams = WandCastAnimator.activeBeams(now);
        List<BoltTrailData> boltTrails = new ArrayList<>();
        List<LevitationWrapData> levitationWraps = new ArrayList<>();
        List<StunHaloData> stunHalos = new ArrayList<>();
        List<WispData> wisps = new ArrayList<>();
        List<WardData> wards = new ArrayList<>();

        for (Map.Entry<Integer, WandCastAnimator.PlayerMotion> entry : WandCastAnimator.snapshotMotions().entrySet()) {
            Entity caster = mc.level.getEntity(entry.getKey());
            if (caster == null || !caster.isAlive()) {
                continue;
            }
            WandCastAnimator.PlayerMotion motion = entry.getValue();
            if (motion.channelingLevitate && motion.levitateTargetId >= 0) {
                Entity target = mc.level.getEntity(motion.levitateTargetId);
                if (target != null && target.isAlive()) {
                    Vec3 center = target.getPosition(partialTick).add(0.0, target.getBbHeight() * 0.52, 0.0);
                    levitationWraps.add(new LevitationWrapData(center, target.getBbWidth(), target.getBbHeight(), motion.color));
                }
            }
            if (motion.channelingWard) {
                Vec3 center = caster.getPosition(partialTick).add(0.0, caster.getBbHeight() * 0.52, 0.0);
                boolean selfFirstPerson = isFirstPerson && caster == mc.player;
                wards.add(new WardData(center, 1.24F, 1.32F, WandCastAnimator.deflectFlash(entry.getKey(), now), motion.color, selfFirstPerson));
            }
        }

        for (WandCastAnimator.BoltTrail trail : WandCastAnimator.snapshotBoltTrails()) {
            if (trail.samples.size() < 2) {
                continue;
            }
            List<Vec3> pts = new ArrayList<>(trail.samples.size() + 1);
            for (WandCastAnimator.TrailSample sample : trail.samples) {
                pts.add(sample.pos());
            }
            Entity bolt = mc.level.getEntity(trail.entityId);
            if (bolt != null && bolt.isAlive()) {
                pts.add(bolt.getPosition(partialTick));
            }
            float fade = trail.active
                    ? 1.0F
                    : Mth.clamp(1.0F - (float) (now - trail.lastSeenMillis) / 180.0F, 0.0F, 1.0F);
            if (fade > 0.02F) {
                boltTrails.add(new BoltTrailData(pts, trail.color, fade, trail.seed));
            }
        }

        for (WandCastAnimator.StunVisual stun : WandCastAnimator.snapshotStuns()) {
            Entity target = mc.level.getEntity(stun.entityId);
            if (target != null && target.isAlive()) {
                Vec3 headPos = target.getPosition(partialTick).add(0.0, target.getBbHeight() + 0.30, 0.0);
                float radius = Math.max(0.38F, target.getBbWidth() * 0.55F);
                stunHalos.add(new StunHaloData(headPos, radius, stun.color));
            }
        }

        for (WandCastAnimator.WispVisual wisp : WandCastAnimator.snapshotWisps()) {
            wisps.add(new WispData(wisp.smoothPos, wisp.color, wisp.playerId * 31L));
        }

        if (beams.isEmpty() && boltTrails.isEmpty() && levitationWraps.isEmpty() && stunHalos.isEmpty() && wisps.isEmpty() && wards.isEmpty()) {
            return;
        }
        event.getRenderState().setRenderData(SNAPSHOT_KEY, new SpellRenderSnapshot(cameraPos, now, beams, boltTrails, levitationWraps, stunHalos, wisps, wards));
    }

    @SubscribeEvent
    public void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        SpellRenderSnapshot snapshot = event.getLevelRenderState().getRenderData(SNAPSHOT_KEY);
        if (snapshot == null) {
            return;
        }
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.debugQuads(), (pose, buffer) -> {
            Matrix4f mat = pose.pose();
            Vec3 cam = snapshot.cameraPos();

            for (WandCastAnimator.BeamEffect beam : snapshot.beams()) {
                drawSweepingMissileBeam(mat, buffer, beam, cam, snapshot.nowMillis());
            }

            for (BoltTrailData trail : snapshot.boltTrails()) {
                drawBoltTrail(mat, buffer, trail, cam, snapshot.nowMillis());
            }

            for (LevitationWrapData wrap : snapshot.levitationWraps()) {
                drawLevitationWraps(mat, buffer, wrap, cam, snapshot.nowMillis());
            }

            for (StunHaloData halo : snapshot.stunHalos()) {
                drawStunHalo(mat, buffer, halo, cam, snapshot.nowMillis());
            }

            for (WispData wisp : snapshot.wisps()) {
                drawWisp(mat, buffer, wisp, cam, snapshot.nowMillis());
            }

            for (WardData ward : snapshot.wards()) {
                drawProtegoBubble(mat, buffer, ward, cam, snapshot.nowMillis());
            }
        });
    }

    /**
     * Draws an instantaneous cast as an ultra-fast streaking missile with a long, randomly
     * meandering, smoothly tapering ribbon trail that vanishes shortly after impact.
     */
    private static void drawSweepingMissileBeam(
            Matrix4f mat,
            VertexConsumer buffer,
            WandCastAnimator.BeamEffect beam,
            Vec3 cam,
            long nowMillis) {
        float age = Mth.clamp((float) (nowMillis - beam.startMillis()) / beam.durationMillis(), 0.0F, 1.0F);
        if (age >= 1.0F) {
            return;
        }
        Vec3 start = beam.start().subtract(cam);
        Vec3 end = beam.end().subtract(cam);
        Vec3 delta = end.subtract(start);
        double totalLen = delta.length();
        if (totalLen < 1.0E-4) {
            return;
        }
        Vec3 forward = delta.scale(1.0 / totalLen);
        Vec3 upRef = Math.abs(forward.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(upRef).normalize();
        Vec3 up = right.cross(forward).normalize();

        float headFrac = Mth.clamp(age / 0.26F, 0.02F, 1.0F);
        float tailFrac = Mth.clamp((age - 0.10F) / 0.90F, 0.0F, headFrac - 0.01F);
        float globalFade = 1.0F - age * age;
        double maxSway = Math.min(0.28, Math.max(0.09, totalLen * 0.022));

        Vec3[] points = new Vec3[MEANDER_SEGMENTS + 1];
        for (int i = 0; i <= MEANDER_SEGMENTS; i++) {
            double frac = Mth.lerp((double) i / MEANDER_SEGMENTS, tailFrac, headFrac);
            points[i] = meanderPoint(start, end, right, up, frac, maxSway, beam.seed(), nowMillis);
        }

        for (int i = 0; i < MEANDER_SEGMENTS; i++) {
            float t0 = (float) i / MEANDER_SEGMENTS;
            float t1 = (float) (i + 1) / MEANDER_SEGMENTS;
            float tMid = (t0 + t1) * 0.5F;
            float taper = tMid * tMid * 0.78F + 0.22F * tMid;
            float outerW = beam.baseWidth() * taper * (0.65F + 0.55F * globalFade);
            float innerW = outerW * 0.42F;

            int outerAlpha = (int) (195 * taper * globalFade);
            int innerAlpha = (int) (245 * taper * globalFade);
            int segColor = lerpColor(beam.color(), 0xFFFFFF, tMid * 0.42F);
            drawCrossedRibbon(mat, buffer, points[i], points[i + 1], outerW, withAlpha(segColor, outerAlpha));
            drawCrossedRibbon(mat, buffer, points[i], points[i + 1], innerW, withAlpha(0xFFFFFF, innerAlpha));
        }

        Vec3 headPos = points[MEANDER_SEGMENTS];
        if (age < 0.52F) {
            float orbFade = 1.0F - (age / 0.52F);
            float orbSize = beam.baseWidth() * (1.7F + 0.6F * orbFade);
            drawGlowingOctahedron(mat, buffer, headPos, orbSize, withAlpha(0xFFFFFF, (int) (235 * orbFade)));
            drawGlowingOctahedron(mat, buffer, headPos, orbSize * 1.75F, withAlpha(beam.color(), (int) (155 * orbFade)));
        }
        if (beam.impactBurst() && headFrac >= 0.96F && age < 0.65F) {
            float burst = 1.0F - Mth.clamp((age - 0.24F) / 0.41F, 0.0F, 1.0F);
            float ringR = 0.14F + (1.0F - burst) * 0.42F;
            drawTiltedRing(mat, buffer, end, ringR, 0.025F * burst, 10, 0.3F, 0.2F, withAlpha(beam.color(), (int) (160 * burst)));
        }
    }

    /** Renders a live SpellBolt projectile with a glowing head and a meandering, smoothly fading tail. */
    private static void drawBoltTrail(
            Matrix4f mat,
            VertexConsumer buffer,
            BoltTrailData trail,
            Vec3 cam,
            long nowMillis) {
        List<Vec3> raw = trail.points();
        int count = raw.size();
        if (count < 2) {
            return;
        }
        Vec3[] shifted = new Vec3[count];
        for (int i = 0; i < count; i++) {
            float frac = (float) i / (count - 1);
            Vec3 p = raw.get(i).subtract(cam);
            double sway = (1.0 - frac) * 0.14;
            double phase = trail.seed() * 0.001 + i * 1.73 + nowMillis * 0.012;
            Vec3 jitter = new Vec3(Math.sin(phase) * sway, Math.cos(phase * 1.37) * sway * 0.8, Math.sin(phase * 0.71 + 1.4) * sway);
            shifted[i] = p.add(jitter);
        }

        for (int i = 0; i < count - 1; i++) {
            float t = (float) (i + 1) / (count - 1);
            float taper = t * t * 0.82F + 0.18F * t;
            float outerW = 0.068F * taper;
            float innerW = outerW * 0.44F;
            int segColor = lerpColor(trail.color(), 0xFFFFFF, t * 0.45F);
            drawCrossedRibbon(mat, buffer, shifted[i], shifted[i + 1], outerW, withAlpha(segColor, (int) (205 * taper * trail.fade())));
            drawCrossedRibbon(mat, buffer, shifted[i], shifted[i + 1], innerW, withAlpha(0xFFFFFF, (int) (245 * taper * trail.fade())));
        }

        Vec3 head = shifted[count - 1];
        drawGlowingOctahedron(mat, buffer, head, 0.11F * trail.fade(), withAlpha(0xFFFFFF, (int) (240 * trail.fade())));
        drawGlowingOctahedron(mat, buffer, head, 0.19F * trail.fade(), withAlpha(trail.color(), (int) (170 * trail.fade())));
    }

    /** Renders three swirling purple arcane rings wrapping the levitated creature (no tether beam). */
    private static void drawLevitationWraps(
            Matrix4f mat,
            VertexConsumer buffer,
            LevitationWrapData wrap,
            Vec3 cam,
            long nowMillis) {
        Vec3 center = wrap.center().subtract(cam);
        float radius = Math.max(0.58F, wrap.width() * 0.85F);
        double spin = nowMillis * 0.0042;
        float bob = 0.07F * Mth.sin((float) (nowMillis * 0.006));

        drawTiltedRing(mat, buffer, center.add(0.0, bob, 0.0), radius, 0.032F, 14, (float) Math.sin(spin) * 0.42F, 0.45F, withAlpha(wrap.color(), 185));
        drawTiltedRing(mat, buffer, center.add(0.0, -wrap.height() * 0.12 - bob * 0.7, 0.0), radius * 0.90F, 0.025F, 14, -0.45F, (float) Math.cos(spin * 1.3) * 0.38F, withAlpha(0xF0D2FF, 165));
        drawTiltedRing(mat, buffer, center.add(0.0, wrap.height() * 0.16, 0.0), radius * 0.78F, 0.022F, 12, 0.25F, (float) spin, withAlpha(wrap.color(), 145));
    }

    /** Renders a spinning golden-violet stun halo with orbiting stars above a stunned entity's head. */
    private static void drawStunHalo(
            Matrix4f mat,
            VertexConsumer buffer,
            StunHaloData halo,
            Vec3 cam,
            long nowMillis) {
        Vec3 center = halo.headPos().subtract(cam);
        double spin = nowMillis * 0.0048;
        float bob = 0.04F * Mth.sin((float) (nowMillis * 0.005));
        Vec3 ringCenter = center.add(0.0, bob, 0.0);
        drawTiltedRing(mat, buffer, ringCenter, halo.radius(), 0.020F, 14, 0.14F * Mth.sin((float) spin), 0.14F * Mth.cos((float) spin), withAlpha(halo.color(), 135));

        for (int i = 0; i < 3; i++) {
            double angle = spin + i * (Math.PI * 2.0 / 3.0);
            Vec3 starPos = ringCenter.add(Math.cos(angle) * halo.radius(), 0.05 * Math.sin(angle * 2.0), Math.sin(angle) * halo.radius());
            drawGlowingOctahedron(mat, buffer, starPos, 0.068F, withAlpha(0xFFF6C2, 235));
            drawGlowingOctahedron(mat, buffer, starPos, 0.105F, withAlpha(halo.color(), 140));
        }
    }

    /** Renders the friendly Lumos wisp: glowing core, soft halo, gently flapping light wings, and motes. */
    private static void drawWisp(
            Matrix4f mat,
            VertexConsumer buffer,
            WispData wisp,
            Vec3 cam,
            long nowMillis) {
        float hover = 0.045F * Mth.sin((float) (nowMillis * 0.0045 + wisp.seed()));
        Vec3 center = wisp.pos().subtract(cam).add(0.0, hover, 0.0);
        double wingFlap = Math.sin(nowMillis * 0.015 + wisp.seed()) * 0.35;
        double yaw = nowMillis * 0.002 + wisp.seed();
        Vec3 side = new Vec3(Math.cos(yaw), 0.0, Math.sin(yaw));

        drawGlowingOctahedron(mat, buffer, center, 0.065F, withAlpha(0xFFFFFF, 240));
        drawGlowingOctahedron(mat, buffer, center, 0.125F, withAlpha(wisp.color(), 110));

        for (int dir : new int[]{-1, 1}) {
            Vec3 base = center.add(side.scale(dir * 0.06));
            Vec3 tip = base.add(side.scale(dir * 0.18)).add(0.0, 0.11 + wingFlap * 0.09, 0.0);
            Vec3 lower = base.add(side.scale(dir * 0.12)).add(0.0, -0.05 + wingFlap * 0.05, 0.0);
            Vec3 back = base.add(0.0, 0.04, 0.0);
            emitQuad(mat, buffer, base, back, tip, lower, withAlpha(lerpColor(wisp.color(), 0xB8ECFF, 0.45F), 115));
        }

        for (int i = 0; i < 2; i++) {
            double angle = nowMillis * 0.006 + i * Math.PI + wisp.seed();
            Vec3 mote = center.add(Math.cos(angle) * 0.19, Math.sin(angle * 1.5) * 0.06, Math.sin(angle) * 0.19);
            drawGlowingOctahedron(mat, buffer, mote, 0.028F, withAlpha(0xFFF9D6, 210));
        }
    }

    /** Renders Protego as an enveloping light-blue bubble shield with ultra-high transparency. */
    private static void drawProtegoBubble(
            Matrix4f mat,
            VertexConsumer buffer,
            WardData ward,
            Vec3 cam,
            long nowMillis) {
        Vec3 center = ward.center().subtract(cam);
        int lonSteps = 20;
        int latSteps = 12;
        float pulse = 0.88F + 0.12F * Mth.sin(nowMillis * 0.006F);
        int baseColor = ward.deflectFlash() > 0.05F
                ? lerpColor(ward.color(), 0xE6FAFF, ward.deflectFlash())
                : lerpColor(ward.color(), 0xB8EEFF, 0.35F);

        float baseAlpha = ward.firstPersonSelf() ? 8.0F : 20.0F;
        float bandBoost = ward.firstPersonSelf() ? 7.0F : 16.0F;
        float flashBoost = ward.firstPersonSelf() ? 26.0F : 52.0F;

        for (int lat = 0; lat < latSteps; lat++) {
            double p0 = Mth.lerp((double) lat / latSteps, -Math.PI * 0.5, Math.PI * 0.5);
            double p1 = Mth.lerp((double) (lat + 1) / latSteps, -Math.PI * 0.5, Math.PI * 0.5);
            float equatorGlow = (float) Math.pow(Math.cos((p0 + p1) * 0.5), 2.0);
            for (int lon = 0; lon < lonSteps; lon++) {
                double a0 = Mth.lerp((double) lon / lonSteps, 0.0, Math.PI * 2.0);
                double a1 = Mth.lerp((double) (lon + 1) / lonSteps, 0.0, Math.PI * 2.0);
                float ripple = 0.5F + 0.5F * Mth.sin((float) (a0 * 3.0 + p0 * 4.0 - nowMillis * 0.005));
                int alpha = Math.round((baseAlpha + bandBoost * ripple * (0.4F + 0.6F * equatorGlow) + flashBoost * ward.deflectFlash()) * pulse);
                int cellColor = withAlpha(baseColor, alpha);

                Vec3 v00 = ellipsoidPoint(center, ward.rx(), ward.ry(), a0, p0);
                Vec3 v10 = ellipsoidPoint(center, ward.rx(), ward.ry(), a1, p0);
                Vec3 v11 = ellipsoidPoint(center, ward.rx(), ward.ry(), a1, p1);
                Vec3 v01 = ellipsoidPoint(center, ward.rx(), ward.ry(), a0, p1);
                emitQuad(mat, buffer, v00, v10, v11, v01, cellColor);
            }
        }
    }

    private static Vec3 meanderPoint(
            Vec3 start,
            Vec3 end,
            Vec3 right,
            Vec3 up,
            double frac,
            double maxSway,
            long seed,
            long nowMillis) {
        Vec3 base = start.lerp(end, frac);
        double envelope = Math.sin(frac * Math.PI);
        double s1 = ((seed & 0xFFFFL) / 65535.0) * Math.PI * 2.0;
        double s2 = (((seed >> 16) & 0xFFFFL) / 65535.0) * Math.PI * 2.0;
        double timeShift = nowMillis * 0.015;
        double ox = (Math.sin(frac * 11.0 + s1 + timeShift) * 0.65 + Math.cos(frac * 23.0 + s2) * 0.35) * maxSway * envelope;
        double oy = (Math.cos(frac * 13.0 + s2 - timeShift * 0.8) * 0.65 + Math.sin(frac * 19.0 + s1) * 0.35) * maxSway * envelope;
        return base.add(right.scale(ox)).add(up.scale(oy));
    }

    private static void drawCrossedRibbon(Matrix4f mat, VertexConsumer buffer, Vec3 start, Vec3 end, float halfWidth, int argb) {
        if (halfWidth < 0.002F) {
            return;
        }
        Vec3 dir = end.subtract(start);
        double len = dir.length();
        if (len < 1.0E-4) {
            return;
        }
        Vec3 forward = dir.scale(1.0 / len);
        Vec3 upRef = Math.abs(forward.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 sideA = forward.cross(upRef).normalize().scale(halfWidth);
        Vec3 sideB = forward.cross(sideA).normalize().scale(halfWidth);

        emitQuad(mat, buffer, start.subtract(sideA), end.subtract(sideA), end.add(sideA), start.add(sideA), argb);
        emitQuad(mat, buffer, start.subtract(sideB), end.subtract(sideB), end.add(sideB), start.add(sideB), argb);
    }

    private static void drawTiltedRing(
            Matrix4f mat,
            VertexConsumer buffer,
            Vec3 center,
            float radius,
            float ribbonWidth,
            int segments,
            float tiltX,
            float tiltZ,
            int argb) {
        Vec3 prev = null;
        for (int i = 0; i <= segments; i++) {
            double a = (i * Math.PI * 2.0) / segments;
            double px = Math.cos(a) * radius;
            double pz = Math.sin(a) * radius;
            double py = px * Math.sin(tiltX) + pz * Math.sin(tiltZ);
            Vec3 next = center.add(px, py, pz);
            if (prev != null) {
                drawCrossedRibbon(mat, buffer, prev, next, ribbonWidth, argb);
            }
            prev = next;
        }
    }

    private static void drawGlowingOctahedron(Matrix4f mat, VertexConsumer buffer, Vec3 center, float r, int argb) {
        Vec3 top = center.add(0, r, 0);
        Vec3 bottom = center.add(0, -r, 0);
        Vec3 north = center.add(0, 0, -r);
        Vec3 south = center.add(0, 0, r);
        Vec3 east = center.add(r, 0, 0);
        Vec3 west = center.add(-r, 0, 0);
        emitQuad(mat, buffer, top, north, east, top, argb);
        emitQuad(mat, buffer, top, east, south, top, argb);
        emitQuad(mat, buffer, top, south, west, top, argb);
        emitQuad(mat, buffer, top, west, north, top, argb);
        emitQuad(mat, buffer, bottom, east, north, bottom, argb);
        emitQuad(mat, buffer, bottom, south, east, bottom, argb);
        emitQuad(mat, buffer, bottom, west, south, bottom, argb);
        emitQuad(mat, buffer, bottom, north, west, bottom, argb);
    }

    private static Vec3 ellipsoidPoint(Vec3 center, float rx, float ry, double lon, double lat) {
        return center.add(rx * Math.cos(lat) * Math.cos(lon), ry * Math.sin(lat), rx * Math.cos(lat) * Math.sin(lon));
    }

    private static void emitQuad(Matrix4f mat, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb) {
        buffer.addVertex(mat, (float) a.x, (float) a.y, (float) a.z).setColor(argb);
        buffer.addVertex(mat, (float) b.x, (float) b.y, (float) b.z).setColor(argb);
        buffer.addVertex(mat, (float) c.x, (float) c.y, (float) c.z).setColor(argb);
        buffer.addVertex(mat, (float) d.x, (float) d.y, (float) d.z).setColor(argb);
    }

    private static int withAlpha(int rgb, int alpha) {
        return ((Mth.clamp(alpha, 0, 255) & 0xFF) << 24) | (rgb & 0x00FFFFFF);
    }

    private static int lerpColor(int a, int b, float t) {
        int r = (int) Mth.lerp(t, (a >> 16) & 0xFF, (b >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (a >> 8) & 0xFF, (b >> 8) & 0xFF);
        int bl = (int) Mth.lerp(t, a & 0xFF, b & 0xFF);
        return (r << 16) | (g << 8) | bl;
    }
}
