package tc.magiccraft.core.cast;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicDamageTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.MagicParticles;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.entity.SpellBolt;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSlot;
import tc.magiccraft.core.progression.MagicProgress;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.ProjectileSpell;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * The server-side casting pipeline. Every cast is decided here; nothing the client sends can skip
 * a check, because the client never says which spell to cast or whether it is allowed.
 */
public final class SpellCasting {
    private static final double BASIC_HIT_RADIUS = 0.35;
    private static final double NORMAL_VERTICAL_LIFT = 0.12;
    private static final double STRONG_VERTICAL_LIFT = 0.24;
    private static final Map<UUID, Long> BASIC_COOLDOWN_UNTIL = new HashMap<>();
    private static final ThreadLocal<Double> PENDING_COOLDOWN_SCALE = ThreadLocal.withInitial(() -> 1.0);
    private static final ThreadLocal<Long> PENDING_COOLDOWN_OVERRIDE_TICKS = ThreadLocal.withInitial(() -> -1L);
    private static final Map<Identifier, Consumer<ServerPlayer>> TRIGGER_ACTIONS = new ConcurrentHashMap<>();

    private SpellCasting() {
    }

    /** The player pressed the use key with a wand: cast the spell they have selected. */
    public static CastResult pressUse(ServerPlayer player) {
        return castSlot(player, SpellSlot.RIGHT);
    }

    /** The player let go of the use key: a running channel ends. */
    public static void releaseUse(ServerPlayer player) {
        releaseSlot(player, SpellSlot.RIGHT);
    }

    /** Casts whatever spell is bound to the given trigger slot. */
    public static CastResult castSlot(ServerPlayer player, SpellSlot slot) {
        Identifier spellId = MagicData.of(player).spellIn(slot).orElse(null);
        if (WandBasicAttack.ID.equals(spellId)) {
            return castBasic(player);
        }
        return cast(player, spellId, slot);
    }

    /** Ends a running channel if it was started from the given trigger slot. */
    public static void releaseSlot(ServerPlayer player, SpellSlot slot) {
        CastSessions.endChannelForSlot(player, slot);
    }

    public static CastResult cast(ServerPlayer player, @Nullable Identifier spellId) {
        return cast(player, spellId, null);
    }

    /** Runs the full cast validation pipeline without sending failure overlay messages. */
    public static CastResult tryAutoCast(ServerPlayer player, Identifier spellId) {
        return attempt(player, spellId, null);
    }

    public static void registerAction(Identifier actionId, Consumer<ServerPlayer> handler) {
        TRIGGER_ACTIONS.put(actionId, handler);
    }

    public static void triggerAction(Identifier actionId, ServerPlayer player) {
        Consumer<ServerPlayer> handler = TRIGGER_ACTIONS.get(actionId);
        if (handler != null) {
            handler.accept(player);
        }
    }

    private static CastResult cast(ServerPlayer player, @Nullable Identifier spellId, @Nullable SpellSlot slot) {
        CastResult result = attempt(player, spellId, slot);
        if (result.isFailure()) {
            player.sendOverlayMessage(result.message());
        }
        return result;
    }

    public static boolean isActive(ServerPlayer player, Identifier spellId) {
        return CastSessions.isActive(player, spellId);
    }

    public static Optional<CastContext> activeContext(ServerPlayer player, Identifier spellId) {
        return CastSessions.activeContext(player, spellId);
    }

    /** Whether the player has an effect running that makes their wand tip glow. */
    public static boolean lightsWand(ServerPlayer player) {
        return CastSessions.lightsWand(player);
    }

    /** Fires the held wand's innate instantaneous basic cast when left click is not bound to a spell. */
    public static CastResult castBasic(ServerPlayer player) {
        if (!player.isAlive()) {
            return CastResult.NOT_ALIVE;
        }
        if (player.isSpectator()) {
            return CastResult.SPECTATOR;
        }
        ItemStack held = player.getMainHandItem();
        if (!held.is(MagicTags.WANDS)) {
            return CastResult.NO_WAND;
        }
        long now = player.level().getGameTime();
        if (now < BASIC_COOLDOWN_UNTIL.getOrDefault(player.getUUID(), 0L)) {
            return CastResult.ON_COOLDOWN;
        }
        WandBasicAttack attack = WandItem.basicAttack(held);
        Set<Identifier> elements = WandItem.basicAttackElement(held).map(Set::of).orElse(Set.of());
        BASIC_COOLDOWN_UNTIL.put(player.getUUID(), now + attack.cooldownTicks());

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ALLAY_THROW, SoundSource.PLAYERS, 0.45F, attack.pitch());
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35F, attack.pitch() * 1.15F);

        double scaledDamage = attack.damage() * MagicAttributes.spellPower(player);
        if (attack.effect() == WandBasicAttack.BasicAttackEffect.PIERCE) {
            castBasicPierce(player, attack, scaledDamage, elements);
            return CastResult.SUCCESS;
        }

        RayHitscan.HitscanResult hit = RayHitscan.trace(player, attack.range(), BASIC_HIT_RADIUS, entity -> entity instanceof LivingEntity);
        SpellVisualPayload.broadcast(player, SpellVisualPayload.Kind.FLICK_BOLT, -1, hit.hitLocation(), attack.color());
        if (hit.hitEntity() instanceof LivingEntity target) {
            SpellDamage.Result result = SpellDamage.hurt(
                    player, player, target, scaledDamage, MagicDamageTypes.SPELL, attack.color(), SpellDamage.Options.DEFAULT, elements);
            if (result.applied()) {
                applyBasicHitEffects(player, target, hit.eye(), hit.hitLocation(), attack, scaledDamage, elements);
            }
        }
        return CastResult.SUCCESS;
    }

    private static void castBasicPierce(ServerPlayer player, WandBasicAttack attack, double scaledDamage, Set<Identifier> elements) {
        RayHitscan.MultiHitscanResult multi = RayHitscan.traceAll(
                player, attack.range(), BASIC_HIT_RADIUS, entity -> entity instanceof LivingEntity);
        Vec3 boltEnd = multi.end();
        int hitCount = 0;
        for (RayHitscan.EntityHit hit : multi.hits()) {
            if (!(hit.entity() instanceof LivingEntity target)) {
                continue;
            }
            if (ShieldHandler.isShielding(target)) {
                ShieldHandler.tryDeflectRay(player.level(), player, target, hit.point(), attack.color(), scaledDamage);
                if (ShieldHandler.shouldReflect(target) && target instanceof LivingEntity defender && !ShieldHandler.isShielding(player)) {
                    SpellDamage.hurtReflected(defender, player, scaledDamage, MagicDamageTypes.SPELL, attack.color(), hit.point());
                }
                boltEnd = hit.point();
                break;
            }
            if (!SpellDamage.canHurt(player, target)) {
                continue;
            }
            SpellDamage.Result result = SpellDamage.hurt(
                    player, player, target, scaledDamage, MagicDamageTypes.SPELL, attack.color(), SpellDamage.Options.DEFAULT, elements);
            if (result.applied()) {
                applyKnockback(player, target, multi.eye(), hit.point(), attack.knockback(), NORMAL_VERTICAL_LIFT);
                hitCount++;
                if (hitCount >= attack.maxTargets()) {
                    boltEnd = hit.point();
                    break;
                }
            }
        }
        SpellVisualPayload.broadcast(player, SpellVisualPayload.Kind.FLICK_BOLT, -1, boltEnd, attack.color());
    }

    private static void applyBasicHitEffects(
            ServerPlayer caster,
            LivingEntity target,
            Vec3 eye,
            Vec3 hitPos,
            WandBasicAttack attack,
            double scaledDamage,
            Set<Identifier> elements) {
        double verticalLift = attack.effect() == WandBasicAttack.BasicAttackEffect.KNOCKBACK
                ? STRONG_VERTICAL_LIFT
                : NORMAL_VERTICAL_LIFT;
        applyKnockback(caster, target, eye, hitPos, attack.knockback(), verticalLift);
        switch (attack.effect()) {
            case IGNITE -> target.igniteForTicks(attack.effectDurationTicks());
            case SLOWNESS -> target.addEffect(
                    new MobEffectInstance(MobEffects.SLOWNESS, attack.effectDurationTicks(), 1, false, true),
                    caster);
            case CHAIN -> chainBasicAttack(caster, target, attack, scaledDamage, elements);
            case SPLASH -> splashBasicAttack(caster, target, attack, scaledDamage, elements);
            case NONE, KNOCKBACK, PIERCE -> {
            }
        }
    }

    private static void applyKnockback(
            ServerPlayer caster,
            LivingEntity target,
            Vec3 eye,
            Vec3 hitPos,
            double strength,
            double verticalLift) {
        if (strength <= 0.0) {
            return;
        }
        Vec3 push = hitPos.subtract(eye).multiply(1.0, 0.0, 1.0);
        if (push.lengthSqr() <= 1.0E-6) {
            push = caster.getLookAngle().multiply(1.0, 0.0, 1.0);
        }
        if (push.lengthSqr() > 1.0E-6) {
            Vec3 horizontal = push.normalize().scale(strength);
            target.push(horizontal.x, verticalLift, horizontal.z);
            target.hurtMarked = true;
        }
    }

    private static void chainBasicAttack(
            ServerPlayer caster,
            LivingEntity primary,
            WandBasicAttack attack,
            double scaledDamage,
            Set<Identifier> elements) {
        double radius = attack.chainRange();
        if (radius <= 0.0 || attack.chainDamageRatio() <= 0.0) {
            return;
        }
        Vec3 primaryCenter = primary.getBoundingBox().getCenter();
        double radiusSqr = radius * radius;
        primary.level().getEntitiesOfClass(
                        LivingEntity.class,
                        primary.getBoundingBox().inflate(radius),
                        candidate -> candidate != primary
                                && candidate.isAlive()
                                && SpellDamage.canHurt(caster, candidate)
                                && candidate.getBoundingBox().getCenter().distanceToSqr(primaryCenter) <= radiusSqr)
                .stream()
                .min(Comparator.comparingDouble(candidate -> candidate.getBoundingBox().getCenter().distanceToSqr(primaryCenter)))
                .ifPresent(chained -> {
                    SpellDamage.hurt(
                            caster,
                            caster,
                            chained,
                            scaledDamage * attack.chainDamageRatio(),
                            MagicDamageTypes.SPELL,
                            attack.color(),
                            SpellDamage.Options.DEFAULT,
                            elements);
                    SpellVisualPayload.broadcast(
                            caster,
                            SpellVisualPayload.Kind.CHAIN_ARC,
                            primary.getId(),
                            chained.getBoundingBox().getCenter(),
                            attack.color());
                });
    }

    private static void splashBasicAttack(
            ServerPlayer caster,
            LivingEntity primary,
            WandBasicAttack attack,
            double scaledDamage,
            Set<Identifier> elements) {
        double radius = attack.chainRange();
        if (radius <= 0.0 || attack.chainDamageRatio() <= 0.0) {
            return;
        }
        Vec3 primaryCenter = primary.getBoundingBox().getCenter();
        double radiusSqr = radius * radius;
        double splashDamage = scaledDamage * attack.chainDamageRatio();
        for (LivingEntity splashed : primary.level().getEntitiesOfClass(
                LivingEntity.class,
                primary.getBoundingBox().inflate(radius),
                candidate -> candidate != primary
                        && candidate.isAlive()
                        && SpellDamage.canHurt(caster, candidate)
                        && candidate.getBoundingBox().getCenter().distanceToSqr(primaryCenter) <= radiusSqr)) {
            SpellDamage.hurt(
                    caster,
                    caster,
                    splashed,
                    splashDamage,
                    MagicDamageTypes.SPELL,
                    attack.color(),
                    SpellDamage.Options.DEFAULT,
                    elements);
        }
        caster.level().sendParticles(
                new DustParticleOptions(attack.color(), 1.25F),
                primaryCenter.x, primaryCenter.y, primaryCenter.z,
                16, radius * 0.45, 0.25, radius * 0.45, 0.05);
    }

    private static CastResult attempt(ServerPlayer player, @Nullable Identifier spellId, @Nullable SpellSlot slot) {
        if (WandBasicAttack.ID.equals(spellId)) {
            return castBasic(player);
        }
        if (!player.isAlive()) {
            return CastResult.NOT_ALIVE;
        }
        if (player.isSpectator()) {
            return CastResult.SPECTATOR;
        }
        if (!player.getMainHandItem().is(MagicTags.WANDS)) {
            return CastResult.NO_WAND;
        }
        if (spellId == null) {
            return CastResult.NO_SPELL_SELECTED;
        }
        MagicData data = MagicData.of(player);
        if (!data.hasLearned(spellId)) {
            return CastResult.NOT_LEARNED;
        }
        Optional<Spell> registered = MagicRegistries.SPELLS.get(spellId).map(Holder::value);
        if (registered.isEmpty()) {
            return CastResult.UNKNOWN_SPELL;
        }
        if (isActive(player, spellId)) {
            CastSessions.end(player, spellId);
            return CastResult.ENDED;
        }
        if (data.isOnCooldown(spellId, player.level().getGameTime()) && !registered.get().canRecastWhileOnCooldown(player)) {
            return CastResult.ON_COOLDOWN;
        }

        Spell spell = registered.get();
        Map<Identifier, SpellTalents> definitions = SpellTalentsManager.all();
        SpellValues values = TalentProgress.resolveValues(player, spellId, spell, definitions);
        Set<Identifier> perks = TalentProgress.activePerks(data, spellId, definitions);
        Set<Identifier> tags = TalentProgress.effectiveTags(data, spellId, spell, definitions);
        CastContext context = new CastContext(player, spellId, spell, values, perks, tags);
        PENDING_COOLDOWN_SCALE.set(1.0);
        PENDING_COOLDOWN_OVERRIDE_TICKS.set(-1L);
        try {
            switch (spell) {
                case SustainedSpell sustained -> {
                    Optional<SustainedSpell.Effect> effect = sustained.begin(context);
                    if (effect.isEmpty()) {
                        return CastResult.NO_TARGET;
                    }
                    CastSessions.start(slot, context, effect.get());
                    MagicProgress.awardProficiency(player, values.proficiency());
                    if (!effect.get().onStarted()) {
                        CastSessions.end(player, spellId, SustainedSpell.EndReason.INTERRUPTED);
                    }
                }
                case ProjectileSpell projectile -> projectile.launch(context);
                case SelfSpell self -> {
                    if (!self.apply(context)) {
                        return CastResult.NO_TARGET;
                    }
                }
                case RaySpell ray -> {
                    double hitRadius = values.radius() > 0.0
                            ? values.radius()
                            : (values.get(SpellStat.HIT_RADIUS) > 0.0 ? values.get(SpellStat.HIT_RADIUS) : ray.radius());
                    if (ray.target() == RaySpell.Target.ENTITY_OR_BLOCK) {
                        if (!castEntityOrBlock(context, ray)) {
                            return CastResult.NO_TARGET;
                        }
                    } else if (ray.target() == RaySpell.Target.BLOCK) {
                        Vec3 eye = player.getEyePosition();
                        Vec3 maxEnd = eye.add(player.getLookAngle().scale(values.range()));
                        BlockHitResult hit = player.level().clip(
                                new ClipContext(eye, maxEnd, ClipContext.Block.OUTLINE, ray.fluidClip(context), player));
                        boolean applied = hit.getType() == HitResult.Type.BLOCK
                                ? ray.applyBlock(context, hit)
                                : ray.applyMiss(context);
                        if (!applied) {
                            return CastResult.NO_TARGET;
                        }
                        if (ray.beamColor() != 0) {
                            SpellVisualPayload.broadcast(player, SpellVisualPayload.Kind.BEAM, -1, hit.getLocation(), ray.beamColor());
                        }
                    } else if (ray.singleTarget()) {
                        RayHitscan.HitscanResult hit = RayHitscan.trace(
                                player, values.range(), hitRadius, entity -> ray.canTarget(context, entity));
                        Entity target = hit.hitEntity();
                        if (ray.requiresTarget() && target == null) {
                            return CastResult.NO_TARGET;
                        }
                        if (ray.beamColor() != 0) {
                            SpellVisualPayload.broadcast(player, SpellVisualPayload.Kind.BEAM, -1, hit.hitLocation(), ray.beamColor());
                        }
                        if (target != null) {
                            if (ShieldHandler.tryDeflectRay(player.level(), player, target, hit.hitLocation(), ray.beamColor())) {
                                if (ShieldHandler.shouldReflect(target) && target instanceof LivingEntity defender
                                        && !ShieldHandler.isShielding(player)) {
                                    ray.onReflected(context, defender, hit.hitLocation());
                                }
                            } else {
                                boolean eligible = !ray.disruptive() || context.canDamage(target);
                                if (!eligible || !ray.applyTo(context, target)) {
                                    if (ray.requiresTarget()) {
                                        return CastResult.NO_TARGET;
                                    }
                                }
                            }
                        }
                    } else {
                        boolean anyApplied = ray.applyTargets(context, ray.findTargets(context, values.range(), hitRadius));
                        if (ray.requiresTarget() && !anyApplied && !ray.applyFallback(context)) {
                            return CastResult.NO_TARGET;
                        }
                    }
                }
            }
            if (!spell.form().isSustained()) {
                startCooldown(context);
                MagicProgress.awardProficiency(player, values.proficiency());
            }
            announce(context);
            return CastResult.SUCCESS;
        } finally {
            PENDING_COOLDOWN_SCALE.remove();
            PENDING_COOLDOWN_OVERRIDE_TICKS.remove();
        }
    }

    /**
     * Resolves a {@link RaySpell.Target#ENTITY_OR_BLOCK} ray: the nearest unobstructed entity the
     * spell can target wins, otherwise the block under the crosshair, otherwise a miss.
     */
    private static boolean castEntityOrBlock(CastContext context, RaySpell ray) {
        ServerPlayer player = context.caster();
        SpellValues values = context.values();
        double entityRadius = values.get(SpellStat.HIT_RADIUS) > 0.0 ? values.get(SpellStat.HIT_RADIUS) : ray.radius();
        ClipContext.Fluid fluidClip = ray.fluidClip(context);
        RayHitscan.HitscanResult entityHit = RayHitscan.trace(
                player, values.range(), entityRadius, fluidClip, entity -> ray.canTarget(context, entity));
        Entity target = entityHit.hitEntity();
        Vec3 beamEnd = entityHit.hitLocation();
        boolean applied;
        if (target != null) {
            if (ShieldHandler.tryDeflectRay(player.level(), player, target, entityHit.hitLocation(), ray.beamColor())) {
                if (ShieldHandler.shouldReflect(target) && target instanceof LivingEntity defender
                        && !ShieldHandler.isShielding(player)) {
                    ray.onReflected(context, defender, entityHit.hitLocation());
                }
                applied = true;
            } else {
                applied = (!ray.disruptive() || context.canDamage(target)) && ray.applyTo(context, target);
            }
        } else {
            Vec3 eye = player.getEyePosition();
            Vec3 maxEnd = eye.add(player.getLookAngle().scale(values.range()));
            BlockHitResult blockHit = player.level().clip(
                    new ClipContext(eye, maxEnd, ClipContext.Block.OUTLINE, fluidClip, player));
            applied = blockHit.getType() == HitResult.Type.BLOCK ? ray.applyBlock(context, blockHit) : ray.applyMiss(context);
            beamEnd = blockHit.getLocation();
        }
        if (applied && ray.beamColor() != 0) {
            SpellVisualPayload.broadcast(player, SpellVisualPayload.Kind.BEAM, -1, beamEnd, ray.beamColor());
        }
        return applied;
    }

    /** Refunds a fraction (0..1) of the cooldown about to be started by the current cast. */
    public static void refundCurrentCastCooldown(double refundFraction) {
        double clamped = Math.max(0.0, Math.min(1.0, refundFraction));
        PENDING_COOLDOWN_SCALE.set(Math.max(0.0, PENDING_COOLDOWN_SCALE.get() - clamped));
    }

    /** Overrides the cooldown about to be started by the current cast to an exact duration in seconds. */
    public static void overrideCurrentCastCooldownSeconds(double seconds) {
        PENDING_COOLDOWN_OVERRIDE_TICKS.set(Math.max(1L, Math.round(seconds * SpellValues.TICKS_PER_SECOND)));
    }

    /** Scales the cooldown that will start when an active sustained spell ends. */
    public static void scaleActiveCooldown(ServerPlayer player, Identifier spellId, double scale) {
        CastSessions.scaleNextCooldown(player, spellId, scale);
    }

    public static long activeElapsedTicks(ServerPlayer player, Identifier spellId) {
        return CastSessions.activeElapsedTicks(player, spellId);
    }

    /** Clears any running or pending cooldown for {@code spellId} on {@code player}. */
    public static void resetCooldown(ServerPlayer player, Identifier spellId) {
        CastSessions.skipNextCooldown(player, spellId);
        long now = player.level().getGameTime();
        MagicData.update(player, data -> data.withCooldown(spellId, 0L, now));
    }

    static void clearBasicCooldown(UUID playerId) {
        BASIC_COOLDOWN_UNTIL.remove(playerId);
    }

    static void clearAllBasicCooldowns() {
        BASIC_COOLDOWN_UNTIL.clear();
    }

    static void startCooldown(CastContext context) {
        startCooldown(context, PENDING_COOLDOWN_SCALE.get());
    }

    static void startCooldown(CastContext context, double scale) {
        if (scale <= 0.0) {
            return;
        }
        long now = context.level().getGameTime();
        long overrideTicks = PENDING_COOLDOWN_OVERRIDE_TICKS.get();
        long ticks = overrideTicks > 0L
                ? overrideTicks
                : Math.max(1L, Math.round(context.values().cooldownTicks() * scale));
        long end = now + ticks;
        MagicData.update(context.caster(), data -> data.withCooldown(context.spellId(), end, now));
    }

    /** Sound and particles that everyone nearby, including the caster, can perceive. */
    private static void announce(CastContext context) {
        ServerPlayer caster = context.caster();
        Vec3 tip = caster.getEyePosition().add(caster.getLookAngle().scale(0.8));
        context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.6F, 1.4F);
        double baseCooldown = MagicCore.SPELL_CONFIG.values(context.spellId(), context.spell()).get(SpellStat.COOLDOWN);
        int count = glyphCount(baseCooldown);
        ColorParticleOption glyph = ColorParticleOption.create(
                MagicParticles.SPELL_GLYPH.get(),
                0xFF000000 | (context.spell().themeColor() & 0x00FFFFFF));
        context.level().sendParticles(glyph, tip.x, tip.y, tip.z, count, 0.22, 0.18, 0.22, 0.0);
        if (context.spell() instanceof ProjectileSpell projectile) {
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.CAST_FLICK, -1, tip, projectile.trailColor());
        } else if (context.spell() instanceof SelfSpell
                || (context.spell() instanceof RaySpell ray && !ray.singleTarget() && ray.target() != RaySpell.Target.ENTITY_OR_BLOCK)) {
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, tip, context.spell().themeColor());
        }
    }

    /** Number of cast glyphs spawned for a spell given its base cooldown in seconds. */
    public static int glyphCount(double baseCooldownSeconds) {
        return (int) Math.clamp(4L + Math.round(baseCooldownSeconds), 4L, 24L);
    }
}
