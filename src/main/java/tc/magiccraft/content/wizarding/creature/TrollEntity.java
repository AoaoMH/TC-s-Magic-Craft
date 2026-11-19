package tc.magiccraft.content.wizarding.creature;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SpellReactive;

/**
 * First boss: heavy club-wielding Troll with melee swings, 1.5-second telegraphed ground slams,
 * ranged boulder throws, low-HP enrage, and special counters when Levitation or Expelliarmus hits
 * during slam windup.
 */
public class TrollEntity extends Monster implements SpellReactive {
    public static final byte ACTION_IDLE = 0;
    public static final byte ACTION_SWING = 1;
    public static final byte ACTION_SLAM_WINDUP = 2;
    public static final byte ACTION_SLAM = 3;
    public static final byte ACTION_THROW = 4;
    public static final byte ACTION_STUNNED = 5;
    public static final byte ACTION_DEATH = 6;

    private static final int SWING_TOTAL_TICKS = 16;
    private static final int SWING_HIT_TICK = 11;
    private static final int SLAM_RECOVER_TICKS = 14;
    private static final int THROW_RECOVER_TICKS = 16;
    private static final double SLAM_TRIGGER_RANGE = 8.0;
    private static final double BOULDER_SPEED = 1.35;
    private static final Identifier ENRAGE_SPEED_ID = TcMagic.id("troll_enrage_speed");

    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(TrollEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_HAS_CLUB =
            SynchedEntityData.defineId(TrollEntity.class, EntityDataSerializers.BOOLEAN);

    public enum CombatState {
        IDLE,
        SWING,
        SLAM_WINDUP,
        SLAM_RECOVER,
        THROW_RECOVER,
        STUNNED
    }

    public final AnimationState swingAnimationState = new AnimationState();
    public final AnimationState slamWindupAnimationState = new AnimationState();
    public final AnimationState slamAnimationState = new AnimationState();
    public final AnimationState throwAnimationState = new AnimationState();
    public final AnimationState stunnedAnimationState = new AnimationState();
    public final AnimationState deathAnimationState = new AnimationState();

    private final BossController bossController;
    private CombatState state = CombatState.IDLE;
    private int stateTicks;
    private int swingCooldown;
    private int slamCooldown = 40;
    private int throwCooldown = 30;
    private int disarmTicksRemaining;
    private boolean swingHitDone;
    private boolean punishDamageInProgress;
    private boolean loadedFromSave;
    private boolean configApplied;

    public TrollEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.bossController = new BossController(this, BossEvent.BossBarColor.GREEN);
        this.xpReward = 100;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, WizardingCreatureConfig.DEFAULT_TROLL_HEALTH)
                .add(Attributes.ARMOR, WizardingCreatureConfig.DEFAULT_TROLL_ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, ACTION_IDLE);
        builder.define(DATA_HAS_CLUB, true);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return state == CombatState.IDLE && getTarget() == null && super.canUse();
            }
        });
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public BossController bossController() {
        return bossController;
    }

    public CombatState combatState() {
        return state;
    }

    public boolean hasClub() {
        return entityData.get(DATA_HAS_CLUB);
    }

    public boolean isSlamWindingUp() {
        return state == CombatState.SLAM_WINDUP && hasClub();
    }

    public boolean isStunnedState() {
        return state == CombatState.STUNNED;
    }

    public boolean isEnraged() {
        return getHealth() < getMaxHealth() * (float) WizardingCreatureConfig.trollEnrageHealthFraction();
    }

    public int effectiveSlamInterval() {
        double base = WizardingCreatureConfig.trollSlamIntervalTicks();
        return Math.max(20, (int) Math.round(isEnraged() ? base * (1.0 - WizardingCreatureConfig.trollEnrageCooldownReduction()) : base));
    }

    public int effectiveThrowInterval() {
        double base = WizardingCreatureConfig.trollThrowIntervalTicks();
        return Math.max(20, (int) Math.round(isEnraged() ? base * (1.0 - WizardingCreatureConfig.trollEnrageCooldownReduction()) : base));
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bossController.setBarTitle(getDisplayName());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossController.startSeenByPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossController.stopSeenByPlayer(player);
    }

    @Override
    public void die(DamageSource cause) {
        setAction(ACTION_DEATH);
        bossController.removeAllPlayers();
        super.die(cause);
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        bossController.removeAllPlayers();
        super.onRemoval(reason);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            byte action = entityData.get(DATA_ACTION);
            boolean dying = isDeadOrDying() || action == ACTION_DEATH;
            swingAnimationState.animateWhen(!dying && action == ACTION_SWING, tickCount);
            slamWindupAnimationState.animateWhen(!dying && action == ACTION_SLAM_WINDUP, tickCount);
            slamAnimationState.animateWhen(!dying && action == ACTION_SLAM, tickCount);
            throwAnimationState.animateWhen(!dying && action == ACTION_THROW, tickCount);
            stunnedAnimationState.animateWhen(!dying && action == ACTION_STUNNED, tickCount);
            deathAnimationState.animateWhen(dying, tickCount);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        applyConfigAttributes();
        updateEnrageModifier();
        super.customServerAiStep(level);

        LivingEntity currentTarget = getTarget();
        if (currentTarget != null && (!currentTarget.isAlive()
                || currentTarget.isSpectator()
                || (currentTarget instanceof Player player && player.isCreative())
                || distanceToSqr(currentTarget) > 40.0 * 40.0)) {
            setTarget(null);
            currentTarget = null;
        }

        bossController.tick(this, this::resetCombatState);

        if (swingCooldown > 0) {
            swingCooldown--;
        }
        if (slamCooldown > 0) {
            slamCooldown--;
        }
        if (throwCooldown > 0) {
            throwCooldown--;
        }
        if (disarmTicksRemaining > 0) {
            disarmTicksRemaining--;
            if (disarmTicksRemaining == 0) {
                setHasClub(true);
            }
        }

        switch (state) {
            case STUNNED -> {
                getNavigation().stop();
                setAction(ACTION_STUNNED);
                if (--stateTicks <= 0) {
                    state = CombatState.IDLE;
                    setAction(ACTION_IDLE);
                }
            }
            case SLAM_WINDUP -> {
                getNavigation().stop();
                if (currentTarget != null) {
                    getLookControl().setLookAt(currentTarget, 30.0F, 30.0F);
                }
                setAction(ACTION_SLAM_WINDUP);
                if (--stateTicks <= 0) {
                    performGroundSlam(level);
                    state = CombatState.SLAM_RECOVER;
                    stateTicks = SLAM_RECOVER_TICKS;
                    slamCooldown = effectiveSlamInterval();
                    setAction(ACTION_SLAM);
                }
            }
            case SLAM_RECOVER -> {
                getNavigation().stop();
                setAction(ACTION_SLAM);
                if (--stateTicks <= 0) {
                    state = CombatState.IDLE;
                    setAction(ACTION_IDLE);
                }
            }
            case SWING -> {
                getNavigation().stop();
                if (currentTarget != null) {
                    getLookControl().setLookAt(currentTarget, 30.0F, 30.0F);
                }
                setAction(ACTION_SWING);
                stateTicks--;
                if (!swingHitDone && stateTicks <= SWING_HIT_TICK) {
                    swingHitDone = true;
                    performClubSwing(level);
                }
                if (stateTicks <= 0) {
                    state = CombatState.IDLE;
                    setAction(ACTION_IDLE);
                }
            }
            case THROW_RECOVER -> {
                getNavigation().stop();
                if (currentTarget != null) {
                    getLookControl().setLookAt(currentTarget, 30.0F, 30.0F);
                }
                setAction(ACTION_THROW);
                if (--stateTicks <= 0) {
                    state = CombatState.IDLE;
                    setAction(ACTION_IDLE);
                }
            }
            case IDLE -> {
                setAction(ACTION_IDLE);
                if (currentTarget != null) {
                    getLookControl().setLookAt(currentTarget, 30.0F, 30.0F);
                    double distance = distanceTo(currentTarget);
                    if (hasClub() && slamCooldown <= 0 && distance <= SLAM_TRIGGER_RANGE) {
                        beginSlamWindup();
                    } else if (swingCooldown <= 0 && distance <= WizardingCreatureConfig.trollSwingRange()) {
                        state = CombatState.SWING;
                        stateTicks = SWING_TOTAL_TICKS;
                        swingHitDone = false;
                        swingCooldown = WizardingCreatureConfig.trollSwingIntervalTicks();
                        setAction(ACTION_SWING);
                    } else if (throwCooldown <= 0
                            && distance >= WizardingCreatureConfig.trollThrowMinRange()
                            && distance <= WizardingCreatureConfig.trollThrowMaxRange()
                            && hasLineOfSight(currentTarget)) {
                        performBoulderThrow(level, currentTarget);
                        state = CombatState.THROW_RECOVER;
                        stateTicks = THROW_RECOVER_TICKS;
                        throwCooldown = effectiveThrowInterval();
                        setAction(ACTION_THROW);
                    } else if (distance > 2.2) {
                        getNavigation().moveTo(currentTarget, 1.0);
                    } else {
                        getNavigation().stop();
                    }
                }
            }
        }
    }

    public void beginSlamWindup() {
        getNavigation().stop();
        state = CombatState.SLAM_WINDUP;
        stateTicks = WizardingCreatureConfig.trollSlamWindupTicks();
        setAction(ACTION_SLAM_WINDUP);
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.9F, 0.65F);
        }
    }

    private void performClubSwing(ServerLevel level) {
        double range = WizardingCreatureConfig.trollSwingRange() + 0.5;
        float damage = (float) (WizardingCreatureConfig.trollSwingDamage() * (hasClub() ? 1.0 : 0.5));
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYHeadRot()).normalize();
        Vec3 origin = position();
        AABB box = getBoundingBox().inflate(range);
        List<LivingEntity> victims = level.getEntitiesOfClass(
                LivingEntity.class,
                box,
                candidate -> isHostileTarget(candidate) && distanceTo(candidate) <= range);
        for (LivingEntity victim : victims) {
            Vec3 toVictim = victim.position().subtract(origin).multiply(1.0, 0.0, 1.0);
            double horizDist = toVictim.length();
            if (horizDist > 1.2 && toVictim.scale(1.0 / horizDist).dot(forward) < 0.25) {
                continue;
            }
            victim.hurtServer(level, level.damageSources().mobAttack(this), damage);
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    private void performGroundSlam(ServerLevel level) {
        double radius = WizardingCreatureConfig.trollSlamRadius();
        float damage = (float) WizardingCreatureConfig.trollSlamDamage();
        double radiusSqr = radius * radius;
        Vec3 origin = position();
        AABB box = new AABB(origin, origin).inflate(radius);
        for (LivingEntity victim : level.getEntitiesOfClass(
                LivingEntity.class,
                box,
                candidate -> isHostileTarget(candidate)
                        && candidate.onGround()
                        && candidate.position().distanceToSqr(origin) <= radiusSqr)) {
            victim.hurtServer(level, level.damageSources().mobAttack(this), damage);
            Vec3 push = victim.getDeltaMovement();
            victim.setDeltaMovement(push.x, 0.65, push.z);
            victim.hurtMarked = true;
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 1.1F, 0.7F);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.15, getZ(), 24, radius * 0.45, 0.15, radius * 0.45, 0.03);
    }

    private void performBoulderThrow(ServerLevel level, LivingEntity target) {
        Vec3 origin = getEyePosition().add(0.0, -0.35, 0.0);
        BossProjectileEntity.launch(
                level,
                this,
                origin,
                target.getBoundingBox().getCenter(),
                BossProjectileEntity.Kind.BOULDER,
                (float) WizardingCreatureConfig.trollThrowDamage(),
                BOULDER_SPEED);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.HOSTILE, 1.0F, 0.55F);
    }

    private boolean isHostileTarget(LivingEntity candidate) {
        if (candidate == this || !candidate.isAlive() || candidate.isSpectator()) {
            return false;
        }
        if (candidate instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return candidate == getTarget();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        float adjusted = damage;
        if (state == CombatState.STUNNED
                && !punishDamageInProgress
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            adjusted = (float) (damage * (1.0 + WizardingCreatureConfig.trollStunVulnerabilityBonus()));
        }
        return super.hurtServer(level, source, adjusted);
    }

    @Override
    public boolean interceptSpell(CastContext context) {
        if (state != CombatState.SLAM_WINDUP || !hasClub()) {
            return false;
        }
        ServerLevel level = context.level();
        if (context.spellId().equals(WizardingSpells.WINGARDIUM_LEVIOSA)) {
            slamCooldown = effectiveSlamInterval();
            punishDamageInProgress = true;
            try {
                hurtServer(
                        level,
                        level.damageSources().indirectMagic(context.caster(), context.caster()),
                        (float) WizardingCreatureConfig.trollLevitatePunishDamage());
            } finally {
                punishDamageInProgress = false;
            }
            state = CombatState.STUNNED;
            stateTicks = WizardingCreatureConfig.trollStunTicks();
            setAction(ACTION_STUNNED);
            level.playSound(null, getX(), getEyeY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.0F, 0.85F);
            level.sendParticles(ParticleTypes.CRIT, getX(), getEyeY(), getZ(), 20, 0.5, 0.4, 0.5, 0.15);
            return true;
        }
        if (context.spellId().equals(WizardingSpells.EXPELLIARMUS)) {
            slamCooldown = effectiveSlamInterval();
            disarmTicksRemaining = WizardingCreatureConfig.trollDisarmTicks();
            setHasClub(false);
            state = CombatState.IDLE;
            stateTicks = 0;
            setAction(ACTION_IDLE);
            SpellDamage.hurt(
                    context,
                    context.caster(),
                    this,
                    context.values().power(),
                    MagicDamageTypes.SPELL,
                    0xFF4238,
                    SpellDamage.Options.DEFAULT);
            level.playSound(null, getX(), getEyeY(), getZ(), SoundEvents.ITEM_BREAK.value(), SoundSource.HOSTILE, 1.0F, 0.75F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getEyeY(), getZ(), 18, 0.5, 0.5, 0.5, 0.1);
            return true;
        }
        return false;
    }

    private void resetCombatState() {
        state = CombatState.IDLE;
        stateTicks = 0;
        disarmTicksRemaining = 0;
        setHasClub(true);
        setAction(ACTION_IDLE);
        updateEnrageModifier();
    }

    private void setAction(byte action) {
        if (entityData.get(DATA_ACTION) != action) {
            entityData.set(DATA_ACTION, action);
        }
    }

    private void setHasClub(boolean hasClub) {
        if (entityData.get(DATA_HAS_CLUB) != hasClub) {
            entityData.set(DATA_HAS_CLUB, hasClub);
        }
    }

    private void updateEnrageModifier() {
        AttributeInstance speedAttr = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr == null) {
            return;
        }
        boolean enraged = isEnraged();
        boolean present = speedAttr.hasModifier(ENRAGE_SPEED_ID);
        if (enraged && !present) {
            speedAttr.addTransientModifier(new AttributeModifier(
                    ENRAGE_SPEED_ID,
                    WizardingCreatureConfig.trollEnrageSpeedBonus(),
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        } else if (!enraged && present) {
            speedAttr.removeModifier(ENRAGE_SPEED_ID);
        }
    }

    private void applyConfigAttributes() {
        if (configApplied) {
            return;
        }
        configApplied = true;
        AttributeInstance healthAttr = getAttribute(Attributes.MAX_HEALTH);
        if (healthAttr != null) {
            double configured = WizardingCreatureConfig.trollHealth();
            if (healthAttr.getBaseValue() != configured) {
                healthAttr.setBaseValue(configured);
                if (!loadedFromSave) {
                    setHealth((float) configured);
                } else if (getHealth() > (float) configured) {
                    setHealth((float) configured);
                }
            }
        }
        AttributeInstance armorAttr = getAttribute(Attributes.ARMOR);
        if (armorAttr != null) {
            armorAttr.setBaseValue(WizardingCreatureConfig.trollArmor());
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.RAVAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        bossController.save(output);
        output.putInt("TrollDisarmTicks", disarmTicksRemaining);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        loadedFromSave = true;
        bossController.load(input);
        disarmTicksRemaining = input.getIntOr("TrollDisarmTicks", 0);
        setHasClub(disarmTicksRemaining <= 0);
        bossController.setBarTitle(getDisplayName());
    }
}
