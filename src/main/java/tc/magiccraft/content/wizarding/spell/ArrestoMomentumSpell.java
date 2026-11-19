package tc.magiccraft.content.wizarding.spell;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Arresto Momentum: immediately clears fall distance and applies Slow Falling. */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class ArrestoMomentumSpell implements SelfSpell {
    public static final Identifier PERK_STOP_TARGET = TcMagic.id("arresto_momentum/stop_target");
    public static final Identifier PERK_GLIDE = TcMagic.id("arresto_momentum/glide");
    public static final Identifier PERK_AUTO_TRIGGER = TcMagic.id("arresto_momentum/auto_trigger");
    public static final Identifier PERK_LANDING_SHOCK = TcMagic.id("arresto_momentum/landing_shock");
    public static final Identifier PERK_FEATHER_JUMP = TcMagic.id("arresto_momentum/feather_jump");
    public static final Identifier PERK_FEATHER_FALL = TcMagic.id("arresto_momentum/feather_fall");
    public static final Identifier PERK_AIR_STEP = TcMagic.id("arresto_momentum/air_step");

    public static final Identifier ACTION_AIR_STEP = TcMagic.id("arresto_momentum_air_step");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_STOP_TARGET,
            PERK_GLIDE,
            PERK_AUTO_TRIGGER,
            PERK_LANDING_SHOCK,
            PERK_FEATHER_JUMP,
            PERK_FEATHER_FALL,
            PERK_AIR_STEP);

    private static final Identifier MARK_GLIDE = TcMagic.id("arresto_glide");
    private static final Identifier MOD_GLIDE_SPEED = TcMagic.id("effect.arresto_glide_speed");

    private static final double STOP_TARGET_RANGE = 16.0;
    private static final double STOP_TARGET_RADIUS = 1.0;
    private static final double AUTO_TRIGGER_FALL_THRESHOLD = 8.0;
    private static final double LANDING_SHOCK_RADIUS = 3.0;
    private static final double MAX_LANDING_SHOCK_DAMAGE = 10.0;
    private static final double FEATHER_FALL_RADIUS = 6.0;
    private static final double GLIDE_SPEED_BONUS = 0.60;

    private static final Map<UUID, LandingShockState> LANDING_STATES = new ConcurrentHashMap<>();
    private static final Set<UUID> AIR_STEP_USED = ConcurrentHashMap.newKeySet();

    static {
        SpellCasting.registerAction(ACTION_AIR_STEP, ArrestoMomentumSpell::tryAirStep);
    }

    private static final class LandingShockState {
        private final CastContext context;
        private final double initialFall;
        private final long expiresAtTick;
        private double peakY;
        private boolean wasAirborne;

        private LandingShockState(CastContext context, double initialFall, double peakY, boolean wasAirborne, long expiresAtTick) {
            this.context = context;
            this.initialFall = initialFall;
            this.peakY = peakY;
            this.wasAirborne = wasAirborne;
            this.expiresAtTick = expiresAtTick;
        }
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(15.0)
                .duration(8.0)
                .proficiency(10)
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
        return 0x9EF5DF;
    }

    @Override
    public boolean apply(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        int durationTicks = context.values().durationTicks();

        if (context.has(PERK_STOP_TARGET)) {
            RayHitscan.HitscanResult hit = RayHitscan.trace(
                    caster,
                    STOP_TARGET_RANGE,
                    STOP_TARGET_RADIUS,
                    entity -> entity != caster && (entity instanceof Projectile
                            || (entity instanceof LivingEntity && !entity.is(MagicTags.CONTROL_IMMUNE))));
            Entity target = hit.hitEntity();
            if (target instanceof Projectile projectile) {
                projectile.setDeltaMovement(Vec3.ZERO);
                projectile.setNoGravity(false);
                projectile.hurtMarked = true;
                SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, projectile.position(), themeColor());
                level.playSound(null, projectile.getX(), projectile.getY(), projectile.getZ(),
                        SoundEvents.BREEZE_WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.6F, 1.4F);
                return true;
            }
            if (target instanceof LivingEntity living) {
                applySlowFall(living, caster, durationTicks);
                SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, living.getBoundingBox().getCenter(), themeColor());
                level.playSound(null, living.getX(), living.getY(), living.getZ(),
                        SoundEvents.BREEZE_WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.6F, 1.3F);
                return true;
            }
        }

        double initialFall = caster.fallDistance;
        applySlowFall(caster, caster, durationTicks);

        if (context.has(PERK_GLIDE)) {
            SpellMarks.apply(caster, MARK_GLIDE, durationTicks, GLIDE_SPEED_BONUS, caster);
            AttributeInstance speed = caster.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.removeModifier(MOD_GLIDE_SPEED);
                speed.addTransientModifier(new AttributeModifier(
                        MOD_GLIDE_SPEED, GLIDE_SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        if (context.has(PERK_FEATHER_JUMP)) {
            caster.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, durationTicks, 1, false, true), caster);
        }
        if (context.has(PERK_LANDING_SHOCK)) {
            LANDING_STATES.put(caster.getUUID(), new LandingShockState(
                    context, initialFall, caster.getY(), !caster.onGround(), level.getGameTime() + durationTicks));
        }
        if (context.has(PERK_FEATHER_FALL)) {
            double radiusSqr = FEATHER_FALL_RADIUS * FEATHER_FALL_RADIUS;
            for (ServerPlayer ally : level.players()) {
                if (ally != caster && ally.isAlive() && ally.distanceToSqr(caster) <= radiusSqr) {
                    applySlowFall(ally, caster, durationTicks);
                }
            }
        }

        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, caster.position(), themeColor());
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.BREEZE_WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.7F, 1.25F);
        return true;
    }

    /** Server-side mid-air double jump triggered while Slow Falling with the Air Step perk. */
    public static boolean tryAirStep(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.onGround() || player.isInWater()
                || !player.hasEffect(MobEffects.SLOW_FALLING)
                || AIR_STEP_USED.contains(player.getUUID())) {
            return false;
        }
        if (!hasPerk(player, PERK_AIR_STEP)) {
            return false;
        }
        AIR_STEP_USED.add(player.getUUID());
        player.resetFallDistance();
        Vec3 vel = player.getDeltaMovement();
        player.setDeltaMovement(vel.x, 0.55, vel.z);
        player.hurtMarked = true;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.7F, 1.3F);
        return true;
    }

    private static void applySlowFall(LivingEntity target, ServerPlayer caster, int durationTicks) {
        target.resetFallDistance();
        Vec3 vel = target.getDeltaMovement();
        if (vel.y < -0.1) {
            target.setDeltaMovement(vel.x, -0.1, vel.z);
            target.hurtMarked = true;
        }
        target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, durationTicks, 0, false, true), caster);
    }

    private static boolean hasPerk(ServerPlayer player, Identifier perkId) {
        MagicData data = MagicData.of(player);
        if (!data.hasLearned(WizardingSpells.ARRESTO_MOMENTUM)) {
            return false;
        }
        return TalentProgress.activePerks(data, WizardingSpells.ARRESTO_MOMENTUM, SpellTalentsManager.all())
                .contains(perkId);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    private static void tickPlayer(ServerPlayer player) {
        if (player.onGround() || !player.hasEffect(MobEffects.SLOW_FALLING)) {
            AIR_STEP_USED.remove(player.getUUID());
        }
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(MOD_GLIDE_SPEED) != null
                && (!player.hasEffect(MobEffects.SLOW_FALLING) || SpellMarks.get(player, MARK_GLIDE).isEmpty())) {
            speed.removeModifier(MOD_GLIDE_SPEED);
        }

        LandingShockState shock = LANDING_STATES.get(player.getUUID());
        if (shock != null) {
            long now = player.level().getGameTime();
            if (now >= shock.expiresAtTick || !player.hasEffect(MobEffects.SLOW_FALLING)) {
                LANDING_STATES.remove(player.getUUID());
            } else if (!player.onGround()) {
                shock.wasAirborne = true;
                shock.peakY = Math.max(shock.peakY, player.getY());
            } else if (shock.wasAirborne && player.onGround()) {
                LANDING_STATES.remove(player.getUUID());
                triggerLandingShock(player, shock);
            }
        }

        if (!player.onGround()
                && player.isAlive()
                && !player.hasEffect(MobEffects.SLOW_FALLING)
                && player.fallDistance > AUTO_TRIGGER_FALL_THRESHOLD
                && player.getDeltaMovement().y < 0.0
                && hasPerk(player, PERK_AUTO_TRIGGER)) {
            double lookAhead = Math.max(2.5, -player.getDeltaMovement().y * 2.5);
            if (!player.level().noCollision(player, player.getBoundingBox().move(0.0, -lookAhead, 0.0))) {
                SpellCasting.tryAutoCast(player, WizardingSpells.ARRESTO_MOMENTUM);
            }
        }
    }

    @SubscribeEvent
    static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) {
            return;
        }
        if (event.getDistance() > AUTO_TRIGGER_FALL_THRESHOLD
                && !player.hasEffect(MobEffects.SLOW_FALLING)
                && hasPerk(player, PERK_AUTO_TRIGGER)
                && SpellCasting.tryAutoCast(player, WizardingSpells.ARRESTO_MOMENTUM) == CastResult.SUCCESS) {
            event.setDamageMultiplier(0.0F);
            event.setCanceled(true);
        }
    }

    private static void triggerLandingShock(ServerPlayer caster, LandingShockState shock) {
        double dropped = shock.initialFall + Math.max(0.0, shock.peakY - caster.getY());
        if (dropped < 0.5) {
            return;
        }
        double damage = shock.context.scaleDamage(Math.min(MAX_LANDING_SHOCK_DAMAGE, dropped));
        Vec3 center = caster.position();
        double radiusSqr = LANDING_SHOCK_RADIUS * LANDING_SHOCK_RADIUS;
        for (LivingEntity target : caster.level().getEntitiesOfClass(
                LivingEntity.class,
                new AABB(center, center).inflate(LANDING_SHOCK_RADIUS),
                entity -> entity != caster && entity.isAlive()
                        && entity.distanceToSqr(center) <= radiusSqr)) {
            if (shock.context.canDamage(target)) {
                SpellDamage.hurt(shock.context, caster, target, damage, MagicDamageTypes.SPELL, 0x9EF5DF);
            }
            if (shock.context.canControl(target)) {
                Vec3 away = target.position().subtract(center).multiply(1.0, 0.0, 1.0);
                Vec3 dir = away.lengthSqr() > 1.0E-4 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
                target.push(dir.x * 0.9, 0.25, dir.z * 0.9);
                target.hurtMarked = true;
            }
        }
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.55F, 1.35F);
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LANDING_STATES.remove(id);
        AIR_STEP_USED.remove(id);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LANDING_STATES.clear();
        AIR_STEP_USED.clear();
    }
}
