package tc.magiccraft.content.wizarding.item;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.content.wizarding.block.MandrakeBlock;
import tc.magiccraft.core.MagicEffects;

/** Thrown screaming mandrake projectile that stuns nearby targets on impact. */
public class ScreamingMandrakeEntity extends ThrowableItemProjectile {
    public static final double STUN_RADIUS = 6.0;
    public static final int STUN_TICKS = 80;

    public ScreamingMandrakeEntity(EntityType<? extends ScreamingMandrakeEntity> type, Level level) {
        super(type, level);
    }

    public ScreamingMandrakeEntity(Level level, LivingEntity owner, ItemStack stack) {
        super(WizardingEntities.SCREAMING_MANDRAKE.get(), owner, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return WizardingItems.SCREAMING_MANDRAKE.get();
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
    protected void onHit(HitResult hitResult) {
        super.onHit(hitResult);
        if (level() instanceof ServerLevel serverLevel) {
            Vec3 origin = hitResult.getLocation();
            serverLevel.playSound(null, origin.x, origin.y, origin.z, SoundEvents.GHAST_SCREAM, SoundSource.NEUTRAL, 1.1F, 1.6F);
            serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, origin.x, origin.y + 0.2, origin.z, 1, 0.0, 0.0, 0.0, 0.0);
            for (LivingEntity target : MandrakeBlock.collectScreamTargets(
                    serverLevel, origin, STUN_RADIUS, getOwner(), false, true)) {
                target.addEffect(new MobEffectInstance(MagicEffects.STUNNED, STUN_TICKS, 0, false, true));
            }
            serverLevel.broadcastEntityEvent(this, (byte) 3);
            discard();
        }
    }
}
