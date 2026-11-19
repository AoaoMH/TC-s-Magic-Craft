package tc.magiccraft.content.arcana.spell;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Stone Skin: reduces incoming damage by power% (total reduction capped at 80%). */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class StoneSkinSpell implements SelfSpell {
    public static final Identifier PERK_UNYIELDING = TcMagic.id("stone_skin/unyielding");
    public static final Identifier PERK_THORNS = TcMagic.id("stone_skin/thorns");
    public static final Identifier PERK_UNMOVING = TcMagic.id("stone_skin/unmoving");
    public static final Identifier PERK_SHATTER_ROCK = TcMagic.id("stone_skin/shatter_rock");
    public static final Identifier PERK_IRON_BODY = TcMagic.id("stone_skin/iron_body");
    public static final Identifier PERK_EARTH_GUARD = TcMagic.id("stone_skin/earth_guard");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_UNYIELDING,
            PERK_THORNS,
            PERK_UNMOVING,
            PERK_SHATTER_ROCK,
            PERK_IRON_BODY,
            PERK_EARTH_GUARD);

    private static final Identifier MARK_STONE_SKIN = TcMagic.id("stone_skin_active");
    private static final Identifier MARK_UNYIELDING = TcMagic.id("stone_skin_unyielding");
    private static final Identifier MARK_THORNS = TcMagic.id("stone_skin_thorns");
    private static final Identifier MARK_UNMOVING = TcMagic.id("stone_skin_unmoving");
    private static final Identifier MARK_IRON_BODY = TcMagic.id("stone_skin_iron_body");

    private static final double MAX_REDUCTION_PERCENT = 80.0;
    private static final double UNMOVING_BONUS_PERCENT = 20.0;
    private static final double THORNS_DAMAGE = 3.0;
    private static final double SHATTER_RADIUS = 3.0;
    private static final double SHATTER_DAMAGE = 6.0;
    private static final double EARTH_GUARD_RADIUS = 6.0;

    private static final Map<UUID, Vec3> LAST_POSITIONS = new ConcurrentHashMap<>();
    private static final Set<UUID> STANDING_STILL = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, ShatterState> SHATTER_STATES = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> THORNS_REENTRY = ThreadLocal.withInitial(() -> false);

    static {
        SpellMarks.registerIncomingDamageHandler(MARK_IRON_BODY, (event, entry) -> {
            if (event.getSource().is(DamageTypeTags.IS_EXPLOSION) || event.getSource().is(DamageTypeTags.IS_FIRE)) {
                event.setCanceled(true);
            }
        });
        SpellMarks.registerIncomingDamageHandler(MARK_STONE_SKIN, (event, entry) -> {
            if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return;
            }
            double total = entry.value();
            if (SpellMarks.get(event.getEntity(), MARK_UNMOVING).isPresent()
                    && isStandingStill(event.getEntity())) {
                total += UNMOVING_BONUS_PERCENT;
            }
            double capped = Math.min(MAX_REDUCTION_PERCENT, Math.max(0.0, total));
            event.setAmount((float) (event.getAmount() * (1.0 - capped / 100.0)));
        });
        SpellMarks.registerPostDamageHandler(MARK_THORNS, (event, entry) -> {
            if (Boolean.TRUE.equals(THORNS_REENTRY.get())) {
                return;
            }
            if (event.getSource().isDirect()
                    && event.getSource().getEntity() instanceof LivingEntity attacker
                    && attacker != event.getEntity()
                    && event.getEntity() instanceof ServerPlayer defender) {
                THORNS_REENTRY.set(true);
                try {
                    SpellDamage.hurt(defender, defender, attacker, entry.value(), MagicDamageTypes.SPELL, 0x9E978B);
                } finally {
                    THORNS_REENTRY.remove();
                }
            }
        });
    }

    private record ShatterState(CastContext context, long expiresAtTick) {
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(25.0)
                .duration(10.0)
                .power(40.0, SpellStat.Format.PERCENT)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.DEFENSE, SpellTags.EARTH);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x9E978B;
    }

    @Override
    public boolean apply(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        int durationTicks = Math.max(1, context.values().durationTicks());
        double reductionPercent = context.values().power();
        long now = level.getGameTime();

        SpellMarks.apply(caster, MARK_STONE_SKIN, durationTicks, reductionPercent, caster);
        if (context.has(PERK_UNYIELDING)) {
            SpellMarks.apply(caster, MARK_UNYIELDING, durationTicks, 1.0, caster);
        } else {
            SpellMarks.clear(caster, MARK_UNYIELDING);
        }
        if (context.has(PERK_THORNS)) {
            SpellMarks.apply(caster, MARK_THORNS, durationTicks, context.scaleDamage(THORNS_DAMAGE), caster);
        } else {
            SpellMarks.clear(caster, MARK_THORNS);
        }
        if (context.has(PERK_UNMOVING)) {
            SpellMarks.apply(caster, MARK_UNMOVING, durationTicks, UNMOVING_BONUS_PERCENT, caster);
            LAST_POSITIONS.put(caster.getUUID(), caster.position());
            STANDING_STILL.add(caster.getUUID());
        } else {
            SpellMarks.clear(caster, MARK_UNMOVING);
            LAST_POSITIONS.remove(caster.getUUID());
            STANDING_STILL.remove(caster.getUUID());
        }
        if (context.has(PERK_IRON_BODY)) {
            SpellMarks.apply(caster, MARK_IRON_BODY, durationTicks, 1.0, caster);
        } else {
            SpellMarks.clear(caster, MARK_IRON_BODY);
        }
        if (context.has(PERK_SHATTER_ROCK)) {
            SHATTER_STATES.put(caster.getUUID(), new ShatterState(context, now + durationTicks));
        } else {
            SHATTER_STATES.remove(caster.getUUID());
        }
        if (context.has(PERK_EARTH_GUARD)) {
            double radiusSqr = EARTH_GUARD_RADIUS * EARTH_GUARD_RADIUS;
            for (ServerPlayer ally : level.players()) {
                if (ally != caster && ally.isAlive() && ally.distanceToSqr(caster) <= radiusSqr) {
                    SpellMarks.apply(ally, MARK_STONE_SKIN, durationTicks, reductionPercent * 0.5, caster);
                }
            }
        }

        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, caster.position(), themeColor());
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 0.9F, 0.7F);
        return true;
    }

    private static boolean isStandingStill(LivingEntity entity) {
        if (STANDING_STILL.contains(entity.getUUID())) {
            return true;
        }
        return entity.getDeltaMovement().horizontalDistanceSqr() < 1.0E-5;
    }

    @SubscribeEvent
    static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (!event.getEntity().level().isClientSide()
                && SpellMarks.get(event.getEntity(), MARK_UNYIELDING).isPresent()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    private static void tickPlayer(ServerPlayer player) {
        UUID id = player.getUUID();
        if (SpellMarks.get(player, MARK_UNMOVING).isPresent()) {
            Vec3 previous = LAST_POSITIONS.put(id, player.position());
            boolean still = previous == null || player.position().distanceToSqr(previous) < 1.0E-4;
            if (still) {
                STANDING_STILL.add(id);
            } else {
                STANDING_STILL.remove(id);
            }
        } else {
            LAST_POSITIONS.remove(id);
            STANDING_STILL.remove(id);
        }

        ShatterState shatter = SHATTER_STATES.get(id);
        if (shatter != null && player.level().getGameTime() >= shatter.expiresAtTick()) {
            SHATTER_STATES.remove(id);
            if (player.isAlive()) {
                triggerShatter(player, shatter.context());
            }
        }
    }

    private static void triggerShatter(ServerPlayer caster, CastContext context) {
        Vec3 center = caster.position();
        double damage = context.scaleDamage(SHATTER_DAMAGE);
        double radiusSqr = SHATTER_RADIUS * SHATTER_RADIUS;
        for (LivingEntity target : caster.level().getEntitiesOfClass(
                LivingEntity.class,
                new AABB(center, center).inflate(SHATTER_RADIUS),
                entity -> entity != caster && entity.isAlive() && entity.distanceToSqr(center) <= radiusSqr)) {
            if (context.canDamage(target)) {
                SpellDamage.hurt(context, caster, target, damage, MagicDamageTypes.SPELL, 0x9E978B);
            }
            if (context.canControl(target)) {
                Vec3 away = target.position().subtract(center).multiply(1.0, 0.0, 1.0);
                Vec3 dir = away.lengthSqr() > 1.0E-4 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
                target.push(dir.x * 1.0, 0.25, dir.z * 1.0);
                target.hurtMarked = true;
            }
        }
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.0F, 0.75F);
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LAST_POSITIONS.remove(id);
        STANDING_STILL.remove(id);
        SHATTER_STATES.remove(id);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LAST_POSITIONS.clear();
        STANDING_STILL.clear();
        SHATTER_STATES.clear();
    }
}
