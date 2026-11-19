package tc.magiccraft.content.wizarding.creature;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.core.effect.ShieldHandler;

/**
 * Shared boss projectile entity rendered via {@code ThrownItemRenderer}: either a physical boulder
 * (cobblestone) or a magical shadow bolt (echo shard). Protego intercepts and reflects it cleanly.
 */
public class BossProjectileEntity extends ThrowableItemProjectile {
    private static final int MAX_LIFETIME_TICKS = 120;

    public enum Kind {
        BOULDER(Items.COBBLESTONE, false, 0.03),
        SHADOW_BOLT(Items.ECHO_SHARD, true, 0.0);

        private final Item displayItem;
        private final boolean magicDamage;
        private final double gravity;

        Kind(Item displayItem, boolean magicDamage, double gravity) {
            this.displayItem = displayItem;
            this.magicDamage = magicDamage;
            this.gravity = gravity;
        }

        public Item displayItem() {
            return displayItem;
        }

        public boolean isMagicDamage() {
            return magicDamage;
        }

        public double gravity() {
            return gravity;
        }
    }

    private Kind kind = Kind.BOULDER;
    private float damage = 8.0F;

    public BossProjectileEntity(EntityType<? extends BossProjectileEntity> type, Level level) {
        super(type, level);
    }

    private BossProjectileEntity(
            Level level, LivingEntity owner, Vec3 origin, Kind kind, float damage) {
        super(WizardingEntities.BOSS_PROJECTILE.get(), origin.x, origin.y, origin.z, level, new ItemStack(kind.displayItem()));
        setOwner(owner);
        this.kind = kind;
        this.damage = damage;
    }

    public static BossProjectileEntity launch(
            ServerLevel level,
            LivingEntity shooter,
            Vec3 origin,
            Vec3 targetPos,
            Kind kind,
            float damage,
            double speed) {
        BossProjectileEntity projectile = new BossProjectileEntity(level, shooter, origin, kind, damage);
        Vec3 delta = targetPos.subtract(origin);
        double horizontalDist = Math.hypot(delta.x, delta.z);
        double verticalLead = kind.gravity() > 0.0 ? horizontalDist * 0.12 : 0.0;
        Vec3 aim = delta.add(0.0, verticalLead, 0.0);
        if (aim.lengthSqr() < 1.0E-6) {
            aim = shooter.getLookAngle();
        }
        projectile.setDeltaMovement(aim.normalize().scale(speed));
        level.addFreshEntity(projectile);
        return projectile;
    }

    public Kind kind() {
        return kind;
    }

    public boolean isMagicDamage() {
        return kind.isMagicDamage();
    }

    public float damageAmount() {
        return damage;
    }

    @Override
    protected Item getDefaultItem() {
        return kind != null ? kind.displayItem() : Items.COBBLESTONE;
    }

    @Override
    protected double getDefaultGravity() {
        return kind != null ? kind.gravity() : 0.03;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > MAX_LIFETIME_TICKS) {
            discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (!super.canHitEntity(target)) {
            return false;
        }
        Entity owner = getOwner();
        if (owner instanceof UmbralArchmageEntity && target instanceof DementorEntity) {
            return false;
        }
        return true;
    }

    @Override
    protected ProjectileDeflection hitTargetOrDeflectSelf(HitResult result) {
        // ThrowableProjectile#tick still invokes hitTargetOrDeflectSelf even after ShieldHandler
        // cancels ProjectileImpactEvent; skip onHit so Protego deflects without applying impact damage.
        if (result instanceof EntityHitResult hit && ShieldHandler.isShielding(hit.getEntity())) {
            return ProjectileDeflection.REVERSE;
        }
        return super.hitTargetOrDeflectSelf(result);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 3) {
            ItemStack item = getItem();
            ParticleOptions particle = new ItemParticleOption(
                    ParticleTypes.ITEM,
                    ItemStackTemplate.fromNonEmptyStack(item.isEmpty() ? new ItemStack(getDefaultItem()) : item));
            for (int i = 0; i < 8; i++) {
                level().addParticle(particle, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level() instanceof ServerLevel serverLevel && result.getEntity() instanceof LivingEntity target) {
            @Nullable Entity owner = getOwner();
            DamageSource source = kind.isMagicDamage()
                    ? serverLevel.damageSources().indirectMagic(this, owner)
                    : serverLevel.damageSources().thrown(this, owner);
            target.hurtServer(serverLevel, source, damage);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(
                    null,
                    getX(),
                    getY(),
                    getZ(),
                    kind.isMagicDamage() ? SoundEvents.AMETHYST_BLOCK_BREAK : SoundEvents.STONE_BREAK,
                    SoundSource.HOSTILE,
                    0.85F,
                    kind.isMagicDamage() ? 0.85F : 0.75F);
            serverLevel.broadcastEntityEvent(this, (byte) 3);
            discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Kind", kind.name());
        output.putFloat("Damage", damage);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String rawKind = input.getStringOr("Kind", Kind.BOULDER.name());
        try {
            kind = Kind.valueOf(rawKind);
        } catch (IllegalArgumentException ignored) {
            kind = Kind.BOULDER;
        }
        damage = input.getFloatOr("Damage", 8.0F);
        if (getItem().isEmpty()) {
            setItem(new ItemStack(kind.displayItem()));
        }
    }
}
