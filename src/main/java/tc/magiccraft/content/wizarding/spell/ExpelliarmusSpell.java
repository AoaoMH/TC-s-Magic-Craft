package tc.magiccraft.content.wizarding.spell;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellValues;

/** Expelliarmus: instant disarming ray that knocks whatever the target holds in its main hand to the ground. */
public final class ExpelliarmusSpell implements RaySpell {
    private static final int PICKUP_DELAY_TICKS = 40;
    private static final double TOSS_SPEED = 0.2;
    private static final double TOSS_LIFT = 0.25;

    @Override
    public SpellValues defaults() {
        return SpellValues.ofSeconds(8.0, 24.0, 0.0, 10);
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public double radius() {
        return 0.45;
    }

    @Override
    public boolean singleTarget() {
        return true;
    }

    @Override
    public int beamColor() {
        return 0xFF4238;
    }

    @Override
    public boolean canTarget(Entity entity) {
        return entity instanceof LivingEntity;
    }

    @Override
    public void apply(CastContext context, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            return;
        }
        ItemStack held = living.getMainHandItem();
        if (held.isEmpty()) {
            return;
        }
        living.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        Vec3 away = target.position().subtract(context.caster().position()).multiply(1.0, 0.0, 1.0);
        Vec3 toss = (away.lengthSqr() > 1.0E-6 ? away.normalize().scale(TOSS_SPEED) : Vec3.ZERO).add(0.0, TOSS_LIFT, 0.0);
        ItemEntity drop = new ItemEntity(context.level(), target.getX(), target.getY(0.5), target.getZ(), held, toss.x, toss.y, toss.z);
        drop.setPickUpDelay(PICKUP_DELAY_TICKS);
        context.level().addFreshEntity(drop);
        context.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 1.3F);
        context.level().sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
    }
}
