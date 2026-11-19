package tc.magiccraft.content.wizarding.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEntities;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.entity.MagicDecoy;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Apparate: teleports the caster along their line of sight up to range without clipping into walls. */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class ApparateSpell implements SelfSpell {
    public static final Identifier PERK_PHASE_WALL = TcMagic.id("apparate/phase_wall");
    public static final Identifier PERK_AFTERIMAGE = TcMagic.id("apparate/afterimage");
    public static final Identifier PERK_AMBUSH = TcMagic.id("apparate/ambush");
    public static final Identifier PERK_VANISH = TcMagic.id("apparate/vanish");
    public static final Identifier PERK_SAFE_BLINK = TcMagic.id("apparate/safe_blink");
    public static final Identifier PERK_SIDE_ALONG = TcMagic.id("apparate/side_along");
    public static final Identifier PERK_SNAP_BACK = TcMagic.id("apparate/snap_back");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_PHASE_WALL,
            PERK_AFTERIMAGE,
            PERK_AMBUSH,
            PERK_VANISH,
            PERK_SAFE_BLINK,
            PERK_SIDE_ALONG,
            PERK_SNAP_BACK);

    private static final Identifier MARK_AMBUSH = TcMagic.id("apparate_ambush");
    private static final double MAX_PHASE_WALL_THICKNESS = 3.0;
    private static final int AFTERIMAGE_TICKS = 80;
    private static final double AFTERIMAGE_AGGRO_RADIUS = 16.0;
    private static final int AMBUSH_TICKS = 60;
    private static final double AMBUSH_MULTIPLIER = 1.5;
    private static final int VANISH_TICKS = 60;
    private static final double VANISH_DEAGGRO_RADIUS = 24.0;
    private static final double SIDE_ALONG_RADIUS = 3.0;
    private static final int SNAP_BACK_WINDOW_TICKS = 120;

    private static final Map<UUID, SnapBackAnchor> SNAP_BACK_ANCHORS = new ConcurrentHashMap<>();
    private static final Map<UUID, DecoyLink> DECOY_LINKS = new ConcurrentHashMap<>();

    static {
        SpellMarks.registerOutgoingDamageHandler(MARK_AMBUSH, (event, entry) -> {
            if (MagicDamageTypes.isSpellDamage(event.getSource()) && event.getSource().getEntity() != null) {
                event.setAmount((float) (event.getAmount() * entry.value()));
                SpellMarks.clear(event.getSource().getEntity(), MARK_AMBUSH);
            }
        });
    }

    private record SnapBackAnchor(ResourceKey<Level> dimension, Vec3 origin, long expiresAtTick) {
    }

    private record DecoyLink(UUID decoyUuid, ResourceKey<Level> dimension, long expiresAtTick) {
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(12.0)
                .range(12.0)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.MOBILITY);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x8C5EFF;
    }

    @Override
    public boolean canRecastWhileOnCooldown(ServerPlayer player) {
        SnapBackAnchor anchor = SNAP_BACK_ANCHORS.get(player.getUUID());
        return anchor != null
                && anchor.dimension().equals(player.level().dimension())
                && player.level().getGameTime() <= anchor.expiresAtTick();
    }

    @Override
    public boolean apply(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        long now = level.getGameTime();

        if (context.has(PERK_SNAP_BACK)) {
            SnapBackAnchor anchor = SNAP_BACK_ANCHORS.get(caster.getUUID());
            if (anchor != null && anchor.dimension().equals(level.dimension()) && now <= anchor.expiresAtTick()) {
                SNAP_BACK_ANCHORS.remove(caster.getUUID());
                teleport(caster, level, anchor.origin());
                SpellCasting.refundCurrentCastCooldown(1.0);
                emitBlinkEffects(level, caster, anchor.origin());
                return true;
            }
        }

        Optional<Vec3> destination = findDestination(level, caster, context.values().range(), context.has(PERK_PHASE_WALL));
        if (destination.isEmpty()) {
            return false;
        }

        Vec3 origin = caster.position();
        Vec3 dest = destination.get();

        List<LivingEntity> companions = List.of();
        if (context.has(PERK_SIDE_ALONG)) {
            companions = collectCompanions(level, caster);
        }
        if (context.has(PERK_AFTERIMAGE)) {
            spawnAfterimage(level, caster, origin, now);
        }

        teleport(caster, level, dest);
        for (LivingEntity companion : companions) {
            teleport(companion, level, dest);
        }

        if (context.has(PERK_SAFE_BLINK)) {
            caster.resetFallDistance();
            caster.clearFire();
        }
        if (context.has(PERK_AMBUSH)) {
            SpellMarks.apply(caster, MARK_AMBUSH, AMBUSH_TICKS, AMBUSH_MULTIPLIER, caster);
        }
        if (context.has(PERK_VANISH)) {
            caster.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, VANISH_TICKS, 0, false, false), caster);
            clearMobTargets(level, caster, origin);
            clearMobTargets(level, caster, dest);
        }
        if (context.has(PERK_SNAP_BACK)) {
            SNAP_BACK_ANCHORS.put(caster.getUUID(), new SnapBackAnchor(level.dimension(), origin, now + SNAP_BACK_WINDOW_TICKS));
        }

        emitBlinkEffects(level, caster, origin);
        emitBlinkEffects(level, caster, dest);
        return true;
    }

    private static Optional<Vec3> findDestination(ServerLevel level, ServerPlayer caster, double range, boolean phaseWalls) {
        if (range <= 0.4) {
            return Optional.empty();
        }
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        double maxReach = computeMaxReach(level, caster, eye, look, range, phaseWalls);
        if (maxReach < 0.5) {
            return Optional.empty();
        }
        EntityDimensions dims = caster.getDimensions(Pose.STANDING);
        double eyeHeight = caster.getEyeHeight();
        for (double dist = maxReach; dist >= 0.5; dist -= 0.25) {
            Vec3 rayPoint = eye.add(look.scale(dist));
            Vec3 eyeAlignedFeet = new Vec3(rayPoint.x, rayPoint.y - eyeHeight, rayPoint.z);
            if (isValidStandingSpot(level, caster, dims, eyeAlignedFeet)) {
                return Optional.of(eyeAlignedFeet);
            }
            Vec3 surfaceFeet = new Vec3(rayPoint.x, rayPoint.y + 0.01, rayPoint.z);
            if (isValidStandingSpot(level, caster, dims, surfaceFeet)) {
                return Optional.of(surfaceFeet);
            }
        }
        return Optional.empty();
    }

    private static double computeMaxReach(
            ServerLevel level,
            ServerPlayer caster,
            Vec3 eye,
            Vec3 look,
            double range,
            boolean phaseWalls) {
        if (!phaseWalls) {
            BlockHitResult hit = level.clip(new ClipContext(
                    eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().distanceTo(eye) : range;
        }
        double step = 0.25;
        double solidSpan = 0.0;
        double wallEntryDist = range;
        boolean insideSolid = false;
        for (double d = step; d <= range + 1.0E-4; d += step) {
            double clamped = Math.min(d, range);
            Vec3 sample = eye.add(look.scale(clamped));
            if (isPointInsideSolidBlock(level, sample)) {
                if (!insideSolid) {
                    insideSolid = true;
                    wallEntryDist = Math.max(0.0, clamped - step);
                }
                solidSpan += step;
                if (solidSpan > MAX_PHASE_WALL_THICKNESS) {
                    return wallEntryDist;
                }
            } else {
                insideSolid = false;
                solidSpan = 0.0;
            }
        }
        return range;
    }

    private static boolean isPointInsideSolidBlock(ServerLevel level, Vec3 point) {
        BlockPos pos = BlockPos.containing(point);
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return false;
        }
        Vec3 local = point.subtract(pos.getX(), pos.getY(), pos.getZ());
        return shape.bounds().contains(local);
    }

    private static boolean isValidStandingSpot(ServerLevel level, ServerPlayer caster, EntityDimensions dims, Vec3 feet) {
        if (feet.distanceToSqr(caster.position()) < 0.25) {
            return false;
        }
        AABB box = dims.makeBoundingBox(feet);
        if (!level.noCollision(caster, box)) {
            return false;
        }
        return !level.getFluidState(BlockPos.containing(feet)).is(FluidTags.LAVA);
    }

    private static void teleport(LivingEntity entity, ServerLevel level, Vec3 dest) {
        entity.teleportTo(level, dest.x, dest.y, dest.z, Set.of(), entity.getYRot(), entity.getXRot(), false);
    }

    private static List<LivingEntity> collectCompanions(ServerLevel level, ServerPlayer caster) {
        List<LivingEntity> result = new ArrayList<>();
        double radiusSqr = SIDE_ALONG_RADIUS * SIDE_ALONG_RADIUS;
        for (LivingEntity candidate : level.getEntitiesOfClass(
                LivingEntity.class,
                caster.getBoundingBox().inflate(SIDE_ALONG_RADIUS),
                entity -> entity != caster && entity.isAlive()
                        && entity.distanceToSqr(caster) <= radiusSqr
                        && (entity instanceof Player
                                || (entity instanceof TamableAnimal tame && tame.isTame())
                                || (entity instanceof AbstractHorse horse && horse.isTamed())))) {
            result.add(candidate);
        }
        return result;
    }

    private static void spawnAfterimage(ServerLevel level, ServerPlayer caster, Vec3 origin, long now) {
        MagicDecoy decoy = new MagicDecoy(MagicEntities.MAGIC_DECOY.get(), level);
        decoy.snapTo(origin.x, origin.y, origin.z, caster.getYRot(), 0.0F);
        decoy.setLifeTicks(AFTERIMAGE_TICKS);
        level.addFreshEntity(decoy);
        DECOY_LINKS.put(caster.getUUID(), new DecoyLink(decoy.getUUID(), level.dimension(), now + AFTERIMAGE_TICKS));
        double radiusSqr = AFTERIMAGE_AGGRO_RADIUS * AFTERIMAGE_AGGRO_RADIUS;
        for (Mob mob : level.getEntitiesOfClass(
                Mob.class,
                new AABB(origin, origin).inflate(AFTERIMAGE_AGGRO_RADIUS),
                candidate -> candidate instanceof Enemy && candidate.isAlive()
                        && candidate.distanceToSqr(origin) <= radiusSqr)) {
            mob.setTarget(decoy);
        }
    }

    private static void clearMobTargets(ServerLevel level, ServerPlayer caster, Vec3 center) {
        double radiusSqr = VANISH_DEAGGRO_RADIUS * VANISH_DEAGGRO_RADIUS;
        for (Mob mob : level.getEntitiesOfClass(
                Mob.class,
                new AABB(center, center).inflate(VANISH_DEAGGRO_RADIUS),
                candidate -> candidate.isAlive() && candidate.distanceToSqr(center) <= radiusSqr)) {
            if (mob.getTarget() == caster) {
                mob.setTarget(null);
            }
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }

    private static void emitBlinkEffects(ServerLevel level, ServerPlayer caster, Vec3 pos) {
        level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y + 0.9, pos.z, 18, 0.35, 0.5, 0.35, 0.15);
        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, pos, 0x8C5EFF);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.75F, 1.15F);
    }

    @SubscribeEvent
    static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewAboutToBeSetTarget() instanceof ServerPlayer player)
                || !(event.getEntity() instanceof Mob mob)
                || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        DecoyLink link = DECOY_LINKS.get(player.getUUID());
        if (link == null) {
            return;
        }
        if (!link.dimension().equals(level.dimension()) || level.getGameTime() > link.expiresAtTick()) {
            DECOY_LINKS.remove(player.getUUID());
            return;
        }
        if (level.getEntity(link.decoyUuid()) instanceof MagicDecoy decoy && decoy.isAlive()
                && mob.distanceToSqr(decoy) <= AFTERIMAGE_AGGRO_RADIUS * AFTERIMAGE_AGGRO_RADIUS) {
            event.setNewAboutToBeSetTarget(decoy);
        }
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        SNAP_BACK_ANCHORS.remove(id);
        DECOY_LINKS.remove(id);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SNAP_BACK_ANCHORS.clear();
        DECOY_LINKS.clear();
    }
}
