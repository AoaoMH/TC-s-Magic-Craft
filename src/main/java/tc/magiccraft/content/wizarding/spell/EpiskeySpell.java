package tc.magiccraft.content.wizarding.spell;

import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Episkey: instant self-heal with optional ally aid, purification, overheal shield, or undead smite. */
public final class EpiskeySpell implements SelfSpell {
    public static final Identifier PERK_AID = TcMagic.id("episkey/aid");
    public static final Identifier PERK_REGEN = TcMagic.id("episkey/regen");
    public static final Identifier PERK_PURIFY = TcMagic.id("episkey/purify");
    public static final Identifier PERK_OVERHEAL = TcMagic.id("episkey/overheal");
    public static final Identifier PERK_DESPERATE_MEND = TcMagic.id("episkey/desperate_mend");
    public static final Identifier PERK_MASS_HEAL = TcMagic.id("episkey/mass_heal");
    public static final Identifier PERK_HOLY_TOUCH = TcMagic.id("episkey/holy_touch");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_AID,
            PERK_REGEN,
            PERK_PURIFY,
            PERK_OVERHEAL,
            PERK_DESPERATE_MEND,
            PERK_MASS_HEAL,
            PERK_HOLY_TOUCH);

    private static final double AID_RANGE = 12.0;
    private static final double AID_HIT_RADIUS = 0.75;
    private static final double MASS_RADIUS = 6.0;
    private static final int REGEN_TICKS = 160;
    private static final int OVERHEAL_TICKS = 400;
    private static final float MAX_OVERHEAL = 8.0F;

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(16.0)
                .scaledPower(8.0)
                .proficiency(12)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.HEALING, SpellTags.UTILITY);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xF78BA5;
    }

    @Override
    public boolean apply(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        LivingEntity primary = resolvePrimaryTarget(context, caster);

        Set<LivingEntity> targets = new LinkedHashSet<>();
        targets.add(primary);
        if (context.has(PERK_MASS_HEAL)) {
            targets.add(caster);
            double radiusSqr = MASS_RADIUS * MASS_RADIUS;
            for (LivingEntity nearby : level.getEntitiesOfClass(
                    LivingEntity.class,
                    caster.getBoundingBox().inflate(MASS_RADIUS),
                    entity -> entity.isAlive() && isFriendlyRecipient(entity)
                            && entity.distanceToSqr(caster) <= radiusSqr)) {
                targets.add(nearby);
            }
        }

        double baseHeal = context.values().power() * (context.has(PERK_REGEN) ? 0.5 : 1.0);
        boolean desperate = context.has(PERK_DESPERATE_MEND);
        for (LivingEntity target : targets) {
            double amount = baseHeal * (desperate && target.getHealth() < target.getMaxHealth() * 0.30F ? 1.5 : 1.0);
            float healed = SpellDamage.heal(caster, target, amount);
            if (context.has(PERK_REGEN)) {
                target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGEN_TICKS, 1, false, true), caster);
            }
            if (context.has(PERK_PURIFY)) {
                target.removeEffect(MobEffects.POISON);
                target.removeEffect(MobEffects.WITHER);
                target.removeEffect(MobEffects.WEAKNESS);
                target.removeEffect(MobEffects.SLOWNESS);
            }
            if (context.has(PERK_OVERHEAL)) {
                double overflow = Math.max(0.0, amount - healed);
                if (overflow > 0.0) {
                    SpellDamage.grantAbsorption(target, (float) Math.min(MAX_OVERHEAL, overflow), OVERHEAL_TICKS);
                }
            }
            level.sendParticles(ParticleTypes.HEART,
                    target.getX(), target.getY() + target.getBbHeight() * 0.7, target.getZ(),
                    6, 0.3, 0.3, 0.3, 0.02);
        }

        if (context.has(PERK_HOLY_TOUCH)) {
            double holyDamage = (baseHeal * (desperate && caster.getHealth() < caster.getMaxHealth() * 0.30F ? 1.5 : 1.0)) * 0.5;
            double radiusSqr = MASS_RADIUS * MASS_RADIUS;
            for (LivingEntity undead : level.getEntitiesOfClass(
                    LivingEntity.class,
                    caster.getBoundingBox().inflate(MASS_RADIUS),
                    entity -> entity.isAlive() && entity.is(EntityTypeTags.UNDEAD)
                            && context.canDamage(entity)
                            && entity.distanceToSqr(caster) <= radiusSqr)) {
                SpellDamage.hurt(context, caster, undead, holyDamage, MagicDamageTypes.SPELL, themeColor());
            }
        }

        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, primary.getBoundingBox().getCenter(), themeColor());
        level.playSound(null, primary.getX(), primary.getY(), primary.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.85F, 1.35F);
        return true;
    }

    private static LivingEntity resolvePrimaryTarget(CastContext context, ServerPlayer caster) {
        if (!context.has(PERK_AID)) {
            return caster;
        }
        RayHitscan.HitscanResult hit = RayHitscan.trace(
                caster,
                AID_RANGE,
                AID_HIT_RADIUS,
                entity -> entity != caster && isFriendlyRecipient(entity));
        return hit.hitEntity() instanceof LivingEntity target ? target : caster;
    }

    private static boolean isFriendlyRecipient(Entity entity) {
        return entity instanceof Player
                || (entity instanceof TamableAnimal tame && tame.isTame())
                || (entity instanceof AbstractHorse horse && horse.isTamed());
    }
}
