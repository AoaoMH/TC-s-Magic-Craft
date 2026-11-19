package tc.magiccraft.content.wizarding.creature;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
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

/**
 * Mischievous flying hostile creature that swarms targets erratically, retreats briefly when hurt,
 * and occasionally lifts players off the ground on hit.
 */
public class CornishPixieEntity extends Monster {
    public static final byte ACTION_FLY = 0;
    public static final byte ACTION_ATTACK = 1;
    public static final byte ACTION_HURT = 2;

    private static final double ATTACK_REACH_SQR = 3.2;
    private static final int ATTACK_COOLDOWN_TICKS = 20;
    private static final int FLEE_ON_HURT_TICKS = 30;
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(CornishPixieEntity.class, EntityDataSerializers.BYTE);

    public final AnimationState flyAnimationState = new AnimationState();
    public final AnimationState attackAnimationState = new AnimationState();
    public final AnimationState hurtAnimationState = new AnimationState();

    private int attackCooldown;
    private int fleeTicks;
    private int actionTimer;
    private byte transientAction = ACTION_FLY;
    private @Nullable Vec3 fleeFrom;
    private boolean loadedFromSave;
    private boolean configApplied;

    public CornishPixieEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
        this.xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, WizardingCreatureConfig.DEFAULT_PIXIE_HEALTH)
                .add(Attributes.FLYING_SPEED, 0.55)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, WizardingCreatureConfig.DEFAULT_PIXIE_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 24.0);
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
        builder.define(DATA_ACTION, ACTION_FLY);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PixieAttackFlightGoal(this));
        goalSelector.addGoal(2, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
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
            flyAnimationState.animateWhen(true, tickCount);
            attackAnimationState.animateWhen(action == ACTION_ATTACK, tickCount);
            hurtAnimationState.animateWhen(action == ACTION_HURT, tickCount);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        applyConfigAttributes();
        super.customServerAiStep(level);
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        if (fleeTicks > 0) {
            fleeTicks--;
            if (fleeTicks == 0) {
                fleeFrom = null;
            }
        }
        if (actionTimer > 0) {
            actionTimer--;
            if (actionTimer == 0) {
                transientAction = ACTION_FLY;
            }
        }
        entityData.set(DATA_ACTION, actionTimer > 0 ? transientAction : ACTION_FLY);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && isAlive()) {
            transientAction = ACTION_HURT;
            actionTimer = 6;
            entityData.set(DATA_ACTION, ACTION_HURT);
            Entity attacker = source.getEntity();
            fleeFrom = attacker != null ? attacker.position() : position();
            fleeTicks = FLEE_ON_HURT_TICKS;
        }
        return hurt;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit) {
            transientAction = ACTION_ATTACK;
            actionTimer = 8;
            entityData.set(DATA_ACTION, ACTION_ATTACK);
            playSound(SoundEvents.VEX_HURT, 0.65F, 1.85F);
            if (target instanceof Player player
                    && random.nextDouble() < WizardingCreatureConfig.pixieLevitationChance()) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.LEVITATION,
                        WizardingCreatureConfig.pixieLevitationTicks(),
                        0,
                        false,
                        true));
            }
        }
        return hit;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        loadedFromSave = true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VEX_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VEX_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VEX_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.7F;
    }

    public boolean isFleeing() {
        return fleeTicks > 0;
    }

    private void applyConfigAttributes() {
        if (configApplied) {
            return;
        }
        configApplied = true;
        AttributeInstance maxHealth = getAttribute(Attributes.MAX_HEALTH);
        double targetHealth = WizardingCreatureConfig.pixieHealth();
        if (maxHealth != null && maxHealth.getBaseValue() != targetHealth) {
            maxHealth.setBaseValue(targetHealth);
            if (!loadedFromSave) {
                setHealth((float) targetHealth);
            }
        }
        AttributeInstance attack = getAttribute(Attributes.ATTACK_DAMAGE);
        double targetDamage = WizardingCreatureConfig.pixieDamage();
        if (attack != null && attack.getBaseValue() != targetDamage) {
            attack.setBaseValue(targetDamage);
        }
    }

    private static final class PixieAttackFlightGoal extends Goal {
        private final CornishPixieEntity pixie;
        private int orbitTick;
        private double orbitAngle;

        private PixieAttackFlightGoal(CornishPixieEntity pixie) {
            this.pixie = pixie;
            this.orbitAngle = pixie.random.nextDouble() * Math.PI * 2.0;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return pixie.fleeTicks > 0 || (pixie.getTarget() != null && pixie.getTarget().isAlive());
        }

        @Override
        public void tick() {
            if (pixie.fleeTicks > 0 && pixie.fleeFrom != null) {
                Vec3 away = pixie.position().subtract(pixie.fleeFrom).multiply(1.0, 0.0, 1.0);
                if (away.lengthSqr() < 1.0E-4) {
                    double angle = pixie.random.nextDouble() * Math.PI * 2.0;
                    away = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
                } else {
                    away = away.normalize();
                }
                Vec3 goalPos = pixie.position().add(away.scale(5.0)).add(0.0, 1.5, 0.0);
                pixie.getMoveControl().setWantedPosition(goalPos.x, goalPos.y, goalPos.z, 1.35);
                return;
            }

            LivingEntity target = pixie.getTarget();
            if (target == null || !target.isAlive()) {
                return;
            }
            pixie.getLookControl().setLookAt(target, 30.0F, 30.0F);
            orbitTick++;
            if (orbitTick % 12 == 0) {
                orbitAngle += (pixie.random.nextDouble() - 0.5) * 1.8;
            } else {
                orbitAngle += 0.22;
            }

            double distSqr = pixie.distanceToSqr(target);
            if (distSqr <= ATTACK_REACH_SQR && pixie.attackCooldown <= 0 && pixie.level() instanceof ServerLevel serverLevel) {
                pixie.doHurtTarget(serverLevel, target);
                pixie.attackCooldown = ATTACK_COOLDOWN_TICKS;
            }

            Vec3 goalPos;
            if (pixie.attackCooldown <= 4) {
                goalPos = target.getEyePosition().add(0.0, -0.3, 0.0);
            } else {
                double radius = 2.2;
                double hoverY = target.getY() + 1.1 + Math.sin(orbitTick * 0.25) * 0.45;
                goalPos = new Vec3(
                        target.getX() + Math.cos(orbitAngle) * radius,
                        hoverY,
                        target.getZ() + Math.sin(orbitAngle) * radius);
            }
            pixie.getMoveControl().setWantedPosition(goalPos.x, goalPos.y, goalPos.z, 1.25);
        }
    }
}
