package tc.magiccraft.content.wizarding.spell;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellValues;

/** Accio: dropped items near the caster's line of sight fly to the caster. */
public final class AccioSpell implements RaySpell {
    /** How an item entity moves each tick: gravity first, then the move, then drag. */
    static final double ITEM_GRAVITY = 0.04;
    static final double ITEM_DRAG = 0.98;
    private static final double BLOCKS_PER_TICK = 1.2;
    private static final int MIN_FLIGHT_TICKS = 5;
    private static final int MAX_FLIGHT_TICKS = 12;
    private static final double ARRIVAL_HEIGHT = 0.5;

    @Override
    public SpellValues defaults() {
        return SpellValues.ofSeconds(3.0, 16.0, 0.0, 10);
    }

    @Override
    public double radius() {
        return 2.0;
    }

    @Override
    public boolean canTarget(Entity entity) {
        return entity instanceof ItemEntity;
    }

    @Override
    public void apply(CastContext context, Entity target) {
        if (!(target instanceof ItemEntity item)) {
            return;
        }
        Vec3 offset = context.caster().position().add(0.0, ARRIVAL_HEIGHT, 0.0).subtract(item.position());
        int ticks = Mth.clamp(Mth.ceil(offset.length() / BLOCKS_PER_TICK), MIN_FLIGHT_TICKS, MAX_FLIGHT_TICKS);
        item.setDeltaMovement(launchVelocity(offset, ticks));
        item.setNoPickUpDelay();
        // Items report their motion to clients only once a second unless told to do so now.
        item.hurtMarked = true;
        context.level().playSound(null, item.getX(), item.getY(), item.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.5F, 1.5F);
        context.level().sendParticles(ParticleTypes.ENCHANT, item.getX(), item.getY() + 0.25, item.getZ(), 6, 0.1, 0.1, 0.1, 0.05);
    }

    /**
     * The velocity that carries an item entity across {@code offset} in exactly {@code ticks}
     * ticks of free flight, allowing for the gravity and drag item entities are subject to.
     */
    static Vec3 launchVelocity(Vec3 offset, int ticks) {
        double travelPerSpeed = (1.0 - Math.pow(ITEM_DRAG, ticks)) / (1.0 - ITEM_DRAG);
        double fallen = ITEM_GRAVITY / (1.0 - ITEM_DRAG) * (ticks - ITEM_DRAG * travelPerSpeed);
        return new Vec3(offset.x / travelPerSpeed, (offset.y + fallen) / travelPerSpeed, offset.z / travelPerSpeed);
    }
}
