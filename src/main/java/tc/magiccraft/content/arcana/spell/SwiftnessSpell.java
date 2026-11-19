package tc.magiccraft.content.arcana.spell;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Swiftness: increases movement speed by power% for duration, restoring on expiry. */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class SwiftnessSpell implements SelfSpell {
    public static final Identifier PERK_LIGHTWEIGHT = TcMagic.id("swiftness/lightweight");
    public static final Identifier PERK_CHARGE = TcMagic.id("swiftness/charge");
    public static final Identifier PERK_COMPANIONSHIP = TcMagic.id("swiftness/companionship");
    public static final Identifier PERK_DODGE = TcMagic.id("swiftness/dodge");
    public static final Identifier PERK_PHANTOM_STEP = TcMagic.id("swiftness/phantom_step");
    public static final Identifier PERK_PERPETUAL_MOTION = TcMagic.id("swiftness/perpetual_motion");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_LIGHTWEIGHT,
            PERK_CHARGE,
            PERK_COMPANIONSHIP,
            PERK_DODGE,
            PERK_PHANTOM_STEP,
            PERK_PERPETUAL_MOTION);

    private static final Identifier MOD_SPEED = TcMagic.id("effect.swiftness_speed");
    private static final Identifier MOD_STEP_HEIGHT = TcMagic.id("effect.swiftness_step_height");
    private static final double STEP_HEIGHT_BONUS = 0.4;
    private static final Identifier MARK_SWIFTNESS = TcMagic.id("swiftness_active");
    private static final Identifier MARK_LIGHTWEIGHT = TcMagic.id("swiftness_lightweight");
    private static final Identifier MARK_DODGE = TcMagic.id("swiftness_dodge");

    private static final double CHARGE_DISTANCE = 5.0;
    private static final double CHARGE_HIT_RADIUS = 1.5;
    private static final double COMPANION_RADIUS = 8.0;
    private static final double DODGE_CHANCE = 0.25;
    private static final double PHANTOM_STEP_DAMAGE = 4.0;
    private static final int PERPETUAL_EXTENSION_TICKS = 60;
    private static final int PERPETUAL_MAX_TOTAL_TICKS = 600;

    private static final Map<UUID, PhantomState> PHANTOM_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, PerpetualState> PERPETUAL_STATES = new ConcurrentHashMap<>();

    static {
        SpellMarks.registerFallHandler(MARK_LIGHTWEIGHT, (event, entry) ->
                event.setDamageMultiplier((float) (event.getDamageMultiplier() * entry.value())));
    }

    private static final class PhantomState {
        private final CastContext context;
        private final Set<Integer> hitIds = new HashSet<>();
        private long expiresAtTick;

        private PhantomState(CastContext context, long expiresAtTick) {
            this.context = context;
            this.expiresAtTick = expiresAtTick;
        }
    }

    private static final class PerpetualState {
        private final long maxEndTick;
        private final double bonus;
        private long currentEndTick;

        private PerpetualState(long currentEndTick, long maxEndTick, double bonus) {
            this.currentEndTick = currentEndTick;
            this.maxEndTick = maxEndTick;
            this.bonus = bonus;
        }
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(20.0)
                .duration(12.0)
                .power(40.0, SpellStat.Format.PERCENT)
                .proficiency(8)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.UTILITY, SpellTags.MOBILITY);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x6EF7C8;
    }

    @Override
    public boolean apply(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        int durationTicks = Math.max(1, context.values().durationTicks());
        double bonus = context.values().power() / 100.0;
        long now = level.getGameTime();

        applySpeedBuff(caster, caster, durationTicks, bonus);

        if (context.has(PERK_LIGHTWEIGHT)) {
            caster.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, durationTicks, 1, false, true), caster);
            SpellMarks.apply(caster, MARK_LIGHTWEIGHT, durationTicks, 0.5, caster);
        }
        if (context.has(PERK_DODGE)) {
            SpellMarks.apply(caster, MARK_DODGE, durationTicks, DODGE_CHANCE, caster);
        }
        if (context.has(PERK_PHANTOM_STEP)) {
            PHANTOM_STATES.put(caster.getUUID(), new PhantomState(context, now + durationTicks));
        } else {
            PHANTOM_STATES.remove(caster.getUUID());
        }
        if (context.has(PERK_PERPETUAL_MOTION)) {
            PERPETUAL_STATES.put(caster.getUUID(),
                    new PerpetualState(now + durationTicks, now + PERPETUAL_MAX_TOTAL_TICKS, bonus));
        } else {
            PERPETUAL_STATES.remove(caster.getUUID());
        }
        if (context.has(PERK_COMPANIONSHIP)) {
            double radiusSqr = COMPANION_RADIUS * COMPANION_RADIUS;
            for (LivingEntity nearby : level.getEntitiesOfClass(
                    LivingEntity.class,
                    caster.getBoundingBox().inflate(COMPANION_RADIUS),
                    entity -> entity != caster && entity.isAlive()
                            && entity.distanceToSqr(caster) <= radiusSqr
                            && (entity instanceof ServerPlayer
                                    || entity == caster.getVehicle()
                                    || (entity instanceof AbstractHorse horse && horse.isTamed()
                                            && caster.getUUID().equals(horse.getOwnerReference() != null ? horse.getOwnerReference().getUUID() : null))
                                    || (entity instanceof TamableAnimal tame && tame.isTame() && tame.isOwnedBy(caster))))) {
                applySpeedBuff(nearby, caster, durationTicks, bonus);
            }
            if (caster.getVehicle() instanceof LivingEntity mount && mount.isAlive()) {
                applySpeedBuff(mount, caster, durationTicks, bonus);
            }
        }
        if (context.has(PERK_CHARGE)) {
            performCharge(context, caster, level);
        }

        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, caster.position(), themeColor());
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.BREEZE_SLIDE, SoundSource.PLAYERS, 0.75F, 1.35F);
        return true;
    }

    private static void applySpeedBuff(LivingEntity target, ServerPlayer caster, int durationTicks, double bonus) {
        SpellMarks.apply(target, MARK_SWIFTNESS, durationTicks, bonus, caster);
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(MOD_SPEED);
            speed.addTransientModifier(new AttributeModifier(
                    MOD_SPEED, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        AttributeInstance step = target.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) {
            step.removeModifier(MOD_STEP_HEIGHT);
            step.addTransientModifier(new AttributeModifier(
                    MOD_STEP_HEIGHT, STEP_HEIGHT_BONUS, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static void performCharge(CastContext context, ServerPlayer caster, ServerLevel level) {
        Vec3 look = caster.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        Vec3 forward = flat.lengthSqr() > 1.0E-4 ? flat.normalize() : new Vec3(0.0, 0.0, 1.0);
        Vec3 start = caster.position();
        Vec3 dest = start;
        Set<Integer> pushedIds = new HashSet<>();

        for (double step = 0.5; step <= CHARGE_DISTANCE + 1.0E-4; step += 0.5) {
            Vec3 candidate = start.add(forward.scale(Math.min(step, CHARGE_DISTANCE)));
            AABB box = caster.getDimensions(caster.getPose()).makeBoundingBox(candidate);
            if (!level.noCollision(caster, box)) {
                break;
            }
            dest = candidate;
            for (LivingEntity hit : level.getEntitiesOfClass(
                    LivingEntity.class,
                    box.inflate(CHARGE_HIT_RADIUS),
                    entity -> entity != caster && entity.isAlive() && context.canControl(entity))) {
                if (pushedIds.add(hit.getId())) {
                    hit.push(forward.x * 1.1, 0.25, forward.z * 1.1);
                    hit.hurtMarked = true;
                }
            }
        }
        if (dest.distanceToSqr(start) > 1.0E-4) {
            caster.teleportTo(level, dest.x, dest.y, dest.z, Set.of(), caster.getYRot(), caster.getXRot(), false);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    private static void tickPlayer(ServerPlayer player) {
        cleanupExpiredSpeedModifier(player);

        PhantomState phantom = PHANTOM_STATES.get(player.getUUID());
        if (phantom != null) {
            if (player.level().getGameTime() >= phantom.expiresAtTick) {
                PHANTOM_STATES.remove(player.getUUID());
            } else if (player.isAlive()) {
                double damage = phantom.context.scaleDamage(PHANTOM_STEP_DAMAGE);
                for (LivingEntity hostile : player.level().getEntitiesOfClass(
                        LivingEntity.class,
                        player.getBoundingBox().inflate(0.35),
                        entity -> entity instanceof Enemy && entity.isAlive() && phantom.context.canDamage(entity))) {
                    if (phantom.hitIds.add(hostile.getId())) {
                        SpellDamage.hurt(phantom.context, player, hostile, damage, MagicDamageTypes.SPELL, 0x6EF7C8);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity living && !(living instanceof ServerPlayer) && !living.level().isClientSide()) {
            cleanupExpiredSpeedModifier(living);
        }
    }

    private static void cleanupExpiredSpeedModifier(LivingEntity entity) {
        if (SpellMarks.get(entity, MARK_SWIFTNESS).isEmpty()) {
            AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null && speed.getModifier(MOD_SPEED) != null) {
                speed.removeModifier(MOD_SPEED);
            }
            AttributeInstance step = entity.getAttribute(Attributes.STEP_HEIGHT);
            if (step != null && step.getModifier(MOD_STEP_HEIGHT) != null) {
                step.removeModifier(MOD_STEP_HEIGHT);
            }
        }
    }

    @SubscribeEvent
    static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit)) {
            return;
        }
        if (hit.getEntity() instanceof LivingEntity target && !target.level().isClientSide()) {
            SpellMarks.get(target, MARK_DODGE).ifPresent(entry -> {
                if (target.level().getRandom().nextDouble() < entry.value()) {
                    event.setCanceled(true);
                }
            });
        }
    }

    @SubscribeEvent
    static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer)) {
            return;
        }
        PerpetualState state = PERPETUAL_STATES.get(killer.getUUID());
        if (state == null) {
            return;
        }
        long now = killer.level().getGameTime();
        if (SpellMarks.get(killer, MARK_SWIFTNESS).isEmpty() || now >= state.currentEndTick) {
            PERPETUAL_STATES.remove(killer.getUUID());
            return;
        }
        long newEnd = Math.min(state.maxEndTick, state.currentEndTick + PERPETUAL_EXTENSION_TICKS);
        if (newEnd <= state.currentEndTick) {
            return;
        }
        state.currentEndTick = newEnd;
        int remainingTicks = (int) Math.max(1L, newEnd - now);
        SpellMarks.apply(killer, MARK_SWIFTNESS, remainingTicks, state.bonus, killer);
        if (SpellMarks.get(killer, MARK_LIGHTWEIGHT).isPresent()) {
            SpellMarks.apply(killer, MARK_LIGHTWEIGHT, remainingTicks, 0.5, killer);
            killer.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, remainingTicks, 1, false, true), killer);
        }
        if (SpellMarks.get(killer, MARK_DODGE).isPresent()) {
            SpellMarks.apply(killer, MARK_DODGE, remainingTicks, DODGE_CHANCE, killer);
        }
        PhantomState phantom = PHANTOM_STATES.get(killer.getUUID());
        if (phantom != null) {
            phantom.expiresAtTick = newEnd;
        }
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        PHANTOM_STATES.remove(id);
        PERPETUAL_STATES.remove(id);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        PHANTOM_STATES.clear();
        PERPETUAL_STATES.clear();
    }
}
