package tc.magiccraft.content.arcana.spell;

import java.util.Comparator;
import java.util.Optional;
import java.util.Set;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.StunHandler;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

public final class ArcaneMissilesSpell implements SustainedSpell {
    public static final Identifier PERK_SPLIT = TcMagic.id("arcane_missiles/split");
    public static final Identifier PERK_FOCUS = TcMagic.id("arcane_missiles/focus");
    public static final Identifier PERK_ARCANE_CHARGE = TcMagic.id("arcane_missiles/arcane_charge");
    public static final Identifier PERK_CONCUSSIVE_BOLT = TcMagic.id("arcane_missiles/concussive_bolt");
    public static final Identifier PERK_BARRAGE = TcMagic.id("arcane_missiles/barrage");
    public static final Identifier PERK_TORRENT = TcMagic.id("arcane_missiles/torrent");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_SPLIT,
            PERK_FOCUS,
            PERK_ARCANE_CHARGE,
            PERK_CONCUSSIVE_BOLT,
            PERK_BARRAGE,
            PERK_TORRENT);

    private static final double HIT_RADIUS = 0.55;
    private static final double SPLIT_RADIUS = 4.0;
    private static final double TORRENT_RADIUS = 3.0;
    private static final int CHARGE_REDUCE_TICKS = 4;
    private static final int CONCUSSIVE_NO_ATTACK_TICKS = 10;
    private static final int BARRAGE_EXTRA_MISSILES = 6;

    @Override
    public CastForm form() {
        return CastForm.CHANNEL;
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(8.0)
                .range(20.0)
                .duration(3.0)
                .scaledPower(2.0)
                .stat(SpellStat.FIRE_INTERVAL, 0.25)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.COMBAT, SpellTags.ARCANE);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xBD6BFF;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public Optional<Effect> begin(CastContext context) {
        ServerPlayer caster = context.caster();
        RayHitscan.HitscanResult hit = RayHitscan.trace(
                caster,
                context.values().range(),
                HIT_RADIUS,
                entity -> entity instanceof LivingEntity && entity != caster && context.canDamage(entity));
        if (!(hit.hitEntity() instanceof LivingEntity target)) {
            return Optional.empty();
        }
        int intervalTicks = Math.max(1, (int) Math.round(context.values().get(SpellStat.FIRE_INTERVAL) * SpellValues.TICKS_PER_SECOND));
        int maxMissiles = Math.max(1, context.values().durationTicks() / intervalTicks);
        return Optional.of(new ChannelEffect(context, target, intervalTicks, maxMissiles));
    }

    private final class ChannelEffect implements Effect {
        private final CastContext context;
        private final LivingEntity target;
        private final int intervalTicks;
        private final int maxMissiles;
        private int ticksElapsed;
        private int missilesFired;

        private ChannelEffect(CastContext context, LivingEntity target, int intervalTicks, int maxMissiles) {
            this.context = context;
            this.target = target;
            this.intervalTicks = intervalTicks;
            this.maxMissiles = maxMissiles;
        }

        @Override
        public boolean onStarted() {
            fireMissile();
            return target.isAlive();
        }

        @Override
        public boolean tick() {
            ServerPlayer caster = context.caster();
            if (!isTargetValid(caster, target, context.values().range())) {
                return false;
            }
            ticksElapsed++;
            if (ticksElapsed % intervalTicks == 0 && missilesFired < maxMissiles) {
                fireMissile();
            }
            return target.isAlive();
        }

        @Override
        public void end() {
            end(EndReason.INTERRUPTED);
        }

        @Override
        public void end(EndReason reason) {
            if (!target.isAlive() || target.isRemoved()) {
                return;
            }
            if (context.has(PERK_BARRAGE)) {
                for (int i = 0; i < BARRAGE_EXTRA_MISSILES && target.isAlive(); i++) {
                    fireMissile();
                }
            }
            if (context.has(PERK_TORRENT) && reason == EndReason.EXPIRED && target.isAlive()) {
                fireTorrent();
            }
        }

        private void fireMissile() {
            if (!target.isAlive()) {
                return;
            }
            ServerPlayer caster = context.caster();
            ServerLevel level = context.level();
            double focusMultiplier = context.has(PERK_FOCUS) ? 1.0 + Math.min(1.0, missilesFired * 0.10) : 1.0;
            double damage = context.values().power() * focusMultiplier;
            missilesFired++;

            strikeOne(caster, target, damage);
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.35F);

            if (context.has(PERK_SPLIT) && target.isAlive()) {
                Vec3 center = target.getBoundingBox().getCenter();
                double radiusSqr = SPLIT_RADIUS * SPLIT_RADIUS;
                level.getEntitiesOfClass(
                        LivingEntity.class,
                        new AABB(center, center).inflate(SPLIT_RADIUS),
                        candidate -> candidate != target && candidate != caster && candidate.isAlive()
                                && context.canDamage(candidate)
                                && candidate.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr)
                        .stream()
                        .min(Comparator.comparingDouble(c -> c.getBoundingBox().getCenter().distanceToSqr(center)))
                        .ifPresent(splitTarget -> strikeOne(caster, splitTarget, damage));
            }

            if (context.has(PERK_ARCANE_CHARGE)) {
                long now = level.getGameTime();
                MagicData.update(caster, data -> data.withOtherCooldownsReduced(context.spellId(), CHARGE_REDUCE_TICKS, now));
            }
        }

        private void fireTorrent() {
            ServerPlayer caster = context.caster();
            ServerLevel level = context.level();
            double torrentDamage = context.values().power() * 5.0;
            Vec3 center = target.getBoundingBox().getCenter();
            double radiusSqr = TORRENT_RADIUS * TORRENT_RADIUS;
            strikeOne(caster, target, torrentDamage);
            for (LivingEntity nearby : level.getEntitiesOfClass(
                    LivingEntity.class,
                    new AABB(center, center).inflate(TORRENT_RADIUS),
                    candidate -> candidate != target && candidate != caster && candidate.isAlive()
                            && context.canDamage(candidate)
                            && candidate.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr)) {
                strikeOne(caster, nearby, torrentDamage);
            }
        }

        private void strikeOne(ServerPlayer caster, LivingEntity victim, double damage) {
            victim.invulnerableTime = 0;
            SpellDamage.Result result = SpellDamage.hurt(context, caster, victim, damage, MagicDamageTypes.SPELL, themeColor());
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.CHAIN_ARC, victim.getId(), victim.getBoundingBox().getCenter(), themeColor());
            if (result.applied() && context.has(PERK_CONCUSSIVE_BOLT) && victim.isAlive() && context.canControl(victim)) {
                Vec3 push = victim.position().subtract(caster.position());
                Vec3 horizontal = new Vec3(push.x, 0.0, push.z);
                if (horizontal.lengthSqr() > 1.0E-4) {
                    Vec3 dir = horizontal.normalize();
                    victim.setDeltaMovement(dir.x * 0.25, Math.max(victim.getDeltaMovement().y, 0.08), dir.z * 0.25);
                    victim.hurtMarked = true;
                }
                StunHandler.preventAttacks(victim, CONCUSSIVE_NO_ATTACK_TICKS, caster);
            }
        }
    }

    private static boolean isTargetValid(ServerPlayer caster, LivingEntity target, double range) {
        if (!target.isAlive() || target.isRemoved() || target.level() != caster.level()) {
            return false;
        }
        if (target.distanceToSqr(caster) > range * range) {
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
