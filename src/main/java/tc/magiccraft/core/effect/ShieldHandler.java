package tc.magiccraft.core.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.network.SpellVisualPayload;

/** Makes projectiles and instant spell rays bounce off shielded entities. */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class ShieldHandler {
    private ShieldHandler() {
    }

    public static boolean isShielding(Entity entity) {
        return entity instanceof LivingEntity living && living.hasEffect(MagicEffects.SHIELDED);
    }

    /**
     * Deflects an incoming instant ray spell or wand bolt when the target is actively shielded.
     *
     * @return true when the target's Protego ward blocked the hit
     */
    public static boolean tryDeflectRay(ServerLevel level, ServerPlayer attacker, Entity target, Vec3 hitPos, int color) {
        if (!isShielding(target)) {
            return false;
        }
        playDeflectEffects(level, target, hitPos, color);
        return true;
    }

    @SubscribeEvent
    static void onProjectileImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target && isShielding(target)) {
            Projectile projectile = event.getProjectile();
            ProjectileDeflection.REVERSE.deflect(projectile, target, target.getRandom());
            event.setCanceled(true);
            if (target.level() instanceof ServerLevel level) {
                playDeflectEffects(level, target, hit.getLocation(), 0x7CE8FF);
            }
        }
    }

    private static void playDeflectEffects(ServerLevel level, Entity target, Vec3 hitPos, int color) {
        level.playSound(null, target.getX(), target.getY(0.5), target.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, 1.45F);
        level.playSound(null, target.getX(), target.getY(0.5), target.getZ(),
                SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.PLAYERS, 0.9F, 1.6F);
        level.sendParticles(ParticleTypes.END_ROD, hitPos.x, hitPos.y, hitPos.z, 10, 0.25, 0.25, 0.25, 0.08);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, hitPos.x, hitPos.y, hitPos.z, 8, 0.2, 0.2, 0.2, 0.06);
        if (target instanceof ServerPlayer defender) {
            SpellVisualPayload.broadcast(defender, SpellVisualPayload.Kind.DEFLECT_SPARK, -1, hitPos, color);
        }
    }
}
