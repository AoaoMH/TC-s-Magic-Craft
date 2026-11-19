package tc.magiccraft.content.wizarding.spell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.RayTargeting;
import tc.magiccraft.core.cast.ServerTickTasks;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Accio: pulls targeted creatures to 3 blocks ahead, or pulls items and XP orbs along sight. */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class AccioSpell implements RaySpell {
    public static final Identifier PERK_ENTANGLE = TcMagic.id("accio/entangle");
    public static final Identifier PERK_SCAVENGER = TcMagic.id("accio/scavenger");
    public static final Identifier PERK_RADIAL_PULL = TcMagic.id("accio/radial_pull");
    public static final Identifier PERK_PHASE_PULL = TcMagic.id("accio/phase_pull");
    public static final Identifier PERK_SWIFT_PULL = TcMagic.id("accio/swift_pull");
    public static final Identifier PERK_MAGNETIC_FIELD = TcMagic.id("accio/magnetic_field");
    public static final Identifier PERK_BOOMERANG_TOSS = TcMagic.id("accio/boomerang_toss");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_ENTANGLE, PERK_SCAVENGER, PERK_RADIAL_PULL, PERK_PHASE_PULL,
            PERK_SWIFT_PULL, PERK_MAGNETIC_FIELD, PERK_BOOMERANG_TOSS);

    /** How an item entity moves each tick: gravity first, then the move, then drag. */
    static final double ITEM_GRAVITY = RayTargeting.ITEM_GRAVITY;
    static final double ITEM_DRAG = RayTargeting.AIR_DRAG;
    private static final double BLOCKS_PER_TICK = 1.2;
    private static final int MIN_FLIGHT_TICKS = 5;
    private static final int MAX_FLIGHT_TICKS = 12;
    private static final double ARRIVAL_HEIGHT = 0.5;
    private static final double YANK_AIM_RADIUS = 0.75;
    private static final double LIVING_STOP_DISTANCE = 3.25;
    private static final double LIVING_TARGET_DISTANCE = 3.0;
    private static final int LIVING_PULL_MAX_TICKS = 20;
    private static final int ENTANGLE_TICKS = 30;
    private static final double MAGNETIC_FIELD_RADIUS = 6.0;
    private static final int MAGNETIC_FIELD_DURATION_TICKS = 300;
    private static final int MAGNETIC_PULSE_INTERVAL_TICKS = 4;
    private static final double BOOMERANG_DAMAGE = 3.0;
    private static final int BOOMERANG_TICKS = 15;

    private static final Map<UUID, MagneticField> MAGNETIC_FIELDS = new ConcurrentHashMap<>();
    private static final Map<Integer, BoomerangItem> BOOMERANG_ITEMS = new HashMap<>();

    private record MagneticField(CastContext context, long expiresAtTick) {
    }

    private record BoomerangItem(ServerLevel level, UUID casterId, double scaledDamage, long expiresAtTick, Set<Integer> hitEnemyIds) {
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(4.0)
                .range(16.0)
                .radius(3.0)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.UTILITY, SpellTags.CONTROL);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x6FE0A0;
    }

    @Override
    public boolean ignoreWalls(CastContext context) {
        return context.has(PERK_PHASE_PULL);
    }

    @Override
    public boolean canTarget(Entity entity) {
        return entity instanceof ItemEntity || entity instanceof ExperienceOrb;
    }

    @Override
    public boolean canTarget(CastContext context, Entity entity) {
        return entity instanceof ItemEntity
                || entity instanceof ExperienceOrb
                || entity instanceof LivingEntity;
    }

    @Override
    public List<Entity> findTargets(CastContext context, double range, double radius) {
        ServerPlayer caster = context.caster();
        if (context.has(PERK_MAGNETIC_FIELD)) {
            MAGNETIC_FIELDS.put(caster.getUUID(), new MagneticField(
                    context, context.level().getGameTime() + MAGNETIC_FIELD_DURATION_TICKS));
        }
        boolean requireSight = !ignoreWalls(context);
        Entity yanked = requireSight
                ? RayHitscan.trace(caster, range, YANK_AIM_RADIUS, e -> e instanceof LivingEntity).hitEntity()
                : RayTargeting.find(caster, range, YANK_AIM_RADIUS, false, e -> e instanceof LivingEntity)
                        .stream().findFirst().orElse(null);
        if (yanked != null) {
            return List.of(yanked);
        }

        List<Entity> results = new ArrayList<>();
        if (context.has(PERK_RADIAL_PULL)) {
            double sphereRadius = range * 0.5;
            double sphereSqr = sphereRadius * sphereRadius;
            Vec3 center = caster.getBoundingBox().getCenter();
            Vec3 eye = caster.getEyePosition();
            for (Entity candidate : context.level().getEntities(caster, caster.getBoundingBox().inflate(sphereRadius),
                    e -> e.isAlive() && (e instanceof ItemEntity || e instanceof ExperienceOrb))) {
                if (candidate.getBoundingBox().getCenter().distanceToSqr(center) <= sphereSqr
                        && (!requireSight || isVisible(caster, eye, candidate.getBoundingBox().getCenter()))) {
                    results.add(candidate);
                }
            }
        } else {
            results.addAll(RayTargeting.find(
                    caster,
                    range,
                    radius,
                    requireSight,
                    e -> e instanceof ItemEntity || e instanceof ExperienceOrb));
        }
        return results;
    }

    @Override
    public boolean tryApply(CastContext context, Entity target) {
        return applySingle(context, target, true);
    }

    private boolean applySingle(CastContext context, Entity target, boolean playSound) {
        ServerPlayer caster = context.caster();
        if (target instanceof LivingEntity living) {
            if (!context.canControl(living)) {
                return false;
            }
            pullLivingToFront(context, living);
            if (playSound) {
                context.level().playSound(null, living.getX(), living.getY(), living.getZ(),
                        SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.5F, 1.5F);
            }
            return true;
        }
        double speedScale = context.has(PERK_SWIFT_PULL) ? 1.5 : 1.0;
        double pullSpeed = BLOCKS_PER_TICK * speedScale;
        int minTicks = context.has(PERK_SWIFT_PULL) ? 3 : MIN_FLIGHT_TICKS;
        Vec3 destination = caster.position().add(0.0, ARRIVAL_HEIGHT, 0.0);

        if (target instanceof ExperienceOrb orb) {
            if (context.has(PERK_SCAVENGER)) {
                int savedDelay = caster.takeXpDelay;
                try {
                    while (!orb.isRemoved()) {
                        caster.takeXpDelay = 0;
                        orb.playerTouch(caster);
                        if (caster.takeXpDelay == 0) {
                            break;
                        }
                    }
                } finally {
                    caster.takeXpDelay = savedDelay;
                }
                return orb.isRemoved();
            }
            RayTargeting.pullToward(orb, destination, pullSpeed, minTicks, MAX_FLIGHT_TICKS,
                    RayTargeting.ORB_GRAVITY, ITEM_DRAG);
            return true;
        }
        if (!(target instanceof ItemEntity item)) {
            return false;
        }
        if (context.has(PERK_SCAVENGER)) {
            boolean hasBoomerang = context.has(PERK_BOOMERANG_TOSS);
            Vec3 startPos = item.getBoundingBox().getCenter();
            caster.getInventory().add(item.getItem());
            if (hasBoomerang) {
                sweepBoomerangSegment(context, item, startPos, caster.getBoundingBox().getCenter());
            }
            if (item.getItem().isEmpty()) {
                item.discard();
                if (playSound) {
                    context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                            SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.4F, 1.7F);
                }
                return true;
            }
        }
        RayTargeting.pullToward(item, destination, pullSpeed, minTicks, MAX_FLIGHT_TICKS,
                ITEM_GRAVITY, ITEM_DRAG);
        item.setNoPickUpDelay();
        // Items report their motion to clients only once a second unless told to do so now.
        item.hurtMarked = true;
        if (context.has(PERK_BOOMERANG_TOSS)) {
            BOOMERANG_ITEMS.put(item.getId(), new BoomerangItem(
                    context.level(),
                    caster.getUUID(),
                    context.scaleDamage(BOOMERANG_DAMAGE),
                    context.level().getGameTime() + BOOMERANG_TICKS,
                    new HashSet<>()));
        }
        if (playSound) {
            context.level().playSound(null, item.getX(), item.getY(), item.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.5F, 1.5F);
        }
        context.level().sendParticles(ParticleTypes.ENCHANT, item.getX(), item.getY() + 0.25, item.getZ(), 6, 0.1, 0.1, 0.1, 0.05);
        return true;
    }

    private static void pullLivingToFront(CastContext context, LivingEntity living) {
        ServerPlayer caster = context.caster();
        if (!stepLivingPull(context, living, caster)) {
            applyEntangleIfEnabled(context, living);
            return;
        }
        int[] ticks = {0};
        ServerTickTasks.repeat(context.level(), 1, 1, LIVING_PULL_MAX_TICKS, () -> {
            ticks[0]++;
            if (!stepLivingPull(context, living, caster)) {
                applyEntangleIfEnabled(context, living);
                return false;
            }
            if (ticks[0] >= LIVING_PULL_MAX_TICKS) {
                applyEntangleIfEnabled(context, living);
                return false;
            }
            return true;
        });
    }

    private static boolean stepLivingPull(CastContext context, LivingEntity living, ServerPlayer caster) {
        if (!living.isAlive() || living.isRemoved() || caster.isRemoved() || !context.canControl(living)) {
            return false;
        }
        Vec3 fromCaster = living.position().subtract(caster.position());
        Vec3 horiz = new Vec3(fromCaster.x, 0.0, fromCaster.z);
        double horizDist = horiz.length();
        if (horizDist <= LIVING_STOP_DISTANCE) {
            living.setDeltaMovement(0.0, Math.min(0.0, living.getDeltaMovement().y), 0.0);
            living.hurtMarked = true;
            return false;
        }
        Vec3 targetPos = caster.position().add(horiz.scale(LIVING_TARGET_DISTANCE / horizDist));
        Vec3 toTarget = targetPos.subtract(living.position());
        double dist = toTarget.length();
        if (dist <= 0.35) {
            living.setDeltaMovement(0.0, Math.min(0.0, living.getDeltaMovement().y), 0.0);
            living.hurtMarked = true;
            return false;
        }
        double speed = Math.min(1.4, Math.max(0.75, dist * 0.35));
        Vec3 dir = toTarget.scale(1.0 / dist);
        double vy = living.isNoGravity()
                ? dir.y * speed
                : Math.max(0.0, dir.y * speed) + (living.onGround() ? 0.16 : 0.06);
        living.setDeltaMovement(dir.x * speed, vy, dir.z * speed);
        living.hurtMarked = true;
        return true;
    }

    private static void applyEntangleIfEnabled(CastContext context, LivingEntity living) {
        if (context.has(PERK_ENTANGLE) && living.isAlive() && context.canControl(living)) {
            living.addEffect(new MobEffectInstance(MagicEffects.ROOTED, ENTANGLE_TICKS, 0, false, true), context.caster());
        }
    }

    private void sweepBoomerangSegment(CastContext context, ItemEntity item, Vec3 from, Vec3 to) {
        double scaledDamage = context.scaleDamage(BOOMERANG_DAMAGE);
        AABB sweep = new AABB(from, to).inflate(0.75);
        for (LivingEntity enemy : context.level().getEntitiesOfClass(LivingEntity.class, sweep,
                e -> e instanceof Enemy && e.isAlive() && e != context.caster())) {
            if (enemy.getBoundingBox().inflate(0.5).clip(from, to).isPresent()
                    || enemy.getBoundingBox().contains(from)) {
                SpellDamage.hurt(context.caster(), item, enemy, scaledDamage, MagicDamageTypes.SPELL, themeColor());
            }
        }
    }

    /**
     * The velocity that carries an item entity across {@code offset} in exactly {@code ticks}
     * ticks of free flight, allowing for the gravity and drag item entities are subject to.
     */
    static Vec3 launchVelocity(Vec3 offset, int ticks) {
        return RayTargeting.launchVelocity(offset, ticks, ITEM_GRAVITY, ITEM_DRAG);
    }

    private static boolean isVisible(ServerPlayer caster, Vec3 from, Vec3 to) {
        ClipContext clip = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster);
        return caster.level().clip(clip).getType() == HitResult.Type.MISS;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!MAGNETIC_FIELDS.isEmpty()) {
            Iterator<Map.Entry<UUID, MagneticField>> it = MAGNETIC_FIELDS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, MagneticField> entry = it.next();
                ServerPlayer caster = server.getPlayerList().getPlayer(entry.getKey());
                MagneticField field = entry.getValue();
                if (caster == null || !caster.isAlive() || caster.level().getGameTime() >= field.expiresAtTick()) {
                    it.remove();
                    continue;
                }
                if (caster.level().getGameTime() % MAGNETIC_PULSE_INTERVAL_TICKS != 0) {
                    continue;
                }
                CastContext ctx = field.context();
                if (ctx.spell() instanceof AccioSpell spell) {
                    double radiusSqr = MAGNETIC_FIELD_RADIUS * MAGNETIC_FIELD_RADIUS;
                    Vec3 center = caster.getBoundingBox().getCenter();
                    List<Entity> nearby = caster.level().getEntities(caster, caster.getBoundingBox().inflate(MAGNETIC_FIELD_RADIUS),
                            e -> e.isAlive() && (e instanceof ItemEntity || e instanceof ExperienceOrb)
                                    && e.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr);
                    nearby.sort(Comparator.comparingDouble(e -> e.distanceToSqr(caster)));
                    for (Entity pulled : nearby) {
                        spell.applySingle(ctx, pulled, false);
                    }
                }
            }
        }
        if (!BOOMERANG_ITEMS.isEmpty()) {
            Iterator<Map.Entry<Integer, BoomerangItem>> it = BOOMERANG_ITEMS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, BoomerangItem> entry = it.next();
                BoomerangItem boom = entry.getValue();
                ServerLevel level = boom.level();
                Entity raw = level.getEntity(entry.getKey());
                if (!(raw instanceof ItemEntity item) || !item.isAlive() || level.getGameTime() >= boom.expiresAtTick()) {
                    it.remove();
                    continue;
                }
                ServerPlayer caster = server.getPlayerList().getPlayer(boom.casterId());
                if (caster == null) {
                    it.remove();
                    continue;
                }
                if (item.getDeltaMovement().lengthSqr() <= 0.01) {
                    continue;
                }
                for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, item.getBoundingBox().inflate(0.65),
                        e -> e instanceof Enemy && e.isAlive() && e != caster && !boom.hitEnemyIds().contains(e.getId()))) {
                    boom.hitEnemyIds().add(enemy.getId());
                    SpellDamage.hurt(caster, item, enemy, boom.scaledDamage(), MagicDamageTypes.SPELL, 0x6FE0A0);
                }
            }
        }
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        MAGNETIC_FIELDS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        MAGNETIC_FIELDS.clear();
        BOOMERANG_ITEMS.clear();
    }
}
