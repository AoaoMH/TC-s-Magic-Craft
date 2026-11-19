package tc.magiccraft.content.wizarding.spell;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * Protego: responsive held ward. Blocks incoming projectiles and instant spell rays only while the
 * trigger key is held, dropping immediately on release with a fast 2-second cooldown.
 */
public final class ProtegoSpell implements SustainedSpell {
    public static final Identifier PERK_REFLECT = TcMagic.id("protego/reflect");
    public static final Identifier PERK_BULWARK = TcMagic.id("protego/bulwark");
    public static final Identifier PERK_WARD_SPEED = TcMagic.id("protego/ward_speed");
    public static final Identifier PERK_SANCTUARY = TcMagic.id("protego/sanctuary");
    public static final Identifier PERK_REPULSE = TcMagic.id("protego/repulse");
    public static final Identifier PERK_LINGERING_WARD = TcMagic.id("protego/lingering_ward");
    public static final Identifier PERK_ABSORBING_WARD = TcMagic.id("protego/absorbing_ward");
    public static final Identifier PERK_PERFECT_PARRY = TcMagic.id("protego/perfect_parry");
    public static final Identifier PERK_OMNI_WARD = TcMagic.id("protego/omni_ward");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_REFLECT, PERK_BULWARK, PERK_WARD_SPEED, PERK_SANCTUARY,
            PERK_REPULSE, PERK_LINGERING_WARD, PERK_ABSORBING_WARD,
            PERK_PERFECT_PARRY, PERK_OMNI_WARD);

    private static final double BULWARK_REDUCTION = 0.80;
    private static final double WARD_SPEED_BONUS = 0.15;
    private static final double SANCTUARY_RADIUS = 3.0;
    private static final double REPULSE_RADIUS = 3.0;
    private static final double REPULSE_PUSH = 1.1;
    private static final double REPULSE_LIFT = 0.35;
    private static final int LINGERING_WARD_TICKS = 40;
    private static final double LINGERING_WARD_DAMAGE_MULTIPLIER = 0.80;
    private static final double ABSORBING_WARD_HEAL = 1.0;
    private static final long PARRY_WINDOW_TICKS = 10L;
    private static final int PARRY_STUN_TICKS = 40;

    private static final Identifier MOD_WARD_SPEED = TcMagic.id("protego_ward_speed");
    private static final Identifier MARK_LINGERING_WARD = TcMagic.id("protego_lingering_ward");

    static {
        SpellMarks.registerIncomingDamageHandler(MARK_LINGERING_WARD, (event, entry) -> {
            if (!event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                event.setAmount((float) (event.getAmount() * entry.value()));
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
                .cooldown(3.0)
                .duration(4.0)
                .power(50.0, SpellStat.Format.PERCENT)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.DEFENSE);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x7FD4FF;
    }

    @Override
    public Optional<Effect> begin(CastContext context) {
        ServerPlayer caster = context.caster();
        int maxDuration = Math.max(40, context.values().durationTicks() + 10);
        caster.addEffect(new MobEffectInstance(MagicEffects.SHIELDED, maxDuration, 0, false, false, true));
        if (context.has(PERK_WARD_SPEED)) {
            AttributeInstance speedAttr = caster.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speedAttr != null && speedAttr.getModifier(MOD_WARD_SPEED) == null) {
                speedAttr.addTransientModifier(new AttributeModifier(
                        MOD_WARD_SPEED, WARD_SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        if (context.has(PERK_REPULSE)) {
            double radiusSqr = REPULSE_RADIUS * REPULSE_RADIUS;
            for (LivingEntity hostile : context.level().getEntitiesOfClass(
                    LivingEntity.class,
                    caster.getBoundingBox().inflate(REPULSE_RADIUS),
                    candidate -> candidate != caster && candidate instanceof Enemy && candidate.isAlive()
                            && candidate.distanceToSqr(caster) <= radiusSqr && context.canControl(candidate))) {
                Vec3 away = hostile.position().subtract(caster.position()).multiply(1.0, 0.0, 1.0);
                Vec3 push = (away.lengthSqr() > 1.0E-6 ? away.normalize() : caster.getLookAngle().multiply(1.0, 0.0, 1.0).normalize())
                        .scale(REPULSE_PUSH);
                hostile.push(push.x, REPULSE_LIFT, push.z);
                hostile.hurtMarked = true;
            }
        }
        ShieldHandler.setWardBehavior(caster, new ProtegoWardBehavior(context, caster));
        context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.45F, 1.75F);
        context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.5F, 1.4F);
        context.level().sendParticles(ParticleTypes.END_ROD, caster.getX(), caster.getY(0.5), caster.getZ(), 10, 0.45, 0.6, 0.45, 0.02);
        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.WARD_START, -1, caster.getEyePosition(), 0x6EEBFF);
        ProtegoEffect effect = new ProtegoEffect(context, caster, maxDuration);
        effect.pulseSanctuary();
        return Optional.of(effect);
    }

    private static boolean isWithinParryWindow(ServerPlayer caster) {
        long elapsed = SpellCasting.activeElapsedTicks(caster, WizardingSpells.PROTEGO);
        return elapsed >= 0L && elapsed <= PARRY_WINDOW_TICKS;
    }

    private static final class ProtegoWardBehavior implements ShieldHandler.WardBehavior {
        private final CastContext context;
        private final ServerPlayer caster;

        private ProtegoWardBehavior(CastContext context, ServerPlayer caster) {
            this.context = context;
            this.caster = caster;
        }

        @Override
        public boolean reflectProjectiles() {
            return context.has(PERK_REFLECT);
        }

        @Override
        public boolean negateExplosionsAndMagic() {
            return context.has(PERK_OMNI_WARD);
        }

        @Override
        public double meleeReduction() {
            double base = Math.max(0.0, Math.min(1.0, context.values().power() / 100.0));
            return context.has(PERK_BULWARK) ? Math.max(BULWARK_REDUCTION, base) : base;
        }

        @Override
        public boolean blockDirectMelee() {
            return context.has(PERK_PERFECT_PARRY) && isWithinParryWindow(caster);
        }

        @Override
        public void onBlockHit(
                ServerLevel level,
                LivingEntity defender,
                @Nullable Entity attacker,
                Vec3 hitPos,
                double incomingDamage) {
            if (context.has(PERK_ABSORBING_WARD)) {
                SpellDamage.heal(caster, caster, context.scaleDamage(ABSORBING_WARD_HEAL));
            }
            if (context.has(PERK_PERFECT_PARRY) && isWithinParryWindow(caster)) {
                SpellCasting.resetCooldown(caster, WizardingSpells.PROTEGO);
                if (attacker instanceof LivingEntity living && living.isAlive() && context.canControl(living)) {
                    living.addEffect(new MobEffectInstance(MagicEffects.STUNNED, PARRY_STUN_TICKS, 0, false, true), caster);
                }
            }
        }
    }

    private static final class ProtegoEffect implements Effect {
        private final CastContext context;
        private final ServerPlayer caster;
        private final int maxDuration;
        private final Set<UUID> sanctuaryAllies = new HashSet<>();

        private ProtegoEffect(CastContext context, ServerPlayer caster, int maxDuration) {
            this.context = context;
            this.caster = caster;
            this.maxDuration = maxDuration;
        }

        @Override
        public boolean tick() {
            if (!caster.hasEffect(MagicEffects.SHIELDED)) {
                caster.addEffect(new MobEffectInstance(MagicEffects.SHIELDED, maxDuration, 0, false, false, true));
            }
            if (context.has(PERK_SANCTUARY)) {
                pulseSanctuary();
            }
            return true;
        }

        private void pulseSanctuary() {
            if (!context.has(PERK_SANCTUARY)) {
                return;
            }
            double radiusSqr = SANCTUARY_RADIUS * SANCTUARY_RADIUS;
            Set<UUID> inRange = new HashSet<>();
            for (ServerPlayer ally : context.level().players()) {
                if (ally == caster || !ally.isAlive() || ally.distanceToSqr(caster) > radiusSqr) {
                    continue;
                }
                inRange.add(ally.getUUID());
                ally.addEffect(new MobEffectInstance(MagicEffects.SHIELDED, 20, 0, false, false, true));
            }
            Iterator<UUID> it = sanctuaryAllies.iterator();
            while (it.hasNext()) {
                UUID oldId = it.next();
                if (!inRange.contains(oldId)) {
                    clearAllyShield(oldId);
                    it.remove();
                }
            }
            sanctuaryAllies.addAll(inRange);
        }

        private void clearAllyShield(UUID allyId) {
            ServerPlayer ally = context.level().getServer().getPlayerList().getPlayer(allyId);
            if (ally != null && !SpellCasting.isActive(ally, WizardingSpells.PROTEGO)) {
                ally.removeEffect(MagicEffects.SHIELDED);
            }
        }

        @Override
        public void end() {
            ShieldHandler.clearWardBehavior(caster);
            caster.removeEffect(MagicEffects.SHIELDED);
            AttributeInstance speedAttr = caster.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speedAttr != null) {
                speedAttr.removeModifier(MOD_WARD_SPEED);
            }
            for (UUID allyId : sanctuaryAllies) {
                clearAllyShield(allyId);
            }
            sanctuaryAllies.clear();
            if (context.has(PERK_LINGERING_WARD) && caster.isAlive()) {
                SpellMarks.apply(caster, MARK_LINGERING_WARD, LINGERING_WARD_TICKS, LINGERING_WARD_DAMAGE_MULTIPLIER, caster);
            }
            context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.35F, 1.8F);
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.WARD_END, -1, caster.getEyePosition(), 0x6EEBFF);
        }
    }
}
