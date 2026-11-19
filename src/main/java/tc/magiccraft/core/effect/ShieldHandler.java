package tc.magiccraft.core.effect;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.entity.SpellBolt;
import tc.magiccraft.core.network.SpellVisualPayload;

/** Makes projectiles and instant spell rays bounce off shielded entities. */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class ShieldHandler {
    private static final Map<UUID, WardBehavior> WARD_BEHAVIORS = new ConcurrentHashMap<>();
    private static final Map<Integer, Long> RECENT_DEFLECTIONS = new ConcurrentHashMap<>();
    private static final long DEFLECT_DEDUP_TICKS = 3L;

    /** Optional talent-driven hooks attached while a defender sustains a ward. */
    public interface WardBehavior {
        default boolean reflectProjectiles() {
            return false;
        }

        default boolean negateExplosionsAndMagic() {
            return false;
        }

        default double meleeReduction() {
            return 0.0;
        }

        default boolean blockDirectMelee() {
            return false;
        }

        default void onBlockHit(
                ServerLevel level,
                LivingEntity defender,
                @Nullable Entity attacker,
                Vec3 hitPos,
                double incomingDamage) {
        }
    }

    private ShieldHandler() {
    }

    public static boolean isShielding(Entity entity) {
        return entity instanceof LivingEntity living && living.hasEffect(MagicEffects.SHIELDED);
    }

    public static void setWardBehavior(LivingEntity defender, WardBehavior behavior) {
        WARD_BEHAVIORS.put(defender.getUUID(), behavior);
    }

    public static void clearWardBehavior(LivingEntity defender) {
        WARD_BEHAVIORS.remove(defender.getUUID());
    }

    public static boolean shouldReflect(Entity entity) {
        WardBehavior behavior = WARD_BEHAVIORS.get(entity.getUUID());
        return isShielding(entity) && behavior != null && behavior.reflectProjectiles();
    }

    /**
     * Deflects an incoming instant ray spell or wand bolt when the target is actively shielded.
     *
     * @return true when the target's Protego ward blocked the hit
     */
    public static boolean tryDeflectRay(ServerLevel level, ServerPlayer attacker, Entity target, Vec3 hitPos, int color) {
        return tryDeflectRay(level, attacker, target, hitPos, color, 0.0);
    }

    public static boolean tryDeflectRay(
            ServerLevel level,
            @Nullable Entity attacker,
            Entity target,
            Vec3 hitPos,
            int color,
            double incomingDamage) {
        if (!isShielding(target)) {
            return false;
        }
        playDeflectEffects(level, target, hitPos, color);
        if (target instanceof LivingEntity defender) {
            WardBehavior behavior = WARD_BEHAVIORS.get(defender.getUUID());
            if (behavior != null) {
                behavior.onBlockHit(level, defender, attacker, hitPos, incomingDamage);
            }
        }
        return true;
    }

    @SubscribeEvent
    static void onProjectileImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target && isShielding(target)) {
            Projectile projectile = event.getProjectile();
            long now = target.level().getGameTime();
            Long last = RECENT_DEFLECTIONS.get(projectile.getId());
            if (last != null && now - last < DEFLECT_DEDUP_TICKS) {
                event.setCanceled(true);
                return;
            }
            RECENT_DEFLECTIONS.put(projectile.getId(), now);
            WardBehavior behavior = WARD_BEHAVIORS.get(target.getUUID());
            Entity originalOwner = projectile.getOwner();
            if (behavior != null && behavior.reflectProjectiles() && projectile instanceof SpellBolt bolt) {
                bolt.reflectFromWard(target);
            } else if (behavior != null && behavior.reflectProjectiles()) {
                reflectVanillaProjectile(projectile, target, originalOwner);
            } else {
                ProjectileDeflection.REVERSE.deflect(projectile, target, target.getRandom());
            }
            event.setCanceled(true);
            if (target.level() instanceof ServerLevel level) {
                playDeflectEffects(level, target, hit.getLocation(), 0x7CE8FF);
                if (behavior != null) {
                    behavior.onBlockHit(level, target, originalOwner, hit.getLocation(), 0.0);
                }
            }
        }
    }

    private static void reflectVanillaProjectile(Projectile projectile, LivingEntity defender, @Nullable Entity originalOwner) {
        Vec3 velocity = projectile.getDeltaMovement();
        double speed = Math.max(0.5, velocity.length());
        Vec3 dir = originalOwner != null && originalOwner.isAlive() && originalOwner.level() == projectile.level()
                ? originalOwner.getBoundingBox().getCenter().subtract(projectile.position()).normalize()
                : (velocity.lengthSqr() > 1.0E-6 ? velocity.normalize().scale(-1.0) : defender.getLookAngle());
        projectile.setOwner(defender);
        projectile.setDeltaMovement(dir.scale(speed));
        projectile.setPos(projectile.position().add(dir.scale(0.35)));
        projectile.needsSync = true;
    }

    @SubscribeEvent
    static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity defender = event.getEntity();
        if (defender.level().isClientSide() || !isShielding(defender)) {
            return;
        }
        WardBehavior behavior = WARD_BEHAVIORS.get(defender.getUUID());
        if (behavior == null) {
            return;
        }
        DamageSource source = event.getSource();
        ServerLevel level = (ServerLevel) defender.level();
        Vec3 hitPos = defender.getBoundingBox().getCenter();
        if (behavior.negateExplosionsAndMagic() && isExplosionOrMagic(source)) {
            double incoming = event.getAmount();
            event.setCanceled(true);
            playDeflectEffects(level, defender, hitPos, 0x7CE8FF);
            behavior.onBlockHit(level, defender, source.getEntity(), hitPos, incoming);
            return;
        }
        boolean isMelee = source.getDirectEntity() instanceof LivingEntity
                && source.isDirect()
                && !source.is(DamageTypeTags.IS_EXPLOSION)
                && !isMagic(source);
        if (isMelee && behavior.blockDirectMelee()) {
            double incoming = event.getAmount();
            event.setCanceled(true);
            playDeflectEffects(level, defender, hitPos, 0x7CE8FF);
            behavior.onBlockHit(level, defender, source.getEntity(), hitPos, incoming);
            return;
        }
        if (isMelee || source.is(DamageTypeTags.IS_EXPLOSION)) {
            double incoming = event.getAmount();
            double reduction = behavior.meleeReduction();
            if (reduction > 0.0) {
                event.setAmount((float) (incoming * Math.max(0.0, 1.0 - reduction)));
                behavior.onBlockHit(level, defender, source.getEntity(), hitPos, incoming);
            }
        }
    }

    @SubscribeEvent
    static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            WARD_BEHAVIORS.remove(event.getEntity().getUUID());
            RECENT_DEFLECTIONS.remove(event.getEntity().getId());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WARD_BEHAVIORS.clear();
        RECENT_DEFLECTIONS.clear();
    }

    private static boolean isExplosionOrMagic(DamageSource source) {
        return source.is(DamageTypeTags.IS_EXPLOSION) || isMagic(source);
    }

    private static boolean isMagic(DamageSource source) {
        return source.is(MagicDamageTypes.SPELL)
                || source.is(MagicDamageTypes.SPELL_FIRE)
                || source.is(DamageTypes.MAGIC)
                || source.is(DamageTypes.INDIRECT_MAGIC);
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
