package tc.magiccraft.content.wizarding.creature;

import java.util.EnumSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.cast.SpellCasting;

/**
 * Floating dark creature that chills nearby players, channels a soul-drain attack at close range,
 * and is repelled by players with an active Lumos light aura.
 */
public class DementorEntity extends Monster {
    public static final byte ACTION_FLOAT = 0;
    public static final byte ACTION_DRAIN = 1;
    public static final byte ACTION_HURT = 2;

    private static final int CHILL_EFFECT_TICKS = 45;
    private static final int CHILL_REFRESH_INTERVAL = 20;
    private static final int DRAIN_COOLDOWN_TICKS = 40;
    private static final double LUMOS_SCAN_RANGE = 48.0;
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(DementorEntity.class, EntityDataSerializers.BYTE);

    public final AnimationState floatAnimationState = new AnimationState();
    public final AnimationState drainAnimationState = new AnimationState();
    public final AnimationState hurtAnimationState = new AnimationState();

    private int chillTimer;
    private int drainingTicks;
    private int drainCooldown;
    private int hurtAnimTimer;
    private boolean repelledByLumos;
    private boolean loadedFromSave;
    private boolean configApplied;

    public DementorEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 25, true);
        this.setNoGravity(true);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, WizardingCreatureConfig.DEFAULT_DEMENTOR_HEALTH)
                .add(Attributes.ARMOR, WizardingCreatureConfig.DEFAULT_DEMENTOR_ARMOR)
                .add(Attributes.FLYING_SPEED, 0.36)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setRequiredPathLength(48.0F);
        return nav;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, ACTION_FLOAT);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new DementorApproachGoal(this));
        goalSelector.addGoal(2, new WaterAvoidingRandomFlyingGoal(this, 0.85));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, Player.class, 2, true, false, (target, level) -> !isProtectedByLumos(level, target)));
    }

    @Override
    public void travel(Vec3 input) {
        this.travelFlying(input, this.getSpeed());
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            byte action = entityData.get(DATA_ACTION);
            floatAnimationState.animateWhen(action != ACTION_DRAIN, tickCount);
            drainAnimationState.animateWhen(action == ACTION_DRAIN, tickCount);
            hurtAnimationState.animateWhen(action == ACTION_HURT, tickCount);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        applyConfigAttributes();
        super.customServerAiStep(level);
        if (hurtAnimTimer > 0) {
            hurtAnimTimer--;
        }
        if (drainCooldown > 0) {
            drainCooldown--;
        }

        List<LumosSource> lumosSources = collectLumosSources(level);
        repelledByLumos = applyLumosRepel(lumosSources);

        if (getTarget() != null && isInsideAnyLumos(getTarget().position(), lumosSources)) {
            setTarget(null);
            interruptDrain();
        }

        if (++chillTimer >= CHILL_REFRESH_INTERVAL) {
            chillTimer = 0;
            applyChillAura(level, lumosSources);
        }

        if (!repelledByLumos) {
            updateDrain(level, lumosSources);
        } else {
            interruptDrain();
        }

        byte action = drainingTicks > 0
                ? ACTION_DRAIN
                : (hurtAnimTimer > 0 ? ACTION_HURT : ACTION_FLOAT);
        entityData.set(DATA_ACTION, action);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        float healthBefore = getHealth();
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) {
            hurtAnimTimer = 6;
            float actualDamage = Math.max(0.0F, healthBefore - getHealth());
            if (drainingTicks > 0 && actualDamage >= (float) WizardingCreatureConfig.dementorDrainInterruptDamage()) {
                interruptDrain();
                drainCooldown = DRAIN_COOLDOWN_TICKS;
            }
        }
        return hurt;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (level() instanceof ServerLevel serverLevel && isProtectedByLumos(serverLevel, target)) {
            return false;
        }
        return super.canAttack(target);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        loadedFromSave = true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PHANTOM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.65F;
    }

    public boolean isDraining() {
        return drainingTicks > 0;
    }

    public boolean isRepelledByLumos() {
        return repelledByLumos;
    }

    private void interruptDrain() {
        drainingTicks = 0;
    }

    private void updateDrain(ServerLevel level, List<LumosSource> lumosSources) {
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || target.isSpectator()
                || isInsideAnyLumos(target.position(), lumosSources)) {
            interruptDrain();
            return;
        }
        double dist = distanceTo(target);
        if (drainingTicks > 0) {
            if (dist > WizardingCreatureConfig.dementorDrainBreakRange()) {
                interruptDrain();
                return;
            }
            getNavigation().stop();
            setDeltaMovement(getDeltaMovement().scale(0.45));
            getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0);
            getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (drainingTicks % 4 == 0) {
                Vec3 targetCenter = target.getBoundingBox().getCenter();
                Vec3 selfCenter = getBoundingBox().getCenter();
                Vec3 mid = selfCenter.lerp(targetCenter, 0.5);
                level.sendParticles(ParticleTypes.SOUL, mid.x, mid.y, mid.z, 2, 0.15, 0.15, 0.15, 0.02);
            }
            drainingTicks++;
            if (drainingTicks >= WizardingCreatureConfig.dementorDrainChannelTicks()) {
                finishDrain(level, target);
            }
            return;
        }
        if (drainCooldown <= 0 && dist <= WizardingCreatureConfig.dementorDrainRange()) {
            drainingTicks = 1;
            playSound(SoundEvents.GUARDIAN_ATTACK, 0.7F, 0.55F);
        }
    }

    private void finishDrain(ServerLevel level, LivingEntity target) {
        drainingTicks = 0;
        drainCooldown = DRAIN_COOLDOWN_TICKS;
        target.hurtServer(level, level.damageSources().magic(), (float) WizardingCreatureConfig.dementorDrainDamage());
        if (target instanceof ServerPlayer player && player.experienceLevel > 0) {
            player.giveExperienceLevels(-1);
        }
        heal((float) WizardingCreatureConfig.dementorDrainHeal());
        playSound(SoundEvents.SOUL_ESCAPE.value(), 0.9F, 0.7F);
    }

    private void applyChillAura(ServerLevel level, List<LumosSource> lumosSources) {
        double radius = WizardingCreatureConfig.dementorChillRadius();
        if (radius <= 0.0) {
            return;
        }
        double radiusSqr = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.distanceToSqr(this) > radiusSqr) {
                continue;
            }
            if (isInsideAnyLumos(player.position(), lumosSources)) {
                continue;
            }
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, CHILL_EFFECT_TICKS, 0, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, CHILL_EFFECT_TICKS, 0, false, true));
        }
    }

    private boolean applyLumosRepel(List<LumosSource> lumosSources) {
        LumosSource nearest = null;
        double nearestDistSqr = Double.MAX_VALUE;
        for (LumosSource source : lumosSources) {
            double d2 = distanceToSqr(source.pos);
            double repelLimit = source.radius + 0.5;
            if (d2 <= repelLimit * repelLimit && d2 < nearestDistSqr) {
                nearestDistSqr = d2;
                nearest = source;
            }
        }
        if (nearest == null) {
            return false;
        }
        getNavigation().stop();
        Vec3 away = position().subtract(nearest.pos).multiply(1.0, 0.0, 1.0);
        if (away.lengthSqr() < 1.0E-4) {
            away = new Vec3(1.0, 0.0, 0.0);
        } else {
            away = away.normalize();
        }
        double goalDist = nearest.radius + 2.5;
        Vec3 repelGoal = new Vec3(
                nearest.pos.x + away.x * goalDist,
                Math.max(nearest.pos.y + 0.6, getY()),
                nearest.pos.z + away.z * goalDist);
        getMoveControl().setWantedPosition(repelGoal.x, repelGoal.y, repelGoal.z, 1.2);
        if (nearestDistSqr < nearest.radius * nearest.radius) {
            Vec3 push = away.scale(0.18);
            setDeltaMovement(push.x, Math.max(0.0, getDeltaMovement().y), push.z);
        }
        return true;
    }

    private List<LumosSource> collectLumosSources(ServerLevel level) {
        return level.players().stream()
                .filter(player -> player.isAlive()
                        && !player.isSpectator()
                        && player.distanceToSqr(this) <= LUMOS_SCAN_RANGE * LUMOS_SCAN_RANGE
                        && SpellCasting.isActive(player, WizardingSpells.LUMOS))
                .map(player -> new LumosSource(
                        player.position(),
                        SpellCasting.activeContext(player, WizardingSpells.LUMOS)
                                .map(ctx -> Math.max(1.0, ctx.values().radius()))
                                .orElse(8.0)))
                .toList();
    }

    private static boolean isProtectedByLumos(ServerLevel level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player && SpellCasting.isActive(player, WizardingSpells.LUMOS)) {
            return true;
        }
        for (ServerPlayer other : level.players()) {
            if (!other.isAlive() || other.isSpectator() || !SpellCasting.isActive(other, WizardingSpells.LUMOS)) {
                continue;
            }
            double radius = SpellCasting.activeContext(other, WizardingSpells.LUMOS)
                    .map(ctx -> Math.max(1.0, ctx.values().radius()))
                    .orElse(8.0);
            if (entity.distanceToSqr(other) <= radius * radius) {
                return true;
            }
        }
        return false;
    }

    private static boolean isInsideAnyLumos(Vec3 point, List<LumosSource> sources) {
        for (LumosSource source : sources) {
            if (point.distanceToSqr(source.pos) <= source.radius * source.radius) {
                return true;
            }
        }
        return false;
    }

    private void applyConfigAttributes() {
        if (configApplied) {
            return;
        }
        configApplied = true;
        AttributeInstance maxHealth = getAttribute(Attributes.MAX_HEALTH);
        double targetHealth = WizardingCreatureConfig.dementorHealth();
        if (maxHealth != null && maxHealth.getBaseValue() != targetHealth) {
            maxHealth.setBaseValue(targetHealth);
            if (!loadedFromSave) {
                setHealth((float) targetHealth);
            }
        }
        AttributeInstance armor = getAttribute(Attributes.ARMOR);
        double targetArmor = WizardingCreatureConfig.dementorArmor();
        if (armor != null && armor.getBaseValue() != targetArmor) {
            armor.setBaseValue(targetArmor);
        }
    }

    private record LumosSource(Vec3 pos, double radius) {
    }

    private static final class DementorApproachGoal extends Goal {
        private final DementorEntity dementor;

        private DementorApproachGoal(DementorEntity dementor) {
            this.dementor = dementor;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return !dementor.repelledByLumos
                    && dementor.getTarget() != null
                    && dementor.getTarget().isAlive();
        }

        @Override
        public void start() {
            dementor.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = dementor.getTarget();
            if (target == null || dementor.repelledByLumos) {
                return;
            }
            dementor.getLookControl().setLookAt(target, 25.0F, 25.0F);
            if (dementor.drainingTicks > 0) {
                return;
            }
            double desiredY = target.getY() + 0.5;
            dementor.getMoveControl().setWantedPosition(target.getX(), desiredY, target.getZ(), 1.15);
        }
    }
}
