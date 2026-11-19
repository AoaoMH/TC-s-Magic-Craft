package tc.magiccraft.content.arcana.spell;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.ServerTickTasks;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.StunHandler;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

public final class ChainLightningSpell implements RaySpell {
    public static final Identifier PERK_PARALYZE = TcMagic.id("chain_lightning/paralyze");
    public static final Identifier PERK_OVERLOAD = TcMagic.id("chain_lightning/overload");
    public static final Identifier PERK_CONDUCTIVE = TcMagic.id("chain_lightning/conductive");
    public static final Identifier PERK_CIRCUIT = TcMagic.id("chain_lightning/circuit");
    public static final Identifier PERK_THUNDERSTRIKE = TcMagic.id("chain_lightning/thunderstrike");
    public static final Identifier PERK_STATIC_FIELD = TcMagic.id("chain_lightning/static_field");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_PARALYZE,
            PERK_OVERLOAD,
            PERK_CONDUCTIVE,
            PERK_CIRCUIT,
            PERK_THUNDERSTRIKE,
            PERK_STATIC_FIELD);

    private static final Set<Item> CONDUCTIVE_ARMOR = Set.of(
            Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS,
            Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS,
            Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS);
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final double HIT_RADIUS = 0.5;
    private static final int PARALYZE_TICKS = 20;
    private static final double STATIC_FIELD_RADIUS = 2.0;
    private static final double STATIC_FIELD_DAMAGE = 2.0;

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(8.0)
                .range(20.0)
                .scaledPower(9.0)
                .radius(5.0)
                .stat(SpellStat.BOUNCES, 3.0)
                .stat(SpellStat.BOUNCE_DECAY, 0.20)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.COMBAT, SpellTags.LIGHTNING);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x42F2FF;
    }

    @Override
    public int beamColor() {
        return 0x42F2FF;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public boolean canTarget(Entity entity) {
        return entity instanceof LivingEntity;
    }

    @Override
    public List<Entity> findTargets(CastContext context, double range, double radius) {
        ServerPlayer caster = context.caster();
        RayHitscan.HitscanResult hit = RayHitscan.trace(caster, range, HIT_RADIUS, entity -> canTarget(context, entity));
        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.BEAM, -1, hit.hitLocation(), beamColor());
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.55F, 1.45F);
        if (hit.hitEntity() instanceof LivingEntity first) {
            strikeChain(context, first);
        }
        return List.of();
    }

    private void strikeChain(CastContext context, LivingEntity first) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        double baseDamage = context.values().power();
        double bounceRadius = context.values().radius();
        int maxBounces = Math.max(0, (int) Math.round(context.values().get(SpellStat.BOUNCES)));
        double decay = context.has(PERK_OVERLOAD) ? 0.0 : Math.clamp(context.values().get(SpellStat.BOUNCE_DECAY), 0.0, 1.0);
        int maxHitsPerEntity = context.has(PERK_CIRCUIT) ? 2 : 1;

        Map<Integer, Integer> hitCounts = new HashMap<>();
        LivingEntity current = first;
        double hopDamage = baseDamage;

        for (int step = 0; step <= maxBounces; step++) {
            if (!current.isAlive() || !context.canDamage(current)) {
                break;
            }
            double hitDamage = hopDamage * (context.has(PERK_CONDUCTIVE) && isConductive(current) ? 1.5 : 1.0);
            if (step > 0) {
                current.invulnerableTime = 0;
            }
            SpellDamage.Result result = SpellDamage.hurt(context, caster, current, hitDamage, MagicDamageTypes.SPELL, beamColor());
            if (!result.applied()) {
                break;
            }
            hitCounts.merge(current.getId(), 1, Integer::sum);
            applyHitExtras(context, current, step == 0);

            if (step >= maxBounces) {
                break;
            }
            LivingEntity origin = current;
            Vec3 originCenter = origin.getBoundingBox().getCenter();
            double radiusSqr = bounceRadius * bounceRadius;
            LivingEntity next = level.getEntitiesOfClass(
                    LivingEntity.class,
                    new AABB(originCenter, originCenter).inflate(bounceRadius),
                    candidate -> candidate != origin && candidate != caster && candidate.isAlive()
                            && context.canDamage(candidate)
                            && hitCounts.getOrDefault(candidate.getId(), 0) < maxHitsPerEntity
                            && candidate.getBoundingBox().getCenter().distanceToSqr(originCenter) <= radiusSqr)
                    .stream()
                    .min(Comparator
                            .comparingInt((LivingEntity c) -> hitCounts.getOrDefault(c.getId(), 0))
                            .thenComparingDouble(c -> c.getBoundingBox().getCenter().distanceToSqr(originCenter)))
                    .orElse(null);
            if (next == null) {
                break;
            }
            SpellVisualPayload.broadcastNearby(
                    level, originCenter, origin.getId(), SpellVisualPayload.Kind.CHAIN_ARC,
                    next.getId(), next.getBoundingBox().getCenter(), beamColor());
            current = next;
            hopDamage *= (1.0 - decay);
        }
    }

    private void applyHitExtras(CastContext context, LivingEntity target, boolean isFirstTarget) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        if (context.has(PERK_PARALYZE) && target.isAlive() && context.canControl(target)) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, PARALYZE_TICKS, 2, false, true), caster);
            StunHandler.preventAttacks(target, PARALYZE_TICKS, caster);
        }
        if (isFirstTarget && context.has(PERK_THUNDERSTRIKE) && target.isAlive()) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) {
                bolt.snapTo(target.getX(), target.getY(), target.getZ());
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
            }
            target.invulnerableTime = 0;
            SpellDamage.hurt(context, caster, target, context.values().power() * 1.5, MagicDamageTypes.SPELL, beamColor());
        }
        if (context.has(PERK_STATIC_FIELD) && target.isAlive()) {
            ServerTickTasks.repeat(level, 20, 20, 4, () -> {
                if (!target.isAlive() || target.isRemoved() || caster.isRemoved()) {
                    return false;
                }
                Vec3 center = target.getBoundingBox().getCenter();
                double radiusSqr = STATIC_FIELD_RADIUS * STATIC_FIELD_RADIUS;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 6, 0.5, 0.5, 0.5, 0.05);
                for (LivingEntity other : level.getEntitiesOfClass(
                        LivingEntity.class,
                        new AABB(center, center).inflate(STATIC_FIELD_RADIUS),
                        candidate -> candidate != target && candidate != caster && candidate.isAlive()
                                && candidate instanceof Enemy
                                && context.canDamage(candidate)
                                && candidate.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr)) {
                    SpellDamage.hurt(caster, target, other, context.scaleDamage(STATIC_FIELD_DAMAGE), MagicDamageTypes.SPELL, beamColor());
                }
                return true;
            });
        }
    }

    private static boolean isConductive(LivingEntity target) {
        if (target.isInWaterOrRain() || target.level().getFluidState(target.blockPosition()).is(FluidTags.WATER)) {
            return true;
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (CONDUCTIVE_ARMOR.contains(target.getItemBySlot(slot).getItem())) {
                return true;
            }
        }
        return false;
    }
}
