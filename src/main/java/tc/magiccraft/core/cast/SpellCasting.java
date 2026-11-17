package tc.magiccraft.core.cast;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.entity.SpellBolt;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSlot;
import tc.magiccraft.core.progression.MagicProgress;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.ProjectileSpell;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * The server-side casting pipeline. Every cast is decided here; nothing the client sends can skip
 * a check, because the client never says which spell to cast or whether it is allowed.
 */
public final class SpellCasting {
    private static final double BASIC_HIT_RADIUS = 0.35;
    private static final Map<UUID, Long> BASIC_COOLDOWN_UNTIL = new HashMap<>();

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
        return cast(player, MagicData.of(player).spellIn(slot).orElse(null), slot);
    }

    /** Ends a running channel if it was started from the given trigger slot. */
    public static void releaseSlot(ServerPlayer player, SpellSlot slot) {
        CastSessions.endChannelForSlot(player, slot);
    }

    public static CastResult cast(ServerPlayer player, @Nullable Identifier spellId) {
        return cast(player, spellId, null);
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
        WandBasicAttack attack = held.getItem() instanceof WandItem wand ? wand.basicAttack() : WandBasicAttack.DEFAULT;
        BASIC_COOLDOWN_UNTIL.put(player.getUUID(), now + attack.cooldownTicks());

        RayHitscan.HitscanResult hit = RayHitscan.trace(player, attack.range(), BASIC_HIT_RADIUS, entity -> entity instanceof LivingEntity);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ALLAY_THROW, SoundSource.PLAYERS, 0.45F, attack.pitch());
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.35F, attack.pitch() * 1.15F);
        SpellVisualPayload.broadcast(player, SpellVisualPayload.Kind.FLICK_BOLT, -1, hit.hitLocation(), attack.color());

        if (hit.hitEntity() instanceof LivingEntity target
                && !ShieldHandler.tryDeflectRay(player.level(), player, target, hit.hitLocation(), attack.color())) {
            boolean pvpAllowed = !(target instanceof Player) || player.level().isPvpAllowed();
            if (pvpAllowed) {
                target.hurtServer(player.level(), player.level().damageSources().indirectMagic(player, player), attack.damage());
                Vec3 push = hit.hitLocation().subtract(hit.eye()).multiply(1.0, 0.0, 1.0);
                if (push.lengthSqr() > 1.0E-6 && attack.knockback() > 0.0) {
                    Vec3 horizontal = push.normalize().scale(attack.knockback());
                    target.push(horizontal.x, 0.12, horizontal.z);
                    target.hurtMarked = true;
                }
                if (attack.slownessTicks() > 0) {
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, attack.slownessTicks(), 1, false, true), player);
                }
            }
        }
        return CastResult.SUCCESS;
    }

    private static CastResult attempt(ServerPlayer player, @Nullable Identifier spellId, @Nullable SpellSlot slot) {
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
        if (data.isOnCooldown(spellId, player.level().getGameTime())) {
            return CastResult.ON_COOLDOWN;
        }

        Spell spell = registered.get();
        SpellValues values = MagicAttributes.applyToValues(player, MagicCore.SPELL_CONFIG.values(spellId, spell));
        CastContext context = new CastContext(player, spellId, spell, values);
        switch (spell) {
            case SustainedSpell sustained -> {
                Optional<SustainedSpell.Effect> effect = sustained.begin(context);
                if (effect.isEmpty()) {
                    return CastResult.NO_TARGET;
                }
                CastSessions.start(slot, context, effect.get());
                MagicProgress.awardProficiency(player, values.proficiency());
            }
            case ProjectileSpell projectile -> SpellBolt.launch(context);
            case SelfSpell self -> self.apply(context);
            case RaySpell ray -> {
                if (ray.singleTarget()) {
                    RayHitscan.HitscanResult hit = RayHitscan.trace(player, values.range(), ray.radius(), ray::canTarget);
                    if (ray.beamColor() != 0) {
                        SpellVisualPayload.broadcast(player, SpellVisualPayload.Kind.BEAM, -1, hit.hitLocation(), ray.beamColor());
                    }
                    Entity target = hit.hitEntity();
                    if (target != null
                            && !ShieldHandler.tryDeflectRay(player.level(), player, target, hit.hitLocation(), ray.beamColor())
                            && context.canAffect(target)) {
                        ray.apply(context, target);
                    }
                } else {
                    for (Entity target : RayTargeting.find(player, values.range(), ray.radius(), ray::canTarget)) {
                        if (context.canAffect(target)) {
                            ray.apply(context, target);
                        }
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
    }

    static void clearBasicCooldown(UUID playerId) {
        BASIC_COOLDOWN_UNTIL.remove(playerId);
    }

    static void clearAllBasicCooldowns() {
        BASIC_COOLDOWN_UNTIL.clear();
    }

    static void startCooldown(CastContext context) {
        long now = context.level().getGameTime();
        long end = now + context.values().cooldownTicks();
        MagicData.update(context.caster(), data -> data.withCooldown(context.spellId(), end, now));
    }

    /** Sound and particles that everyone nearby, including the caster, can perceive. */
    private static void announce(CastContext context) {
        ServerPlayer caster = context.caster();
        Vec3 tip = caster.getEyePosition().add(caster.getLookAngle().scale(0.8));
        context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.6F, 1.4F);
        context.level().sendParticles(ParticleTypes.ENCHANT, tip.x, tip.y, tip.z, 8, 0.1, 0.1, 0.1, 0.02);
        if (context.spell() instanceof ProjectileSpell projectile) {
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.CAST_FLICK, -1, tip, projectile.trailColor());
        } else if (context.spell() instanceof SelfSpell || (context.spell() instanceof RaySpell ray && !ray.singleTarget())) {
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, tip, 0x7CE8FF);
        }
    }
}
