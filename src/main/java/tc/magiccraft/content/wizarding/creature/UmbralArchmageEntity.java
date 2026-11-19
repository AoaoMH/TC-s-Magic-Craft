package tc.magiccraft.content.wizarding.creature;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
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
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.spell.SpellReactive;
import tc.magiccraft.core.spell.SpellTags;

/**
 * Final boss: floating Umbral Archmage with four rotating elemental shields (fire, ice, lightning,
 * arcane), shadow bolt bursts, close-range apparition blinks, interruptible life drain, and
 * Dementor summons at 50% and 25% health.
 */
public class UmbralArchmageEntity extends Monster implements SpellReactive {
    public static final byte ACTION_FLOAT = 0;
    public static final byte ACTION_CAST = 1;
    public static final byte ACTION_CHANNEL = 2;
    public static final byte ACTION_STUNNED = 3;
    public static final byte ACTION_DEATH = 4;

    private static final int BURST_SPACING_TICKS = 5;
    private static final int CAST_ANIM_TICKS = 12;
    private static final double BOLT_SPEED = 1.45;
    private static final double PREFERRED_COMBAT_DISTANCE = 8.0;
    private static final int DRAIN_TICK_INTERVAL = 20;
    private static final DustParticleOptions DRAIN_DUST = new DustParticleOptions(0x9E4DFF, 0.85F);

    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(UmbralArchmageEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> DATA_SHIELD_ELEMENT =
            SynchedEntityData.defineId(UmbralArchmageEntity.class, EntityDataSerializers.STRING);

    public enum ShieldElement {
        FIRE("fire", SpellTags.FIRE, BossEvent.BossBarColor.RED),
        ICE("ice", SpellTags.ICE, BossEvent.BossBarColor.BLUE),
        LIGHTNING("lightning", SpellTags.LIGHTNING, BossEvent.BossBarColor.YELLOW),
        ARCANE("arcane", SpellTags.ARCANE, BossEvent.BossBarColor.PURPLE);

        private final String id;
        private final Identifier tag;
        private final BossEvent.BossBarColor barColor;

        ShieldElement(String id, Identifier tag, BossEvent.BossBarColor barColor) {
            this.id = id;
            this.tag = tag;
            this.barColor = barColor;
        }

        public String id() {
            return id;
        }

        public Identifier tag() {
            return tag;
        }

        public BossEvent.BossBarColor barColor() {
            return barColor;
        }

        public static @Nullable ShieldElement byId(String id) {
            for (ShieldElement element : values()) {
                if (element.id.equals(id)) {
                    return element;
                }
            }
            return null;
        }
    }

    public final AnimationState floatAnimationState = new AnimationState();
    public final AnimationState castAnimationState = new AnimationState();
    public final AnimationState channelAnimationState = new AnimationState();
    public final AnimationState stunnedAnimationState = new AnimationState();
    public final AnimationState deathAnimationState = new AnimationState();

    private final BossController bossController;

    private @Nullable ShieldElement activeShield;
    private @Nullable ShieldElement lastShieldElement;
    private int shieldHits;
    private int shieldTicksRemaining;
    private int shieldPhase;
    private boolean initialShieldDeployed;
    private boolean summoned50;
    private boolean summoned25;
    private int stunTicksRemaining;

    private int boltCooldown = 20;
    private int burstRemaining;
    private int burstStepTimer;
    private int castAnimTicks;
    private int blinkCooldown;
    private int drainCooldown = 60;
    private int drainTicksRemaining;
    private int drainTicksElapsed;
    private @Nullable LivingEntity drainTarget;

    private boolean loadedFromSave;
    private boolean configApplied;

    public UmbralArchmageEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.bossController = new BossController(this, BossEvent.BossBarColor.PURPLE);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
        this.xpReward = 300;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, WizardingCreatureConfig.DEFAULT_ARCHMAGE_HEALTH)
                .add(Attributes.ARMOR, WizardingCreatureConfig.DEFAULT_ARCHMAGE_ARMOR)
                .add(Attributes.FLYING_SPEED, 0.40)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 40.0);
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
        builder.define(DATA_SHIELD_ELEMENT, "");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(4, new WaterAvoidingRandomFlyingGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return stunTicksRemaining <= 0 && getTarget() == null && super.canUse();
            }
        });
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 12.0F));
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
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    public BossController bossController() {
        return bossController;
    }

    public boolean isShieldActive() {
        return activeShield != null;
    }

    public @Nullable ShieldElement activeShieldElement() {
        return activeShield;
    }

    public String syncedShieldElementId() {
        return entityData.get(DATA_SHIELD_ELEMENT);
    }

    public int shieldHits() {
        return shieldHits;
    }

    public int shieldPhase() {
        return shieldPhase;
    }

    public boolean isStunnedState() {
        return stunTicksRemaining > 0;
    }

    public boolean isDraining() {
        return drainTicksRemaining > 0;
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        updateBossBarHeader();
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
            floatAnimationState.animateWhen(!dying && action == ACTION_FLOAT, tickCount);
            castAnimationState.animateWhen(!dying && action == ACTION_CAST, tickCount);
            channelAnimationState.animateWhen(!dying && action == ACTION_CHANNEL, tickCount);
            stunnedAnimationState.animateWhen(!dying && action == ACTION_STUNNED, tickCount);
            deathAnimationState.animateWhen(dying, tickCount);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        applyConfigAttributes();
        if (!initialShieldDeployed && !loadedFromSave) {
            initialShieldDeployed = true;
            deployNextShield();
        }
        super.customServerAiStep(level);

        LivingEntity currentTarget = getTarget();
        if (currentTarget != null && (!currentTarget.isAlive()
                || currentTarget.isSpectator()
                || (currentTarget instanceof Player player && player.isCreative())
                || distanceToSqr(currentTarget) > 48.0 * 48.0)) {
            setTarget(null);
            currentTarget = null;
        }

        bossController.tick(this, this::resetCombatState);
        updatePhases(level);

        if (activeShield != null) {
            shieldTicksRemaining--;
            if (shieldTicksRemaining <= 0) {
                dissipateShield();
            }
        }

        if (boltCooldown > 0) {
            boltCooldown--;
        }
        if (blinkCooldown > 0) {
            blinkCooldown--;
        }
        if (drainCooldown > 0) {
            drainCooldown--;
        }
        if (castAnimTicks > 0) {
            castAnimTicks--;
        }

        if (stunTicksRemaining > 0) {
            stunTicksRemaining--;
            getNavigation().stop();
            setDeltaMovement(getDeltaMovement().scale(0.6));
            setAction(ACTION_STUNNED);
            if (stunTicksRemaining == 0) {
                setAction(ACTION_FLOAT);
            }
            return;
        }

        if (blinkCooldown <= 0 && currentTarget != null) {
            double blinkTrigger = WizardingCreatureConfig.archmageBlinkTriggerRange();
            if (distanceToSqr(currentTarget) <= blinkTrigger * blinkTrigger) {
                if (apparateAway(level, currentTarget)) {
                    blinkCooldown = WizardingCreatureConfig.archmageBlinkIntervalTicks();
                }
            }
        }

        if (drainTicksRemaining > 0) {
            tickLifeDrain(level);
            return;
        }

        if (currentTarget != null) {
            getLookControl().setLookAt(currentTarget, 30.0F, 30.0F);
            maintainHoverAndRange(level, currentTarget);

            if (drainCooldown <= 0
                    && distanceTo(currentTarget) <= WizardingCreatureConfig.archmageDrainRange()
                    && hasLineOfSight(currentTarget)
                    && !ShieldHandler.isShielding(currentTarget)) {
                drainTarget = currentTarget;
                drainTicksRemaining = WizardingCreatureConfig.archmageDrainChannelTicks();
                drainTicksElapsed = 0;
                drainCooldown = WizardingCreatureConfig.archmageDrainIntervalTicks();
                burstRemaining = 0;
                setAction(ACTION_CHANNEL);
                return;
            }

            if (burstRemaining > 0) {
                if (burstStepTimer <= 0) {
                    fireShadowBolt(level, currentTarget);
                    burstRemaining--;
                    burstStepTimer = BURST_SPACING_TICKS;
                    castAnimTicks = CAST_ANIM_TICKS;
                } else {
                    burstStepTimer--;
                }
            } else if (boltCooldown <= 0 && hasLineOfSight(currentTarget)) {
                burstRemaining = WizardingCreatureConfig.archmageBoltBurstCount();
                burstStepTimer = 0;
                boltCooldown = WizardingCreatureConfig.archmageBoltIntervalTicks();
            }
        } else {
            burstRemaining = 0;
        }

        setAction(castAnimTicks > 0 ? ACTION_CAST : ACTION_FLOAT);
    }

    private void maintainHoverAndRange(ServerLevel level, LivingEntity target) {
        double dist = distanceTo(target);
        Vec3 away = position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
        Vec3 radial = away.lengthSqr() > 1.0E-5 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
        double desiredY = findHoverY(level, target.getX() + radial.x * PREFERRED_COMBAT_DISTANCE, target.getY() + 1.2, target.getZ() + radial.z * PREFERRED_COMBAT_DISTANCE);
        if (dist < 6.0) {
            Vec3 dest = position().add(radial.scale(5.0));
            getMoveControl().setWantedPosition(dest.x, desiredY, dest.z, 1.15);
        } else if (dist > 14.0) {
            Vec3 toTarget = target.position().add(radial.scale(PREFERRED_COMBAT_DISTANCE));
            getMoveControl().setWantedPosition(toTarget.x, desiredY, toTarget.z, 1.1);
        } else {
            Vec3 tangent = new Vec3(-radial.z, 0.0, radial.x);
            Vec3 orbit = target.position().add(radial.scale(PREFERRED_COMBAT_DISTANCE)).add(tangent.scale(2.0));
            getMoveControl().setWantedPosition(orbit.x, desiredY, orbit.z, 0.95);
        }
    }

    private double findHoverY(ServerLevel level, double x, double preferredY, double z) {
        BlockPos base = BlockPos.containing(x, preferredY, z);
        for (int dy = 2; dy >= -4; dy--) {
            BlockPos check = base.offset(0, dy, 0);
            if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
                return check.getY() + 2.2;
            }
        }
        return preferredY;
    }

    private void fireShadowBolt(ServerLevel level, LivingEntity target) {
        Vec3 origin = getEyePosition().add(0.0, -0.25, 0.0);
        BossProjectileEntity.launch(
                level,
                this,
                origin,
                target.getBoundingBox().getCenter(),
                BossProjectileEntity.Kind.SHADOW_BOLT,
                (float) WizardingCreatureConfig.archmageBoltDamage(),
                BOLT_SPEED);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 0.9F, 0.7F);
    }

    private boolean apparateAway(ServerLevel level, LivingEntity threat) {
        double minDist = WizardingCreatureConfig.archmageBlinkMinDistance();
        double maxDist = Math.max(minDist, WizardingCreatureConfig.archmageBlinkMaxDistance());
        double minDistSqr = minDist * minDist;
        Vec3 threatPos = threat.position();
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = Mth.lerp(random.nextDouble(), minDist, maxDist);
            double x = threatPos.x + Math.cos(angle) * distance;
            double z = threatPos.z + Math.sin(angle) * distance;
            double y = threatPos.y + 1.2;
            BlockPos footPos = BlockPos.containing(x, y, z);
            for (int dy = -2; dy <= 3; dy++) {
                BlockPos candidate = footPos.offset(0, dy, 0);
                AABB box = getType().getSpawnAABB(candidate.getX() + 0.5, candidate.getY(), candidate.getZ() + 0.5);
                if (level.noCollision(box) && threatPos.distanceToSqr(candidate.getX() + 0.5, candidate.getY(), candidate.getZ() + 0.5) >= minDistSqr) {
                    Vec3 before = position();
                    level.sendParticles(ParticleTypes.PORTAL, before.x, before.y + 1.0, before.z, 20, 0.4, 0.6, 0.4, 0.1);
                    level.playSound(null, before.x, before.y, before.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.9F);
                    teleportTo(candidate.getX() + 0.5, candidate.getY(), candidate.getZ() + 0.5);
                    level.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0, getZ(), 20, 0.4, 0.6, 0.4, 0.1);
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.1F);
                    return true;
                }
            }
        }
        return false;
    }

    private void tickLifeDrain(ServerLevel level) {
        double maxRange = WizardingCreatureConfig.archmageDrainRange() + 2.0;
        if (drainTarget == null
                || !drainTarget.isAlive()
                || drainTarget.isSpectator()
                || (drainTarget instanceof Player player && player.isCreative())
                || distanceToSqr(drainTarget) > maxRange * maxRange
                || !hasLineOfSight(drainTarget)
                || ShieldHandler.isShielding(drainTarget)) {
            interruptLifeDrain();
            return;
        }
        getLookControl().setLookAt(drainTarget, 30.0F, 30.0F);
        getNavigation().stop();
        setAction(ACTION_CHANNEL);
        drainTicksElapsed++;
        drainTicksRemaining--;

        if (drainTicksElapsed % 4 == 0) {
            Vec3 from = getEyePosition();
            Vec3 to = drainTarget.getBoundingBox().getCenter();
            for (int i = 1; i <= 4; i++) {
                Vec3 point = from.lerp(to, i / 5.0);
                level.sendParticles(DRAIN_DUST, point.x, point.y, point.z, 1, 0.03, 0.03, 0.03, 0.0);
            }
        }
        if (drainTicksElapsed % DRAIN_TICK_INTERVAL == 0) {
            float amount = (float) WizardingCreatureConfig.archmageDrainDamagePerSec();
            if (drainTarget.hurtServer(level, level.damageSources().magic(), amount)) {
                heal(amount);
            }
        }
        if (drainTicksRemaining <= 0) {
            interruptLifeDrain();
        }
    }

    private void interruptLifeDrain() {
        drainTicksRemaining = 0;
        drainTicksElapsed = 0;
        drainTarget = null;
        setAction(ACTION_FLOAT);
    }

    private void updatePhases(ServerLevel level) {
        float ratio = getHealth() / Math.max(1.0F, getMaxHealth());
        if (!summoned50 && ratio <= 0.50F) {
            summoned50 = true;
            summonDementors(level);
        }
        if (!summoned25 && ratio <= 0.25F) {
            summoned25 = true;
            summonDementors(level);
        }
        if (activeShield == null) {
            if (shieldPhase < 1 && ratio <= 0.75F) {
                shieldPhase = 1;
                deployNextShield();
            } else if (shieldPhase < 2 && ratio <= 0.50F) {
                shieldPhase = 2;
                deployNextShield();
            } else if (shieldPhase < 3 && ratio <= 0.25F) {
                shieldPhase = 3;
                deployNextShield();
            }
        }
    }

    private void summonDementors(ServerLevel level) {
        int count = WizardingCreatureConfig.archmageSummonCount();
        for (int i = 0; i < count; i++) {
            DementorEntity dementor = WizardingEntities.DEMENTOR.get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (dementor == null) {
                continue;
            }
            double angle = (Math.PI * 2.0 * i / Math.max(1, count)) + random.nextDouble() * 0.5;
            double x = getX() + Math.cos(angle) * 2.5;
            double z = getZ() + Math.sin(angle) * 2.5;
            dementor.snapTo(x, getY() + 0.5, z, getYRot(), 0.0F);
            if (getTarget() != null) {
                dementor.setTarget(getTarget());
            }
            level.addFreshEntity(dementor);
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 0.9F, 0.7F);
    }

    public ShieldElement deployNextShield() {
        List<ShieldElement> choices = Arrays.stream(ShieldElement.values())
                .filter(candidate -> candidate != lastShieldElement)
                .toList();
        ShieldElement chosen = choices.get(random.nextInt(choices.size()));
        activateShield(chosen);
        return chosen;
    }

    public void activateShield(ShieldElement element) {
        this.activeShield = element;
        this.lastShieldElement = element;
        this.shieldHits = 0;
        this.shieldTicksRemaining = WizardingCreatureConfig.archmageShieldDurationTicks();
        entityData.set(DATA_SHIELD_ELEMENT, element.id());
        updateBossBarHeader();
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.0F, 1.2F);
        }
    }

    private void shatterShield(ServerLevel level) {
        activeShield = null;
        shieldHits = 0;
        shieldTicksRemaining = 0;
        entityData.set(DATA_SHIELD_ELEMENT, "");
        updateBossBarHeader();
        interruptLifeDrain();
        burstRemaining = 0;
        stunTicksRemaining = WizardingCreatureConfig.archmageStunTicks();
        setAction(ACTION_STUNNED);
        level.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.1F, 0.85F);
        level.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.0F, 1.1F);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.2, getZ(), 3, 0.4, 0.4, 0.4, 0.0);
    }

    private void dissipateShield() {
        activeShield = null;
        shieldHits = 0;
        shieldTicksRemaining = 0;
        entityData.set(DATA_SHIELD_ELEMENT, "");
        updateBossBarHeader();
    }

    @Override
    public double modifySpellDamage(ServerPlayer caster, Set<Identifier> tags, double damage) {
        if (activeShield == null) {
            return damage;
        }
        if (tags.contains(activeShield.tag()) && level() instanceof ServerLevel serverLevel) {
            shieldHits++;
            serverLevel.playSound(null, getX(), getY() + 1.0, getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.0F, 1.1F + 0.2F * shieldHits);
            serverLevel.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.1, getZ(), 10, 0.4, 0.4, 0.4, 0.05);
            if (shieldHits >= WizardingCreatureConfig.archmageShieldHitsRequired()) {
                shatterShield(serverLevel);
            }
        }
        return 0.0;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (activeShield != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            level.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.75F, 1.4F);
            return false;
        }
        float adjusted = damage;
        if (stunTicksRemaining > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            adjusted = (float) (damage * (1.0 + WizardingCreatureConfig.archmageStunVulnerabilityBonus()));
        }
        boolean hurt = super.hurtServer(level, source, adjusted);
        if (hurt && isAlive()) {
            updatePhases(level);
        }
        return hurt;
    }

    private void resetCombatState() {
        dissipateShield();
        lastShieldElement = null;
        shieldPhase = 0;
        summoned50 = false;
        summoned25 = false;
        stunTicksRemaining = 0;
        burstRemaining = 0;
        interruptLifeDrain();
        setAction(ACTION_FLOAT);
    }

    private void updateBossBarHeader() {
        if (activeShield != null) {
            bossController.setBarTitle(Component.translatable(
                    "entity.tcmagic.umbral_archmage.shielded",
                    getDisplayName(),
                    Component.translatable("spell_tag.tcmagic." + activeShield.id())));
            bossController.setBarColor(activeShield.barColor());
        } else {
            bossController.setBarTitle(getDisplayName());
            bossController.setBarColor(BossEvent.BossBarColor.PURPLE);
        }
    }

    private void setAction(byte action) {
        if (entityData.get(DATA_ACTION) != action) {
            entityData.set(DATA_ACTION, action);
        }
    }

    private void applyConfigAttributes() {
        if (configApplied) {
            return;
        }
        configApplied = true;
        AttributeInstance healthAttr = getAttribute(Attributes.MAX_HEALTH);
        if (healthAttr != null) {
            double configured = WizardingCreatureConfig.archmageHealth();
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
            armorAttr.setBaseValue(WizardingCreatureConfig.archmageArmor());
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        bossController.save(output);
        output.putBoolean("InitialShieldDeployed", initialShieldDeployed);
        output.putInt("ShieldPhase", shieldPhase);
        output.putBoolean("Summoned50", summoned50);
        output.putBoolean("Summoned25", summoned25);
        output.putString("ActiveShield", activeShield != null ? activeShield.id() : "");
        output.putString("LastShield", lastShieldElement != null ? lastShieldElement.id() : "");
        output.putInt("ShieldHits", shieldHits);
        output.putInt("ShieldTicks", shieldTicksRemaining);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        loadedFromSave = true;
        bossController.load(input);
        initialShieldDeployed = input.getBooleanOr("InitialShieldDeployed", true);
        shieldPhase = input.getIntOr("ShieldPhase", 0);
        summoned50 = input.getBooleanOr("Summoned50", false);
        summoned25 = input.getBooleanOr("Summoned25", false);
        activeShield = ShieldElement.byId(input.getStringOr("ActiveShield", ""));
        lastShieldElement = ShieldElement.byId(input.getStringOr("LastShield", ""));
        shieldHits = input.getIntOr("ShieldHits", 0);
        shieldTicksRemaining = input.getIntOr("ShieldTicks", 0);
        entityData.set(DATA_SHIELD_ELEMENT, activeShield != null ? activeShield.id() : "");
        updateBossBarHeader();
    }
}
