package tc.magiccraft.content.wizarding.spell;

import java.util.Optional;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * Protego: responsive held ward. Blocks incoming projectiles and instant spell rays only while the
 * trigger key is held, dropping immediately on release with a fast 2-second cooldown.
 */
public final class ProtegoSpell implements SustainedSpell {
    @Override
    public CastForm form() {
        return CastForm.CHANNEL;
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.ofSeconds(2.0, 0.0, 4.0, 10);
    }

    @Override
    public Optional<Effect> begin(CastContext context) {
        ServerPlayer caster = context.caster();
        int maxDuration = Math.max(40, context.values().durationTicks() + 10);
        caster.addEffect(new MobEffectInstance(MagicEffects.SHIELDED, maxDuration, 0, false, false, true));
        context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.45F, 1.75F);
        context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.5F, 1.4F);
        context.level().sendParticles(ParticleTypes.END_ROD, caster.getX(), caster.getY(0.5), caster.getZ(), 10, 0.45, 0.6, 0.45, 0.02);
        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.WARD_START, -1, caster.getEyePosition(), 0x6EEBFF);
        return Optional.of(new Effect() {
            @Override
            public boolean tick() {
                if (!caster.hasEffect(MagicEffects.SHIELDED)) {
                    caster.addEffect(new MobEffectInstance(MagicEffects.SHIELDED, maxDuration, 0, false, false, true));
                }
                return true;
            }

            @Override
            public void end() {
                caster.removeEffect(MagicEffects.SHIELDED);
                context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.35F, 1.8F);
                SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.WARD_END, -1, caster.getEyePosition(), 0x6EEBFF);
            }
        });
    }
}
