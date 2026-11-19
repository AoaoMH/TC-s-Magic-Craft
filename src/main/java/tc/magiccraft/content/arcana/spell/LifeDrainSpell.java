package tc.magiccraft.content.arcana.spell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

public final class LifeDrainSpell implements SustainedSpell {
    public static final Identifier PERK_WITHER = TcMagic.id("life_drain/wither");
    public static final Identifier PERK_TRANSFUSE = TcMagic.id("life_drain/transfuse");
    public static final Identifier PERK_SOUL_SIPHON = TcMagic.id("life_drain/soul_siphon");
    public static final Identifier PERK_ENFEEBLE = TcMagic.id("life_drain/enfeeble");
    public static final Identifier PERK_MASS_DRAIN = TcMagic.id("life_drain/mass_drain");
    public static final Identifier PERK_OVERFLOW_CHARGE = TcMagic.id("life_drain/overflow_charge");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_WITHER,
            PERK_TRANSFUSE,
            PERK_SOUL_SIPHON,
            PERK_ENFEEBLE,
            PERK_MASS_DRAIN,
            PERK_OVERFLOW_CHARGE);

    private static final Identifier MARK_ENFEEBLE = TcMagic.id("life_drain_enfeeble");
    private static final Identifier MARK_OVERFLOW_CHARGE = TcMagic.id("life_drain_overflow_charge");
    private static final Identifier MOD_ENFEEBLE_SPEED = TcMagic.id("effect.life_drain_enfeeble_speed");
    private static final ThreadLocal<Boolean> SKIP_OVERFLOW_CONSUME = ThreadLocal.withInitial(() -> false);

    private static final double HIT_RADIUS = 0.55;
    private static final double MASS_DRAIN_RADIUS = 4.0;
    private static final int MASS_DRAIN_MAX_TARGETS = 3;
    private static final double TRANSFUSE_RADIUS = 6.0;
    private static final int WITHER_TICKS = 80;
    private static final int ABSORPTION_TICKS = 200;
    private static final float ABSORPTION_AMOUNT = 6.0F;
    private static final int OVERFLOW_CHARGE_TICKS = 600;
    private static final double MAX_OVERFLOW_BONUS = 10.0;

    static {
        SpellMarks.registerOutgoingDamageHandler(MARK_ENFEEBLE, (event, entry) ->
                event.setAmount((float) (event.getAmount() * entry.value())));
        SpellMarks.registerOutgoingDamageHandler(MARK_OVERFLOW_CHARGE, (event, entry) -> {
            if (Boolean.TRUE.equals(SKIP_OVERFLOW_CONSUME.get())) {
                return;
            }
            if (MagicDamageTypes.isSpellDamage(event.getSource()) && event.getSource().getEntity() != null) {
                event.setAmount(event.getAmount() + (float) entry.value());
                SpellMarks.clear(event.getSource().getEntity(), MARK_OVERFLOW_CHARGE);
            }
        });
    }

    @Override
    public CastForm form() {
        return CastForm.CHANNEL;
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(12.0)
                .range(10.0)
                .duration(4.0)
                .scaledPower(4.0)
                .stat(SpellStat.HEAL_RATIO, 0.50)
                .stat(SpellStat.PULSE_INTERVAL, 0.5)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.COMBAT, SpellTags.HEALING, SpellTags.SHADOW);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xBA2649;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public Optional<Effect> begin(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        RayHitscan.HitscanResult hit = RayHitscan.trace(
                caster,
                context.values().range(),
                HIT_RADIUS,
                entity -> entity instanceof LivingEntity && entity != caster && context.canDamage(entity));
        if (!(hit.hitEntity() instanceof LivingEntity primary)) {
            return Optional.empty();
        }
        List<LivingEntity> targets = new ArrayList<>();
        targets.add(primary);
        if (context.has(PERK_MASS_DRAIN)) {
            Vec3 center = primary.getBoundingBox().getCenter();
            double radiusSqr = MASS_DRAIN_RADIUS * MASS_DRAIN_RADIUS;
            level.getEntitiesOfClass(
                    LivingEntity.class,
                    new AABB(center, center).inflate(MASS_DRAIN_RADIUS),
                    candidate -> candidate != primary && candidate != caster && candidate.isAlive()
                            && context.canDamage(candidate)
                            && candidate.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr)
                    .stream()
                    .sorted(Comparator.comparingDouble(c -> c.getBoundingBox().getCenter().distanceToSqr(center)))
                    .limit(MASS_DRAIN_MAX_TARGETS - 1L)
                    .forEach(targets::add);
        }

        int pulseIntervalTicks = Math.max(1, SpellValues.toTicks(context.values().get(SpellStat.PULSE_INTERVAL)));
        int maxPulses = Math.max(1, context.values().durationTicks() / pulseIntervalTicks);
        double damagePerPulse = context.values().power() * (pulseIntervalTicks / (double) SpellValues.TICKS_PER_SECOND);
        return Optional.of(new ChannelEffect(context, targets, pulseIntervalTicks, maxPulses, damagePerPulse));
    }

    private final class ChannelEffect implements Effect {
        private final CastContext context;
        private final List<LivingEntity> targets;
        private final int pulseIntervalTicks;
        private final int maxPulses;
        private final double damagePerPulse;
        private int ticksElapsed;
        private int pulsesFired;
        private boolean siphonGranted;

        private ChannelEffect(CastContext context, List<LivingEntity> targets, int pulseIntervalTicks, int maxPulses, double damagePerPulse) {
            this.context = context;
            this.targets = new ArrayList<>(targets);
            this.pulseIntervalTicks = pulseIntervalTicks;
            this.maxPulses = maxPulses;
            this.damagePerPulse = damagePerPulse;
        }

        @Override
        public boolean onStarted() {
            if (context.has(PERK_ENFEEBLE)) {
                targets.forEach(target -> applyEnfeeble(target, context.values().durationTicks() + 10, context.caster()));
            }
            pulse();
            return !targets.isEmpty();
        }

        @Override
        public boolean tick() {
            ServerPlayer caster = context.caster();
            Iterator<LivingEntity> it = targets.iterator();
            while (it.hasNext()) {
                LivingEntity target = it.next();
                if (!target.isAlive() || target.isRemoved()) {
                    onTargetDied(target);
                    clearEnfeeble(target);
                    it.remove();
                    continue;
                }
                if (!isInSightAndRange(caster, target, context.values().range())) {
                    clearEnfeeble(target);
                    it.remove();
                }
            }
            if (targets.isEmpty()) {
                return false;
            }
            ticksElapsed++;
            if (ticksElapsed % pulseIntervalTicks == 0 && pulsesFired < maxPulses) {
                pulse();
                if (targets.isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public void end() {
            end(EndReason.INTERRUPTED);
        }

        @Override
        public void end(EndReason reason) {
            for (LivingEntity target : targets) {
                clearEnfeeble(target);
                if (context.has(PERK_WITHER) && target.isAlive() && context.canControl(target)) {
                    target.addEffect(new MobEffectInstance(MobEffects.WITHER, WITHER_TICKS, 0, false, true), context.caster());
                }
            }
            targets.clear();
        }

        private void pulse() {
            pulsesFired++;
            ServerPlayer caster = context.caster();
            ServerLevel level = context.level();
            double healRatio = context.values().get(SpellStat.HEAL_RATIO);

            SKIP_OVERFLOW_CONSUME.set(true);
            try {
                Iterator<LivingEntity> it = targets.iterator();
                while (it.hasNext()) {
                    LivingEntity target = it.next();
                    if (!target.isAlive()) {
                        onTargetDied(target);
                        clearEnfeeble(target);
                        it.remove();
                        continue;
                    }
                    target.invulnerableTime = 0;
                    float beforeHp = target.getHealth();
                    SpellDamage.Result result = SpellDamage.hurt(
                            context, caster, target, damagePerPulse, MagicDamageTypes.SPELL, themeColor(), SpellDamage.Options.NO_KNOCKBACK);
                    SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.CHAIN_ARC, target.getId(), target.getBoundingBox().getCenter(), themeColor());
                    if (!result.applied()) {
                        continue;
                    }
                    double dealt = Math.max(0.0, beforeHp - target.getHealth());
                    double rawHeal = dealt * healRatio;
                    float healed = SpellDamage.heal(caster, caster, rawHeal);
                    double overflow = Math.max(0.0, rawHeal - healed);

                    if (context.has(PERK_OVERFLOW_CHARGE) && overflow > 0.0) {
                        double existing = SpellMarks.get(caster, MARK_OVERFLOW_CHARGE).map(SpellMarks.Entry::value).orElse(0.0);
                        double updated = Math.min(MAX_OVERFLOW_BONUS, existing + overflow);
                        SpellMarks.apply(caster, MARK_OVERFLOW_CHARGE, OVERFLOW_CHARGE_TICKS, updated, caster);
                    }
                    if (context.has(PERK_TRANSFUSE) && healed > 0.0F) {
                        double radiusSqr = TRANSFUSE_RADIUS * TRANSFUSE_RADIUS;
                        for (ServerPlayer ally : level.players()) {
                            if (ally != caster && ally.isAlive() && ally.distanceToSqr(caster) <= radiusSqr) {
                                SpellDamage.heal(caster, ally, healed);
                            }
                        }
                    }
                    if (!target.isAlive() || target.isDeadOrDying()) {
                        onTargetDied(target);
                        clearEnfeeble(target);
                        it.remove();
                    }
                }
            } finally {
                SKIP_OVERFLOW_CONSUME.remove();
            }
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    SoundEvents.PHANTOM_BITE, SoundSource.PLAYERS, 0.55F, 0.7F);
        }

        private void onTargetDied(LivingEntity target) {
            if (!siphonGranted && context.has(PERK_SOUL_SIPHON)) {
                siphonGranted = true;
                SpellDamage.grantAbsorption(context.caster(), ABSORPTION_AMOUNT, ABSORPTION_TICKS);
                SpellCasting.scaleActiveCooldown(context.caster(), context.spellId(), 0.5);
            }
        }
    }

    private static void applyEnfeeble(LivingEntity target, int durationTicks, ServerPlayer caster) {
        if (!target.isAlive()) {
            return;
        }
        SpellMarks.apply(target, MARK_ENFEEBLE, durationTicks, 0.70, caster);
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(MOD_ENFEEBLE_SPEED);
            speed.addTransientModifier(new AttributeModifier(
                    MOD_ENFEEBLE_SPEED, -0.30, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void clearEnfeeble(LivingEntity target) {
        SpellMarks.clear(target, MARK_ENFEEBLE);
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(MOD_ENFEEBLE_SPEED);
        }
    }

    private static boolean isInSightAndRange(ServerPlayer caster, LivingEntity target, double range) {
        if (target.level() != caster.level() || target.distanceToSqr(caster) > range * range) {
            return false;
        }
        HitResult blockHit = caster.level().clip(new ClipContext(
                caster.getEyePosition(),
                target.getBoundingBox().getCenter(),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                caster));
        return blockHit.getType() == HitResult.Type.MISS;
    }
}
