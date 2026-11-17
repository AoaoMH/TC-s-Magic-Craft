package tc.magiccraft.client;

import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.item.WandItem;

/**
 * Emits gentle wand-tip glow particles on the client while a wand is lit so the tip unmistakably
 * reads as a live light source in both first-person and third-person views.
 */
public final class ClientWandEffects {
    private static final double MAX_EFFECT_DISTANCE_SQR = 32.0 * 32.0;
    private static final int DEFAULT_GLOW_COLOR = 0x9FE2FF;
    private static final Map<Identifier, Integer> CORE_GLOW_COLORS = Map.of(
            TcMagic.id("phoenix_feather"), 0xFFAA2A,
            TcMagic.id("unicorn_hair"), 0x7CE8FF,
            TcMagic.id("dragon_heartstring"), 0xD55CFF);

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
            int color = WandItem.core(mainHand).map(id -> CORE_GLOW_COLORS.getOrDefault(id, DEFAULT_GLOW_COLOR)).orElse(DEFAULT_GLOW_COLOR);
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
        Vec3 look = player.getLookAngle().normalize();
        float yawRad = (player.getYRot() + 90.0F) * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        Vec3 up = right.cross(look).normalize();
        if (player == mc.player && mc.options.getCameraType().isFirstPerson()) {
            return player.getEyePosition()
                    .add(look.scale(0.62))
                    .add(right.scale(0.30))
                    .add(up.scale(-0.08));
        }
        return player.getEyePosition()
                .add(0.0, -0.22, 0.0)
                .add(look.scale(0.55))
                .add(right.scale(0.32));
    }
}
