package tc.magiccraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.item.WandCore;
import tc.magiccraft.core.item.WandItem;

/**
 * Emits gentle wand-tip glow particles on the client while a wand is lit so the tip unmistakably
 * reads as a live light source in both first-person and third-person views.
 */
public final class ClientWandEffects {
    private static final double MAX_EFFECT_DISTANCE_SQR = 32.0 * 32.0;
    private static final int DEFAULT_GLOW_COLOR = 0x9FE2FF;

    private ClientWandEffects() {
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        long gameTime = mc.level.getGameTime();
        for (Player player : mc.level.players()) {
            if (player.distanceToSqr(mc.player) > MAX_EFFECT_DISTANCE_SQR) {
                continue;
            }
            ItemStack mainHand = player.getMainHandItem();
            if (!mainHand.is(MagicTags.WANDS) || !WandItem.isLit(mainHand)) {
                continue;
            }
            if ((gameTime + player.getId()) % 3 != 0) {
                continue;
            }
            int color = WandItem.core(mainHand)
                    .flatMap(WandItem::lookupCore)
                    .map(WandCore::glowColor)
                    .orElse(DEFAULT_GLOW_COLOR);
            Vec3 tip = tipPosition(mc, player);
            double jx = (mc.level.getRandom().nextDouble() - 0.5) * 0.05;
            double jy = (mc.level.getRandom().nextDouble() - 0.5) * 0.05;
            double jz = (mc.level.getRandom().nextDouble() - 0.5) * 0.05;
            mc.level.addParticle(new DustParticleOptions(color, 0.45F), tip.x + jx, tip.y + jy, tip.z + jz, 0.0, 0.008, 0.0);
            if ((gameTime + player.getId()) % 9 == 0) {
                mc.level.addParticle(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, jx * 0.15, 0.012, jz * 0.15);
            }
        }
    }

    private static Vec3 tipPosition(Minecraft mc, Player player) {
        boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
        return WandTipOffsets.resolveWorldPos(player, 1.0F, firstPerson, false);
    }
}
