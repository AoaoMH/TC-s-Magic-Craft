package tc.magiccraft.core.cast;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SpellReactive;

/**
 * Single entry point for spell and wand basic-attack damage and healing: enforces PvP and
 * self-protection, respects Protego wards, rolls spell crits, and clamps healing to max health.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class SpellDamage {
    public static final float CRIT_MULTIPLIER = 1.5F;
    private static final int DEFAULT_EFFECT_COLOR = 0x7CE8FF;
    private static final ThreadLocal<LivingEntity> ACTIVE_HOOK_TARGET = new ThreadLocal<>();
    private static final ThreadLocal<Double> ACTIVE_ARMOR_PIERCE = ThreadLocal.withInitial(() -> 0.0);
    private static final ThreadLocal<Boolean> ACTIVE_NO_KNOCKBACK = ThreadLocal.withInitial(() -> false);

    private SpellDamage() {
    }

    /** How the target's element affinity changed a hit. */
    public enum Affinity {
        NEUTRAL,
        WEAK,
        RESISTED
    }

    public record Result(boolean applied, boolean crit, float finalAmount, Affinity affinity) {
        public Result(boolean applied, boolean crit, float finalAmount) {
            this(applied, crit, finalAmount, Affinity.NEUTRAL);
        }
    }

    public record Options(double extraCritChance, double armorPierceFraction, boolean noKnockback) {
        public static final Options DEFAULT = new Options(0.0, 0.0, false);
        public static final Options NO_KNOCKBACK = new Options(0.0, 0.0, true);

        public Options(double extraCritChance, double armorPierceFraction) {
            this(extraCritChance, armorPierceFraction, false);
        }
    }

    /** Whether {@code caster} is allowed to deal hostile spell damage to {@code target}. */
    public static boolean canHurt(ServerPlayer caster, Entity target) {
        if (target == caster || !(target instanceof LivingEntity)) {
            return false;
        }
        return !(target instanceof Player) || caster.level().isPvpAllowed();
    }

    /**
     * How {@code target}'s entity type reacts to a hit carrying {@code tags}: weak when it is in the
     * weakness tag of any carried element, resisted when in a resistance tag, neutral when both or
     * neither apply.
     */
    public static Affinity affinityOf(Entity target, Set<Identifier> tags) {
        boolean weak = false;
        boolean resists = false;
        for (Identifier tag : tags) {
            weak |= target.is(MagicTags.weakTo(tag));
            resists |= target.is(MagicTags.resists(tag));
        }
        if (weak == resists) {
            return Affinity.NEUTRAL;
        }
        return weak ? Affinity.WEAK : Affinity.RESISTED;
    }

    public static Result hurt(CastContext context, Entity target, double scaledDamage) {
        return hurt(context, context.caster(), target, scaledDamage, MagicDamageTypes.SPELL, DEFAULT_EFFECT_COLOR, Options.DEFAULT);
    }

    public static Result hurt(CastContext context, Entity target, double scaledDamage, ResourceKey<DamageType> damageType) {
        return hurt(context, context.caster(), target, scaledDamage, damageType, DEFAULT_EFFECT_COLOR, Options.DEFAULT);
    }

    public static Result hurt(
            CastContext context,
            @Nullable Entity directEntity,
            Entity target,
            double scaledDamage,
            ResourceKey<DamageType> damageType,
            int color) {
        return hurt(context, directEntity, target, scaledDamage, damageType, color, Options.DEFAULT);
    }

    public static Result hurt(
            CastContext context,
            @Nullable Entity directEntity,
            Entity target,
            double scaledDamage,
            ResourceKey<DamageType> damageType,
            int color,
            Options options) {
        return hurt(context.caster(), directEntity, target, scaledDamage, damageType, color, options, context.tags());
    }

    /**
     * Deals already spell-power-scaled damage to {@code target}, rolling for a 1.5x critical hit
     * and blaming {@code caster}. Does not affect the caster, players with PvP off, or shielded targets.
     */
    public static Result hurt(
            ServerPlayer caster,
            @Nullable Entity directEntity,
            Entity target,
            double scaledDamage,
            ResourceKey<DamageType> damageType,
            int color) {
        return hurt(caster, directEntity, target, scaledDamage, damageType, color, Options.DEFAULT);
    }

    public static Result hurt(
            ServerPlayer caster,
            @Nullable Entity directEntity,
            Entity target,
            double scaledDamage,
            ResourceKey<DamageType> damageType,
            int color,
            Options options) {
        return hurt(caster, directEntity, target, scaledDamage, damageType, color, options, Set.of());
    }

    /**
     * The one place spell damage is decided. {@code tags} are the classification tags the hit
     * carries: element affinity is applied for them first, then a {@link SpellReactive} target may
     * change the amount, and only then is the critical hit rolled.
     */
    public static Result hurt(
            ServerPlayer caster,
            @Nullable Entity directEntity,
            Entity target,
            double scaledDamage,
            ResourceKey<DamageType> damageType,
            int color,
            Options options,
            Set<Identifier> tags) {
        if (scaledDamage <= 0.0 || !canHurt(caster, target)) {
            return new Result(false, false, 0.0F);
        }
        LivingEntity victim = (LivingEntity) target;
        ServerLevel level = caster.level();
        Vec3 hitPos = victim.getBoundingBox().getCenter();
        if (ShieldHandler.tryDeflectRay(level, caster, victim, hitPos, color, scaledDamage)) {
            if (ShieldHandler.shouldReflect(victim) && !ShieldHandler.isShielding(caster)) {
                hurtReflected(victim, caster, scaledDamage, damageType, color, hitPos);
            }
            return new Result(false, false, 0.0F);
        }
        Affinity affinity = affinityOf(victim, tags);
        double amount = scaledDamage * switch (affinity) {
            case WEAK -> MagicCore.SPELL_CONFIG.weaknessMultiplier();
            case RESISTED -> MagicCore.SPELL_CONFIG.resistanceMultiplier();
            case NEUTRAL -> 1.0;
        };
        if (victim instanceof SpellReactive reactive) {
            amount = reactive.modifySpellDamage(caster, tags, amount);
        }
        if (amount <= 0.0) {
            return new Result(false, false, 0.0F, affinity);
        }
        double critChance = Mth.clamp(MagicAttributes.critChance(caster) + options.extraCritChance(), 0.0, 1.0);
        boolean crit = critChance >= 1.0 || (critChance > 0.0 && level.getRandom().nextDouble() < critChance);
        float finalAmount = (float) (crit ? amount * CRIT_MULTIPLIER : amount);
        DamageSource source = level.damageSources().source(damageType, directEntity != null ? directEntity : caster, caster);
        double pierce = Mth.clamp(options.armorPierceFraction(), 0.0, 1.0);
        boolean damaged;
        if (pierce > 0.0 || options.noKnockback()) {
            LivingEntity prevTarget = ACTIVE_HOOK_TARGET.get();
            double prevPierce = ACTIVE_ARMOR_PIERCE.get();
            boolean prevNoKnockback = ACTIVE_NO_KNOCKBACK.get();
            ACTIVE_HOOK_TARGET.set(victim);
            ACTIVE_ARMOR_PIERCE.set(pierce);
            ACTIVE_NO_KNOCKBACK.set(options.noKnockback());
            try {
                damaged = victim.hurtServer(level, source, finalAmount);
            } finally {
                ACTIVE_HOOK_TARGET.set(prevTarget);
                ACTIVE_ARMOR_PIERCE.set(prevPierce);
                ACTIVE_NO_KNOCKBACK.set(prevNoKnockback);
            }
        } else {
            damaged = victim.hurtServer(level, source, finalAmount);
        }
        if (!damaged) {
            return new Result(false, false, 0.0F, affinity);
        }
        if (crit) {
            broadcastCrit(level, caster, victim, hitPos, color);
        }
        if (affinity != Affinity.NEUTRAL) {
            broadcastAffinity(level, caster, victim, hitPos, color, affinity);
        }
        return new Result(true, crit, finalAmount, affinity);
    }

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        double pierce = ACTIVE_ARMOR_PIERCE.get();
        if (pierce > 0.0 && event.getEntity() == ACTIVE_HOOK_TARGET.get()) {
            event.getContainer().addModifier(DamageContainer.Reduction.ARMOR,
                    (container, reduction) -> (float) (reduction * Math.max(0.0, 1.0 - pierce)));
        }
    }

    @SubscribeEvent
    static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (Boolean.TRUE.equals(ACTIVE_NO_KNOCKBACK.get()) && event.getEntity() == ACTIVE_HOOK_TARGET.get()) {
            event.setCanceled(true);
        }
    }

    /** Grants an exact absorption point amount up to the effect ceiling for {@code durationTicks}. */
    public static void grantAbsorption(LivingEntity target, float amount, int durationTicks) {
        if (amount <= 0.0F || durationTicks <= 0 || !target.isAlive()) {
            return;
        }
        int amplifier = Math.max(0, (int) Math.ceil(amount / 4.0F) - 1);
        float prior = target.getAbsorptionAmount();
        target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, durationTicks, amplifier, false, true));
        target.setAbsorptionAmount(Math.min(target.getMaxAbsorption(), Math.max(prior, amount)));
    }

    /**
     * Heals {@code target} by already spell-power-scaled {@code scaledAmount}. Healing never crits,
     * works regardless of PvP settings, and never exceeds the target's maximum health.
     *
     * @return the actual health restored
     */
    public static float heal(ServerPlayer caster, LivingEntity target, double scaledAmount) {
        if (!target.isAlive() || target.isDeadOrDying() || scaledAmount <= 0.0) {
            return 0.0F;
        }
        float before = target.getHealth();
        target.heal((float) scaledAmount);
        return Math.max(0.0F, target.getHealth() - before);
    }

    private static void broadcastAffinity(
            ServerLevel level, ServerPlayer caster, LivingEntity victim, Vec3 hitPos, int color, Affinity affinity) {
        boolean weak = affinity == Affinity.WEAK;
        level.playSound(null, victim.getX(), victim.getY(0.5), victim.getZ(),
                weak ? SoundEvents.TRIDENT_HIT : SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, weak ? 0.8F : 0.45F, weak ? 1.5F : 0.7F);
        SpellVisualPayload.broadcastNearby(
                level,
                hitPos,
                caster.getId(),
                weak ? SpellVisualPayload.Kind.WEAK_HIT : SpellVisualPayload.Kind.RESIST_HIT,
                victim.getId(),
                hitPos,
                color);
    }

    private static void broadcastCrit(ServerLevel level, ServerPlayer caster, LivingEntity victim, Vec3 hitPos, int color) {
        level.playSound(null, victim.getX(), victim.getY(0.5), victim.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.9F, 1.15F);
        level.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 14, 0.3, 0.35, 0.3, 0.18);
        SpellVisualPayload.broadcastNearby(level, hitPos, caster.getId(), SpellVisualPayload.Kind.CRIT_HIT, victim.getId(), hitPos, color);
    }

    /** Applies reflected spell or basic-attack ray damage back onto the original caster. */
    public static void hurtReflected(
            LivingEntity defender,
            ServerPlayer originalCaster,
            double scaledDamage,
            ResourceKey<DamageType> damageType,
            int color,
            Vec3 originPos) {
        if (scaledDamage <= 0.0 || !originalCaster.isAlive() || originalCaster.isSpectator()) {
            return;
        }
        ServerLevel level = originalCaster.level();
        DamageSource source = level.damageSources().source(damageType, defender, defender);
        originalCaster.hurtServer(level, source, (float) scaledDamage);
        SpellVisualPayload.broadcastNearby(
                level,
                originPos,
                defender.getId(),
                SpellVisualPayload.Kind.CHAIN_ARC,
                defender.getId(),
                originalCaster.getBoundingBox().getCenter(),
                color);
    }
}
