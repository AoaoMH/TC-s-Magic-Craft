package tc.magiccraft.content.wizarding.spell;

import java.util.Optional;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.cast.FollowingLight;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * Lumos: summons a friendly floating wisp that stays lit for 3 minutes even when the wand is put
 * away, ending only when cast again or when its duration expires.
 */
public final class LumosSpell implements SustainedSpell {
    private static final int WISP_COLOR = 0xFFF2AA;
    private static final int SYNC_HEARTBEAT_TICKS = 40;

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
        return SpellValues.ofSeconds(1.0, 0.0, 180.0, 2);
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
        return Optional.of(new Effect() {
            private int age;

            @Override
            public boolean tick() {
                FollowingLight.follow(caster);
                if (++age % SYNC_HEARTBEAT_TICKS == 0) {
                    SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.WISP_START, -1, caster.getEyePosition(), WISP_COLOR);
                }
                return true;
            }

            @Override
            public void end() {
                FollowingLight.clear(caster);
                context.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3F, 1.8F);
                SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.WISP_END, -1, caster.getEyePosition(), WISP_COLOR);
            }

            @Override
            public boolean lightsWand() {
                return true;
            }
        });
    }
}
