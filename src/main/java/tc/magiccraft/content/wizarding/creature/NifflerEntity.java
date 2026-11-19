package tc.magiccraft.content.wizarding.creature;

import java.util.EnumSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.content.wizarding.WizardingTags;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SpellReactive;

/**
 * Friendly treasure-seeking creature with a nine-slot pocket for shiny items. Gold nuggets prompt
 * a 3-second dig followed by a rest cooldown; Wingardium Leviosa shakes its pocket empty.
 */
public class NifflerEntity extends Animal implements SpellReactive {
    public static final int POCKET_SLOTS = 9;
    public static final ResourceKey<LootTable> DIG_LOOT_TABLE =
            ResourceKey.create(Registries.LOOT_TABLE, TcMagic.id("gameplay/niffler_dig"));

    public static final byte ACTION_IDLE = 0;
    public static final byte ACTION_DIG = 1;
    public static final byte ACTION_LIFTED = 2;

    private static final double PICKUP_REACH_SQR = 2.25;
    private static final int LIFTED_REGRAB_COOLDOWN_TICKS = 80;
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(NifflerEntity.class, EntityDataSerializers.BYTE);

    public final AnimationState digAnimationState = new AnimationState();
    public final AnimationState liftedAnimationState = new AnimationState();

    private final NonNullList<ItemStack> pocket = NonNullList.withSize(POCKET_SLOTS, ItemStack.EMPTY);
    private int diggingTicks;
    private int restTicks;
    private int pickupSuppressTicks;
    private boolean levitated;
    private boolean loadedFromSave;
    private boolean configApplied;

    public NifflerEntity(EntityType<? extends Animal> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, WizardingCreatureConfig.DEFAULT_NIFFLER_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, ACTION_IDLE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.35));
        goalSelector.addGoal(2, new CollectShinyItemsGoal(this));
        goalSelector.addGoal(3, new TemptGoal(this, 1.15, stack -> stack.is(WizardingTags.NIFFLER_LOVED), false));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            byte action = entityData.get(DATA_ACTION);
            digAnimationState.animateWhen(action == ACTION_DIG, tickCount);
            liftedAnimationState.animateWhen(action == ACTION_LIFTED, tickCount);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        applyConfigAttributes();
        super.customServerAiStep(level);
        if (pickupSuppressTicks > 0) {
            pickupSuppressTicks--;
        }
        if (restTicks > 0) {
            restTicks--;
        }
        if (levitated && !isNoGravity()) {
            levitated = false;
        }
        if (diggingTicks > 0) {
            getNavigation().stop();
            if (diggingTicks % 5 == 0) {
                BlockState below = level.getBlockState(blockPosition().below());
                if (!below.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below),
                            getX(), getY() + 0.05, getZ(), 4, 0.2, 0.05, 0.2, 0.02);
                }
            }
            diggingTicks--;
            if (diggingTicks == 0) {
                finishDig(level);
            }
        }
        if (pickupSuppressTicks == 0 && diggingTicks == 0 && !levitated) {
            collectNearbyLovedItems(level);
        }
        byte action = levitated || isNoGravity()
                ? ACTION_LIFTED
                : (diggingTicks > 0 ? ACTION_DIG : ACTION_IDLE);
        entityData.set(DATA_ACTION, action);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.GOLD_NUGGET)) {
            if (diggingTicks > 0 || restTicks > 0) {
                return InteractionResult.PASS;
            }
            if (!level().isClientSide()) {
                held.consume(1, player);
                diggingTicks = WizardingCreatureConfig.nifflerDigTicks();
                getNavigation().stop();
                entityData.set(DATA_ACTION, ACTION_DIG);
                playSound(SoundEvents.SNIFFER_DIGGING, 0.7F, 1.4F);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean interceptSpell(CastContext context) {
        if (!context.spellId().equals(WizardingSpells.WINGARDIUM_LEVIOSA)) {
            return false;
        }
        if (!level().isClientSide() && level() instanceof ServerLevel serverLevel) {
            shakePocket(serverLevel);
            levitated = true;
            diggingTicks = 0;
            pickupSuppressTicks = LIFTED_REGRAB_COOLDOWN_TICKS;
            entityData.set(DATA_ACTION, ACTION_LIFTED);
        }
        return false;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        dropPocket(level, false);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canFallInLove() {
        return false;
    }

    @Override
    public boolean canMate(Animal other) {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        ContainerHelper.saveAllItems(output, pocket, false);
        output.putInt("DigTicks", diggingTicks);
        output.putInt("RestTicks", restTicks);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        pocket.clear();
        ContainerHelper.loadAllItems(input, pocket);
        diggingTicks = Math.max(0, input.getIntOr("DigTicks", 0));
        restTicks = Math.max(0, input.getIntOr("RestTicks", 0));
        loadedFromSave = true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.FOX_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.FOX_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.FOX_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.35F;
    }

    public List<ItemStack> pocketView() {
        return List.copyOf(pocket);
    }

    public boolean isDigging() {
        return diggingTicks > 0;
    }

    public boolean isResting() {
        return restTicks > 0;
    }

    public boolean isLifted() {
        return levitated;
    }

    public void shakePocket(ServerLevel level) {
        dropPocket(level, true);
    }

    private void finishDig(ServerLevel level) {
        this.dropFromGiftLootTable(level, DIG_LOOT_TABLE, (serverLevel, stack) -> {
            Vec3 look = getLookAngle();
            ItemEntity dropped = new ItemEntity(
                    serverLevel,
                    getX() + look.x * 0.4,
                    getY() + 0.2,
                    getZ() + look.z * 0.4,
                    stack);
            dropped.setDeltaMovement(look.x * 0.15, 0.22, look.z * 0.15);
            dropped.setPickUpDelay(20);
            serverLevel.addFreshEntity(dropped);
        });
        playSound(SoundEvents.SNIFFER_DROP_SEED, 0.9F, 1.3F);
        pickupSuppressTicks = 60;
        restTicks = WizardingCreatureConfig.nifflerRestTicks();
    }

    private void dropPocket(ServerLevel level, boolean scatter) {
        boolean anyDropped = false;
        for (int i = 0; i < pocket.size(); i++) {
            ItemStack stack = pocket.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            pocket.set(i, ItemStack.EMPTY);
            ItemEntity dropped = new ItemEntity(level, getX(), getY() + 0.25, getZ(), stack);
            if (scatter) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                dropped.setDeltaMovement(Math.cos(angle) * 0.18, 0.25, Math.sin(angle) * 0.18);
                dropped.setPickUpDelay(60);
            } else {
                dropped.setDefaultPickUpDelay();
            }
            level.addFreshEntity(dropped);
            anyDropped = true;
        }
        if (anyDropped && scatter) {
            playSound(SoundEvents.ITEM_PICKUP, 0.9F, 0.7F);
        }
    }

    private void collectNearbyLovedItems(ServerLevel level) {
        List<ItemEntity> nearby = level.getEntitiesOfClass(
                ItemEntity.class,
                getBoundingBox().inflate(1.2, 0.75, 1.2),
                item -> isCollectible(item));
        for (ItemEntity item : nearby) {
            if (distanceToSqr(item) > PICKUP_REACH_SQR) {
                continue;
            }
            ItemStack stack = item.getItem().copy();
            if (!tryAddToPocket(stack)) {
                continue;
            }
            if (stack.isEmpty()) {
                item.discard();
            } else {
                item.setItem(stack);
            }
            playSound(SoundEvents.ITEM_PICKUP, 0.5F, 1.25F);
        }
    }

    private boolean isCollectible(ItemEntity item) {
        return item.isAlive()
                && !item.isRemoved()
                && !item.getItem().isEmpty()
                && item.getItem().is(WizardingTags.NIFFLER_LOVED)
                && canFitInPocket(item.getItem());
    }

    private boolean canFitInPocket(ItemStack incoming) {
        for (ItemStack slot : pocket) {
            if (slot.isEmpty()) {
                return true;
            }
            if (ItemStack.isSameItemSameComponents(slot, incoming) && slot.getCount() < slot.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    private boolean tryAddToPocket(ItemStack incoming) {
        int initial = incoming.getCount();
        for (int i = 0; i < pocket.size() && !incoming.isEmpty(); i++) {
            ItemStack slot = pocket.get(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, incoming) && slot.getCount() < slot.getMaxStackSize()) {
                int transfer = Math.min(incoming.getCount(), slot.getMaxStackSize() - slot.getCount());
                slot.grow(transfer);
                incoming.shrink(transfer);
            }
        }
        for (int i = 0; i < pocket.size() && !incoming.isEmpty(); i++) {
            if (pocket.get(i).isEmpty()) {
                int transfer = Math.min(incoming.getCount(), incoming.getMaxStackSize());
                pocket.set(i, incoming.split(transfer));
            }
        }
        return incoming.getCount() < initial;
    }

    private void applyConfigAttributes() {
        if (configApplied) {
            return;
        }
        configApplied = true;
        AttributeInstance maxHealth = getAttribute(Attributes.MAX_HEALTH);
        double targetHealth = WizardingCreatureConfig.nifflerHealth();
        if (maxHealth != null && maxHealth.getBaseValue() != targetHealth) {
            maxHealth.setBaseValue(targetHealth);
            if (!loadedFromSave) {
                setHealth((float) targetHealth);
            }
        }
    }

    private static final class CollectShinyItemsGoal extends Goal {
        private final NifflerEntity niffler;
        private @Nullable ItemEntity targetItem;

        private CollectShinyItemsGoal(NifflerEntity niffler) {
            this.niffler = niffler;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (niffler.diggingTicks > 0 || niffler.pickupSuppressTicks > 0 || niffler.levitated) {
                return false;
            }
            double range = WizardingCreatureConfig.nifflerPickupRange();
            List<ItemEntity> candidates = niffler.level().getEntitiesOfClass(
                    ItemEntity.class,
                    niffler.getBoundingBox().inflate(range, 3.0, range),
                    niffler::isCollectible);
            ItemEntity closest = null;
            double bestDist = Double.MAX_VALUE;
            for (ItemEntity candidate : candidates) {
                double dist = niffler.distanceToSqr(candidate);
                if (dist <= range * range && dist < bestDist) {
                    bestDist = dist;
                    closest = candidate;
                }
            }
            targetItem = closest;
            return targetItem != null;
        }

        @Override
        public boolean canContinueToUse() {
            return niffler.diggingTicks == 0
                    && niffler.pickupSuppressTicks == 0
                    && !niffler.levitated
                    && targetItem != null
                    && niffler.isCollectible(targetItem)
                    && niffler.distanceToSqr(targetItem) <= WizardingCreatureConfig.nifflerPickupRange()
                            * WizardingCreatureConfig.nifflerPickupRange() * 1.5;
        }

        @Override
        public void tick() {
            if (targetItem != null) {
                niffler.getNavigation().moveTo(targetItem, 1.25);
            }
        }

        @Override
        public void stop() {
            targetItem = null;
            niffler.getNavigation().stop();
        }
    }
}
