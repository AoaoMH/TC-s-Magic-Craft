package tc.magiccraft.content.wizarding.spell;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.cast.FollowingLight;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * Lumos: summons a friendly floating wisp that stays lit for 3 minutes even when the wand is put
 * away, ending only when cast again or when its duration expires.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class LumosSpell implements SustainedSpell {
    public static final Identifier PERK_MOVE_SPEED = TcMagic.id("lumos/move_speed");
    public static final Identifier PERK_SUNFIRE = TcMagic.id("lumos/sunfire");
    public static final Identifier PERK_NIGHT_EYE = TcMagic.id("lumos/night_eye");
    public static final Identifier PERK_HASTE = TcMagic.id("lumos/haste");
    public static final Identifier PERK_BLINDING_FLASH = TcMagic.id("lumos/blinding_flash");
    public static final Identifier PERK_BEACON_LIGHT = TcMagic.id("lumos/beacon_light");
    public static final Identifier PERK_BLIND_IMMUNE = TcMagic.id("lumos/blind_immune");
    public static final Identifier PERK_REVEAL_HOSTILES = TcMagic.id("lumos/reveal_hostiles");
    public static final Identifier PERK_AURA_SHARE = TcMagic.id("lumos/aura_share");
    public static final Identifier PERK_ETERNAL_DAY = TcMagic.id("lumos/eternal_day");
    public static final Identifier PERK_SACRED_RADIANCE = TcMagic.id("lumos/sacred_radiance");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_MOVE_SPEED, PERK_SUNFIRE, PERK_NIGHT_EYE, PERK_HASTE,
            PERK_BLINDING_FLASH, PERK_BEACON_LIGHT, PERK_BLIND_IMMUNE,
            PERK_REVEAL_HOSTILES, PERK_AURA_SHARE, PERK_ETERNAL_DAY, PERK_SACRED_RADIANCE);

    private static final int WISP_COLOR = 0xFFF2AA;
    private static final int SYNC_HEARTBEAT_TICKS = 40;
    private static final int NIGHT_VISION_REFRESH_TICKS = 260;
    private static final int GLOWING_REFRESH_TICKS = 30;
    private static final int FLASH_DURATION_TICKS = 60;
    private static final int SUNFIRE_BURN_TICKS = 60;
    private static final double SACRED_RADIANCE_DAMAGE_MULTIPLIER = 0.80;

    private static final Identifier MOD_MOVE_SPEED = TcMagic.id("lumos_move_speed");
    private static final Identifier MOD_HASTE = TcMagic.id("lumos_haste");
    private static final Identifier MOD_SHARED_MOVE_SPEED = TcMagic.id("lumos_shared_move_speed");
    private static final Identifier MOD_SHARED_HASTE = TcMagic.id("lumos_shared_haste");
    private static final Identifier MARK_SACRED_RADIANCE = TcMagic.id("lumos_sacred_radiance");
    private static final Identifier MARK_BLIND_LOSE_TARGET = TcMagic.id("lumos_blind_lose_target");

    private static final Set<UUID> BLIND_IMMUNE_SELF = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> BLIND_IMMUNE_SHARED_UNTIL = new ConcurrentHashMap<>();

    static {
        SpellMarks.registerOutgoingDamageHandler(MARK_SACRED_RADIANCE, (event, entry) ->
                event.setAmount((float) (event.getAmount() * entry.value())));
        SpellMarks.registerTargetChangeHandler(MARK_BLIND_LOSE_TARGET, (event, entry) -> {
            if (event.getNewAboutToBeSetTarget() != null) {
                event.setNewAboutToBeSetTarget(null);
            }
        });
    }

    @Override
    public CastForm form() {
        return CastForm.TOGGLE;
    }

    @Override
    public boolean requiresHeldWand() {
        return false;
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(1.0)
                .duration(180.0)
                .radius(8.0)
                .proficiency(2)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.UTILITY, SpellTags.LIGHT);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xFFE27A;
    }

    @Override
    public Optional<Effect> begin(CastContext context) {
        ServerPlayer caster = context.caster();
        FollowingLight.follow(caster);
        context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
        if (caster.getMainHandItem().is(MagicTags.WANDS)) {
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, caster.getEyePosition(), WISP_COLOR);
        }
        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.WISP_START, -1, caster.getEyePosition(), WISP_COLOR);
        LumosEffect effect = new LumosEffect(context, caster);
        effect.applySelfStart();
        effect.pulseAuras();
        return Optional.of(effect);
    }

    @SubscribeEvent
    static void onMobEffectApplicable(MobEffectEvent.Applicable event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        Holder<MobEffect> effect = event.getEffectInstance().getEffect();
        if (!effect.equals(MobEffects.BLINDNESS) && !effect.equals(MobEffects.DARKNESS)) {
            return;
        }
        if (isBlindImmune(entity)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        BLIND_IMMUNE_SELF.remove(id);
        BLIND_IMMUNE_SHARED_UNTIL.remove(id);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BLIND_IMMUNE_SELF.clear();
        BLIND_IMMUNE_SHARED_UNTIL.clear();
    }

    private static boolean isBlindImmune(LivingEntity entity) {
        UUID id = entity.getUUID();
        if (BLIND_IMMUNE_SELF.contains(id)) {
            return true;
        }
        Long until = BLIND_IMMUNE_SHARED_UNTIL.get(id);
        if (until == null) {
            return false;
        }
        if (entity.level().getGameTime() < until) {
            return true;
        }
        BLIND_IMMUNE_SHARED_UNTIL.remove(id, until);
        return false;
    }

    private static void addTransientModifier(
            LivingEntity entity,
            Holder<Attribute> attribute,
            Identifier id,
            double amount) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null && instance.getModifier(id) == null) {
            instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void removeModifier(
            LivingEntity entity,
            Holder<Attribute> attribute,
            Identifier id) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }

    private static void cleanseVisionDebuffs(LivingEntity entity) {
        entity.removeEffect(MobEffects.BLINDNESS);
        entity.removeEffect(MobEffects.DARKNESS);
    }

    private static final class LumosEffect implements Effect {
        private final CastContext context;
        private final ServerPlayer caster;
        private final Set<UUID> revealedHostiles = new HashSet<>();
        private final Set<UUID> weakenedHostiles = new HashSet<>();
        private final Set<UUID> sharedPlayers = new HashSet<>();
        private int age;

        private LumosEffect(CastContext context, ServerPlayer caster) {
            this.context = context;
            this.caster = caster;
        }

        private void applySelfStart() {
            if (context.has(PERK_MOVE_SPEED)) {
                addTransientModifier(caster, Attributes.MOVEMENT_SPEED, MOD_MOVE_SPEED, 0.10);
            }
            if (context.has(PERK_HASTE)) {
                addTransientModifier(caster, Attributes.BLOCK_BREAK_SPEED, MOD_HASTE, 0.15);
            }
            if (context.has(PERK_BLIND_IMMUNE)) {
                BLIND_IMMUNE_SELF.add(caster.getUUID());
                cleanseVisionDebuffs(caster);
            }
            if (context.has(PERK_NIGHT_EYE)) {
                caster.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_VISION_REFRESH_TICKS, 0, true, false, true));
            }
        }

        @Override
        public boolean tick() {
            FollowingLight.follow(caster);
            age++;
            if (age % SYNC_HEARTBEAT_TICKS == 0) {
                SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.WISP_START, -1, caster.getEyePosition(), WISP_COLOR);
            }
            if (context.has(PERK_NIGHT_EYE) && age % 40 == 0) {
                caster.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_VISION_REFRESH_TICKS, 0, true, false, true));
            }
            pulseAuras();
            return true;
        }

        private void pulseAuras() {
            double radius = context.values().radius();
            if (radius <= 0.0) {
                return;
            }
            boolean sunfire = context.has(PERK_SUNFIRE);
            boolean reveal = context.has(PERK_REVEAL_HOSTILES);
            boolean radiance = context.has(PERK_SACRED_RADIANCE);
            boolean share = context.has(PERK_AURA_SHARE)
                    && (context.has(PERK_MOVE_SPEED) || context.has(PERK_HASTE) || context.has(PERK_BLIND_IMMUNE));
            if (!sunfire && !reveal && !radiance && !share) {
                return;
            }
            double radiusSqr = radius * radius;
            AABB box = caster.getBoundingBox().inflate(radius);
            if (sunfire || reveal || radiance) {
                Set<UUID> currentRevealed = new HashSet<>();
                Set<UUID> currentWeakened = new HashSet<>();
                for (LivingEntity entity : context.level().getEntitiesOfClass(LivingEntity.class, box,
                        candidate -> candidate != caster && candidate.isAlive()
                                && candidate.distanceToSqr(caster) <= radiusSqr)) {
                    if (sunfire && entity.is(EntityTypeTags.UNDEAD) && !entity.fireImmune() && context.canDamage(entity)) {
                        if (entity.getRemainingFireTicks() <= 10) {
                            entity.igniteForTicks(SUNFIRE_BURN_TICKS);
                        }
                    }
                    if (entity instanceof Enemy) {
                        if (reveal) {
                            currentRevealed.add(entity.getUUID());
                            entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOWING_REFRESH_TICKS, 0, true, false, false));
                        }
                        if (radiance) {
                            currentWeakened.add(entity.getUUID());
                            SpellMarks.apply(entity, MARK_SACRED_RADIANCE, 25, SACRED_RADIANCE_DAMAGE_MULTIPLIER, caster);
                        }
                    }
                }
                clearStaleGlowing(currentRevealed);
                clearStaleWeakened(currentWeakened);
            }
            if (share) {
                pulseAuraShare(radiusSqr);
            }
        }

        private void pulseAuraShare(double radiusSqr) {
            Set<UUID> inRange = new HashSet<>();
            long until = context.level().getGameTime() + 4L;
            for (ServerPlayer ally : context.level().players()) {
                if (ally == caster || !ally.isAlive() || ally.distanceToSqr(caster) > radiusSqr) {
                    continue;
                }
                UUID allyId = ally.getUUID();
                inRange.add(allyId);
                if (context.has(PERK_MOVE_SPEED)) {
                    addTransientModifier(ally, Attributes.MOVEMENT_SPEED, MOD_SHARED_MOVE_SPEED, 0.10);
                }
                if (context.has(PERK_HASTE)) {
                    addTransientModifier(ally, Attributes.BLOCK_BREAK_SPEED, MOD_SHARED_HASTE, 0.15);
                }
                if (context.has(PERK_BLIND_IMMUNE)) {
                    BLIND_IMMUNE_SHARED_UNTIL.put(allyId, until);
                    cleanseVisionDebuffs(ally);
                }
            }
            Iterator<UUID> it = sharedPlayers.iterator();
            while (it.hasNext()) {
                UUID previousId = it.next();
                if (!inRange.contains(previousId)) {
                    clearSharedFrom(previousId);
                    it.remove();
                }
            }
            sharedPlayers.addAll(inRange);
        }

        private void clearStaleGlowing(Set<UUID> currentRevealed) {
            for (UUID oldId : revealedHostiles) {
                if (!currentRevealed.contains(oldId) && context.level().getEntity(oldId) instanceof LivingEntity living) {
                    MobEffectInstance glow = living.getEffect(MobEffects.GLOWING);
                    if (glow != null && glow.getDuration() <= GLOWING_REFRESH_TICKS) {
                        living.removeEffect(MobEffects.GLOWING);
                    }
                }
            }
            revealedHostiles.clear();
            revealedHostiles.addAll(currentRevealed);
        }

        private void clearStaleWeakened(Set<UUID> currentWeakened) {
            for (UUID oldId : weakenedHostiles) {
                if (!currentWeakened.contains(oldId) && context.level().getEntity(oldId) instanceof LivingEntity living) {
                    SpellMarks.clear(living, MARK_SACRED_RADIANCE);
                }
            }
            weakenedHostiles.clear();
            weakenedHostiles.addAll(currentWeakened);
        }

        private void clearSharedFrom(UUID allyId) {
            ServerPlayer ally = context.level().getServer().getPlayerList().getPlayer(allyId);
            if (ally != null) {
                removeModifier(ally, Attributes.MOVEMENT_SPEED, MOD_SHARED_MOVE_SPEED);
                removeModifier(ally, Attributes.BLOCK_BREAK_SPEED, MOD_SHARED_HASTE);
            }
            BLIND_IMMUNE_SHARED_UNTIL.remove(allyId);
        }

        @Override
        public void end() {
            end(EndReason.INTERRUPTED);
        }

        @Override
        public void end(EndReason reason) {
            FollowingLight.clear(caster);
            removeModifier(caster, Attributes.MOVEMENT_SPEED, MOD_MOVE_SPEED);
            removeModifier(caster, Attributes.BLOCK_BREAK_SPEED, MOD_HASTE);
            BLIND_IMMUNE_SELF.remove(caster.getUUID());
            if (context.has(PERK_NIGHT_EYE)) {
                MobEffectInstance nv = caster.getEffect(MobEffects.NIGHT_VISION);
                if (nv != null && nv.getDuration() <= NIGHT_VISION_REFRESH_TICKS) {
                    caster.removeEffect(MobEffects.NIGHT_VISION);
                }
            }
            clearStaleGlowing(Set.of());
            clearStaleWeakened(Set.of());
            for (UUID allyId : sharedPlayers) {
                clearSharedFrom(allyId);
            }
            sharedPlayers.clear();

            if (reason == EndReason.MANUAL) {
                if (context.has(PERK_BEACON_LIGHT)) {
                    FollowingLight.placeBeacon(caster);
                }
                if (context.has(PERK_BLINDING_FLASH)) {
                    triggerBlindingFlash();
                }
            }
            context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3F, 1.8F);
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.WISP_END, -1, caster.getEyePosition(), WISP_COLOR);
        }

        private void triggerBlindingFlash() {
            double radius = context.values().radius();
            if (radius <= 0.0) {
                return;
            }
            double radiusSqr = radius * radius;
            for (LivingEntity entity : context.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(radius),
                    candidate -> candidate != caster && candidate instanceof Enemy && candidate.isAlive()
                            && candidate.distanceToSqr(caster) <= radiusSqr && context.canControl(candidate))) {
                entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, FLASH_DURATION_TICKS, 0, false, true), caster);
                SpellMarks.apply(entity, MARK_BLIND_LOSE_TARGET, FLASH_DURATION_TICKS, 1.0, caster);
                if (entity instanceof Mob mob) {
                    mob.setTarget(null);
                    mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
                }
            }
        }

        @Override
        public boolean expiresWithDuration() {
            return !context.has(PERK_ETERNAL_DAY);
        }

        @Override
        public boolean lightsWand() {
            return true;
        }
    }
}
