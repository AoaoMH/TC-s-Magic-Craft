package tc.magiccraft.content.wizarding.spell;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.effect.StunHandler;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.ProjectileSpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Stupefy: the target can neither move nor attack for a few seconds. */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class StupefySpell implements ProjectileSpell {
    public static final Identifier PERK_AFTERSHOCK = TcMagic.id("stupefy/aftershock");
    public static final Identifier PERK_DEEP_SLUMBER = TcMagic.id("stupefy/deep_slumber");
    public static final Identifier PERK_SPLASH_STUN = TcMagic.id("stupefy/splash_stun");
    public static final Identifier PERK_EXPOSE = TcMagic.id("stupefy/expose");
    public static final Identifier PERK_PIERCING_BOLT = TcMagic.id("stupefy/piercing_bolt");
    public static final Identifier PERK_STIFFNESS = TcMagic.id("stupefy/stiffness");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_AFTERSHOCK, PERK_DEEP_SLUMBER, PERK_SPLASH_STUN, PERK_EXPOSE, PERK_PIERCING_BOLT, PERK_STIFFNESS);

    private static final int TRAIL_COLOR = 0xFF2B3A;
    private static final DustParticleOptions STUN_SPARK = new DustParticleOptions(0xFF4B5C, 0.9F);
    private static final double AFTERSHOCK_DAMAGE_SCALE = 1.5;
    private static final double SPLASH_RADIUS = 2.5;
    private static final double EXPOSE_MULTIPLIER = 1.25;
    private static final int STIFFNESS_TICKS = 60;
    private static final int PIERCING_MAX_HITS = 3;

    private static final Identifier MARK_DEEP_SLUMBER = TcMagic.id("stupefy_deep_slumber");
    private static final Identifier MARK_EXPOSE = TcMagic.id("stupefy_expose");
    private static final Identifier MARK_STIFFNESS_PENDING = TcMagic.id("stupefy_stiffness_pending");
    private static final Identifier MARK_AFTERSHOCK_PENDING = TcMagic.id("stupefy_aftershock_pending");

    private record PendingAftershock(UUID casterId, double damage, Set<Identifier> tags) {
    }

    private static final Map<UUID, PendingAftershock> PENDING_AFTERSHOCKS = new ConcurrentHashMap<>();

    static {
        SpellMarks.registerIncomingDamageHandler(MARK_EXPOSE, (event, entry) -> {
            if (event.getEntity().hasEffect(MagicEffects.STUNNED)) {
                event.setAmount((float) (event.getAmount() * entry.value()));
            }
        });
        SpellMarks.registerPostDamageHandler(MARK_DEEP_SLUMBER, (event, entry) -> {
            LivingEntity entity = event.getEntity();
            if (event.getInflictedDamage() > 0.0F && entity.hasEffect(MagicEffects.STUNNED)) {
                SpellMarks.clear(entity, MARK_DEEP_SLUMBER);
                SpellMarks.clear(entity, MARK_EXPOSE);
                entity.removeEffect(MagicEffects.STUNNED);
            }
        });
        StunHandler.registerReleaseHandler(entity -> {
            if (SpellMarks.get(entity, MARK_AFTERSHOCK_PENDING).isPresent()) {
                SpellMarks.clear(entity, MARK_AFTERSHOCK_PENDING);
                PendingAftershock pending = PENDING_AFTERSHOCKS.remove(entity.getUUID());
                if (pending != null && entity.isAlive() && entity.level() instanceof ServerLevel level) {
                    ServerPlayer caster = level.getServer().getPlayerList().getPlayer(pending.casterId());
                    if (caster != null) {
                        entity.invulnerableTime = 0;
                        SpellDamage.hurt(caster, caster, entity, pending.damage(),
                                MagicDamageTypes.SPELL, TRAIL_COLOR, SpellDamage.Options.DEFAULT, pending.tags());
                    }
                }
            } else {
                PENDING_AFTERSHOCKS.remove(entity.getUUID());
            }
            if (SpellMarks.get(entity, MARK_STIFFNESS_PENDING).isPresent()) {
                SpellMarks.clear(entity, MARK_STIFFNESS_PENDING);
                if (entity.isAlive()) {
                    entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STIFFNESS_TICKS, 2, false, true));
                    entity.addEffect(new MobEffectInstance(MagicEffects.STIFFNESS, STIFFNESS_TICKS, 0, false, true));
                }
            }
        });
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(8.0)
                .range(24.0)
                .duration(3.0)
                .scaledPower(4.0)
                .stat(SpellStat.PROJECTILE_SPEED, 3.4)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.CONTROL, SpellTags.COMBAT);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xE0282E;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public int trailColor() {
        return TRAIL_COLOR;
    }

    @Override
    public double speed() {
        return 3.4;
    }

    @Override
    public int maxHits(CastContext context) {
        return context.has(PERK_PIERCING_BOLT) ? PIERCING_MAX_HITS : 1;
    }

    @Override
    public void onHit(CastContext context, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            return;
        }
        SpellDamage.hurt(context, context.caster(), living, context.values().power(), MagicDamageTypes.SPELL, trailColor());
        int baseTicks = context.values().durationTicks();
        int stunTicks = context.has(PERK_DEEP_SLUMBER)
                ? Math.max(1, (int) Math.round(baseTicks * 1.5))
                : baseTicks;
        applyStun(context, living, stunTicks);
        if (context.has(PERK_SPLASH_STUN)) {
            int splashTicks = Math.max(1, stunTicks / 2);
            Vec3 hitCenter = living.getBoundingBox().getCenter();
            double radiusSqr = SPLASH_RADIUS * SPLASH_RADIUS;
            for (LivingEntity other : context.level().getEntitiesOfClass(
                    LivingEntity.class,
                    new AABB(hitCenter, hitCenter).inflate(SPLASH_RADIUS),
                    candidate -> candidate != living && candidate != context.caster()
                            && candidate.isAlive()
                            && !ShieldHandler.isShielding(candidate)
                            && candidate.getBoundingBox().getCenter().distanceToSqr(hitCenter) <= radiusSqr)) {
                applyStun(context, other, splashTicks);
            }
        }
        context.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.75F, 0.75F);
        context.level().sendParticles(STUN_SPARK, target.getX(), target.getY(0.7), target.getZ(), 14, 0.32, 0.38, 0.32, 0.08);
    }

    private static void applyStun(CastContext context, LivingEntity living, int stunTicks) {
        if (!living.isAlive() || !context.canControl(living)) {
            return;
        }
        Vec3 velocity = living.getDeltaMovement();
        living.setDeltaMovement(0.0, Math.min(0.0, velocity.y), 0.0);
        living.hurtMarked = true;
        if (context.has(PERK_DEEP_SLUMBER)) {
            SpellMarks.apply(living, MARK_DEEP_SLUMBER, stunTicks + 5, 1.0, context.caster());
        }
        if (context.has(PERK_EXPOSE)) {
            SpellMarks.apply(living, MARK_EXPOSE, stunTicks + 5, EXPOSE_MULTIPLIER, context.caster());
        }
        if (context.has(PERK_STIFFNESS)) {
            SpellMarks.apply(living, MARK_STIFFNESS_PENDING, stunTicks + 20, 1.0, context.caster());
        }
        if (context.has(PERK_AFTERSHOCK)) {
            double aftershockDamage = context.values().power() * AFTERSHOCK_DAMAGE_SCALE;
            SpellMarks.apply(living, MARK_AFTERSHOCK_PENDING, stunTicks + 5, aftershockDamage, context.caster());
            PENDING_AFTERSHOCKS.put(living.getUUID(), new PendingAftershock(context.caster().getUUID(), aftershockDamage, context.tags()));
        }
        living.addEffect(new MobEffectInstance(MagicEffects.STUNNED, stunTicks, 0, false, true), context.caster());
    }

    @SubscribeEvent
    static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            PENDING_AFTERSHOCKS.remove(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        PENDING_AFTERSHOCKS.clear();
    }
}
