package tc.magiccraft.content.wizarding.spell;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.RayTargeting;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Expelliarmus: instant disarming ray that knocks whatever the target holds in its main hand to the ground. */
public final class ExpelliarmusSpell implements RaySpell {
    public static final Identifier PERK_SNATCH = TcMagic.id("expelliarmus/snatch");
    public static final Identifier PERK_PRESS_ADVANTAGE = TcMagic.id("expelliarmus/press_advantage");
    public static final Identifier PERK_STRIP_GEAR = TcMagic.id("expelliarmus/strip_gear");
    public static final Identifier PERK_DISARM_IMPACT = TcMagic.id("expelliarmus/disarm_impact");
    public static final Identifier PERK_MOMENTUM_REFUND = TcMagic.id("expelliarmus/momentum_refund");
    public static final Identifier PERK_WEAKEN_TARGET = TcMagic.id("expelliarmus/weaken_target");
    public static final Identifier PERK_CHAIN_DISARM = TcMagic.id("expelliarmus/chain_disarm");
    public static final Identifier PERK_COUNTER_SPELL = TcMagic.id("expelliarmus/counter_spell");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_SNATCH, PERK_PRESS_ADVANTAGE, PERK_STRIP_GEAR, PERK_DISARM_IMPACT,
            PERK_MOMENTUM_REFUND, PERK_WEAKEN_TARGET, PERK_CHAIN_DISARM, PERK_COUNTER_SPELL);

    private static final int PICKUP_DELAY_TICKS = 40;
    private static final double TOSS_SPEED = 0.2;
    private static final double TOSS_LIFT = 0.25;
    private static final double SNATCH_BLOCKS_PER_TICK = 1.4;
    private static final double CHAIN_RADIUS = 6.0;
    private static final int MAX_EXTRA_CHAINS = 2;
    private static final int STAGGER_TICKS = 20;
    private static final double PRESS_ADVANTAGE_KNOCKBACK = 0.9;
    private static final double DISARM_IMPACT_DAMAGE = 6.0;
    private static final int DISARM_IMPACT_STUN_TICKS = 20;
    private static final int COUNTER_STUN_TICKS = 40;
    private static final int WEAKEN_DURATION_TICKS = 100;
    private static final double WEAKEN_DAMAGE_MULTIPLIER = 0.70;
    private static final double MOMENTUM_REFUND_FRACTION = 0.30;

    private static final Identifier MARK_WEAKENED = TcMagic.id("expelliarmus_weakened");

    static {
        SpellMarks.registerOutgoingDamageHandler(MARK_WEAKENED, (event, entry) ->
                event.setAmount((float) (event.getAmount() * entry.value())));
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(6.0)
                .range(24.0)
                .scaledPower(5.0)
                .stat(SpellStat.HIT_RADIUS, 0.45)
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
        return 0xFF7A3D;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public double radius() {
        return 0.45;
    }

    @Override
    public boolean singleTarget() {
        return true;
    }

    @Override
    public int beamColor() {
        return 0xFF4238;
    }

    @Override
    public boolean canTarget(Entity entity) {
        return entity instanceof LivingEntity;
    }

    @Override
    public void apply(CastContext context, Entity target) {
        if (!(target instanceof LivingEntity primary)) {
            return;
        }
        boolean disarmedAny = applyToOne(context, context.caster(), primary);
        if (context.has(PERK_CHAIN_DISARM)) {
            Set<Integer> visited = new HashSet<>();
            visited.add(primary.getId());
            LivingEntity current = primary;
            for (int hop = 0; hop < MAX_EXTRA_CHAINS; hop++) {
                LivingEntity next = findNextChainTarget(context, current, visited);
                if (next == null) {
                    break;
                }
                visited.add(next.getId());
                Vec3 hitPos = next.getBoundingBox().getCenter();
                if (ShieldHandler.tryDeflectRay(context.level(), context.caster(), next, hitPos, beamColor())) {
                    if (ShieldHandler.shouldReflect(next) && !ShieldHandler.isShielding(context.caster())) {
                        onReflected(context, next, hitPos);
                    }
                    break;
                }
                SpellVisualPayload.broadcast(context.caster(), SpellVisualPayload.Kind.CHAIN_ARC,
                        current.getId(), hitPos, beamColor());
                disarmedAny |= applyToOne(context, context.caster(), next);
                current = next;
            }
        }
        if (disarmedAny && context.has(PERK_MOMENTUM_REFUND)) {
            SpellCasting.refundCurrentCastCooldown(MOMENTUM_REFUND_FRACTION);
        }
    }

    @Override
    public void onReflected(CastContext originalContext, LivingEntity defender, Vec3 hitPos) {
        ServerPlayer originalCaster = originalContext.caster();
        if (originalCaster.isAlive() && !ShieldHandler.isShielding(originalCaster)) {
            applyToOne(originalContext, defender, originalCaster);
        }
    }

    private boolean applyToOne(CastContext context, LivingEntity sourceCaster, LivingEntity living) {
        boolean wasUsingItem = living.isUsingItem() || living.isBlocking();
        boolean mainHandEmpty = living.getMainHandItem().isEmpty();
        double damage = context.values().power()
                * (mainHandEmpty && context.has(PERK_PRESS_ADVANTAGE) ? 2.0 : 1.0);
        if (sourceCaster instanceof ServerPlayer casterPlayer) {
            SpellDamage.hurt(casterPlayer, sourceCaster, living, damage,
                    MagicDamageTypes.SPELL, beamColor(), SpellDamage.Options.DEFAULT, context.tags());
        }
        if (!living.isAlive() || !context.canControl(living)) {
            return false;
        }
        List<EquipmentSlot> slots = context.has(PERK_STRIP_GEAR)
                ? List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD)
                : List.of(EquipmentSlot.MAINHAND);
        boolean disarmed = false;
        for (EquipmentSlot slot : slots) {
            ItemStack stack = living.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                living.setItemSlot(slot, ItemStack.EMPTY);
                spawnDisarmedDrop(context, sourceCaster, living, stack);
                disarmed = true;
            }
        }
        if (mainHandEmpty) {
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STAGGER_TICKS, 2, false, true), sourceCaster);
            if (context.has(PERK_PRESS_ADVANTAGE)) {
                Vec3 away = living.position().subtract(sourceCaster.position()).multiply(1.0, 0.0, 1.0);
                Vec3 dir = away.lengthSqr() > 1.0E-4
                        ? away.normalize()
                        : sourceCaster.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
                living.setDeltaMovement(dir.x * PRESS_ADVANTAGE_KNOCKBACK,
                        Math.max(living.getDeltaMovement().y, 0.25),
                        dir.z * PRESS_ADVANTAGE_KNOCKBACK);
                living.hurtMarked = true;
            }
        }
        if (disarmed) {
            if (context.has(PERK_DISARM_IMPACT) && sourceCaster instanceof ServerPlayer casterPlayer) {
                living.invulnerableTime = 0;
                SpellDamage.hurt(casterPlayer, sourceCaster, living, context.scaleDamage(DISARM_IMPACT_DAMAGE),
                        MagicDamageTypes.SPELL, beamColor(), SpellDamage.Options.DEFAULT, context.tags());
                living.addEffect(new MobEffectInstance(MagicEffects.STUNNED, DISARM_IMPACT_STUN_TICKS, 0, false, true), sourceCaster);
            }
            if (context.has(PERK_WEAKEN_TARGET)) {
                SpellMarks.apply(living, MARK_WEAKENED, WEAKEN_DURATION_TICKS, WEAKEN_DAMAGE_MULTIPLIER, sourceCaster);
            }
            context.level().playSound(null, living.getX(), living.getY(), living.getZ(),
                    SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 1.3F);
            context.level().sendParticles(ParticleTypes.ENCHANTED_HIT, living.getX(), living.getY(0.6), living.getZ(),
                    12, 0.3, 0.3, 0.3, 0.1);
        }
        if (wasUsingItem && context.has(PERK_COUNTER_SPELL)) {
            living.addEffect(new MobEffectInstance(MagicEffects.STUNNED, COUNTER_STUN_TICKS, 0, false, true), sourceCaster);
            if (sourceCaster == context.caster()) {
                SpellCasting.refundCurrentCastCooldown(1.0);
            }
        }
        return disarmed;
    }

    private static void spawnDisarmedDrop(CastContext context, LivingEntity sourceCaster, LivingEntity living, ItemStack stack) {
        ItemEntity drop;
        if (context.has(PERK_SNATCH) && sourceCaster == context.caster()) {
            drop = new ItemEntity(context.level(), living.getX(), living.getY(0.5), living.getZ(), stack, 0.0, 0.0, 0.0);
            RayTargeting.pullToward(
                    drop,
                    sourceCaster.position().add(0.0, 0.5, 0.0),
                    SNATCH_BLOCKS_PER_TICK,
                    4,
                    12,
                    RayTargeting.ITEM_GRAVITY,
                    RayTargeting.AIR_DRAG);
            drop.setNoPickUpDelay();
            drop.hurtMarked = true;
        } else {
            Vec3 away = living.position().subtract(sourceCaster.position()).multiply(1.0, 0.0, 1.0);
            Vec3 toss = (away.lengthSqr() > 1.0E-6 ? away.normalize().scale(TOSS_SPEED) : Vec3.ZERO).add(0.0, TOSS_LIFT, 0.0);
            drop = new ItemEntity(context.level(), living.getX(), living.getY(0.5), living.getZ(), stack, toss.x, toss.y, toss.z);
            drop.setPickUpDelay(PICKUP_DELAY_TICKS);
        }
        context.level().addFreshEntity(drop);
    }

    private static LivingEntity findNextChainTarget(CastContext context, LivingEntity from, Set<Integer> visited) {
        Vec3 origin = from.getBoundingBox().getCenter();
        double radiusSqr = CHAIN_RADIUS * CHAIN_RADIUS;
        return context.level().getEntitiesOfClass(
                        LivingEntity.class,
                        from.getBoundingBox().inflate(CHAIN_RADIUS),
                        candidate -> candidate != context.caster()
                                && !visited.contains(candidate.getId())
                                && candidate.isAlive()
                                && context.canDamage(candidate)
                                && candidate.getBoundingBox().getCenter().distanceToSqr(origin) <= radiusSqr
                                && hasLineOfSight(context, from, candidate))
                .stream()
                .min(Comparator.comparingDouble(candidate -> candidate.getBoundingBox().getCenter().distanceToSqr(origin)))
                .orElse(null);
    }

    private static boolean hasLineOfSight(CastContext context, LivingEntity from, LivingEntity to) {
        ClipContext clip = new ClipContext(
                from.getEyePosition(),
                to.getBoundingBox().getCenter(),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                from);
        return context.level().clip(clip).getType() == HitResult.Type.MISS;
    }
}
