package tc.magiccraft.client;

import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.content.wizarding.WizardingItems;

/**
 * Per-tier wand and staff tip offsets derived from each model's crystal center and display
 * transforms so beam origins and idle tip particles track the rendered crystal across tiers.
 */
public final class WandTipOffsets {
    public record PoseOffset(double forward, double right, double up) {
        public Vec3 resolveFirstPerson(Vec3 eye, Vec3 look, Vec3 rightAxis, Vec3 upAxis) {
            return eye.add(look.scale(forward)).add(rightAxis.scale(right)).add(upAxis.scale(up));
        }

        public Vec3 resolveThirdPerson(Vec3 eye, Vec3 look, Vec3 rightAxis) {
            return eye.add(0.0, up, 0.0).add(look.scale(forward)).add(rightAxis.scale(right));
        }
    }

    public record TierOffsets(
            PoseOffset firstPersonCast,
            PoseOffset firstPersonIdle,
            PoseOffset thirdPersonCast,
            PoseOffset thirdPersonIdle) {
    }

    public static final TierOffsets DEFAULT = new TierOffsets(
            new PoseOffset(0.68, 0.28, -0.10),
            new PoseOffset(0.62, 0.30, -0.08),
            new PoseOffset(0.92, 0.28, -0.18),
            new PoseOffset(0.55, 0.32, -0.22));

    private static final Map<Identifier, TierOffsets> BY_ITEM_ID = Map.ofEntries(
            Map.entry(WizardingItems.NOVICE_WAND.getId(), DEFAULT),
            Map.entry(WizardingItems.APPRENTICE_STAFF.getId(), new TierOffsets(
                    new PoseOffset(0.754, 0.286, -0.278),
                    new PoseOffset(0.694, 0.306, -0.258),
                    new PoseOffset(1.405, 0.280, -0.190),
                    new PoseOffset(0.768, 0.320, -0.658))),
            Map.entry(WizardingItems.RUNED_STAFF.getId(), new TierOffsets(
                    new PoseOffset(0.763, 0.284, -0.273),
                    new PoseOffset(0.703, 0.304, -0.253),
                    new PoseOffset(1.418, 0.280, -0.190),
                    new PoseOffset(0.775, 0.320, -0.671))),
            Map.entry(WizardingItems.UMBRAL_STAFF.getId(), new TierOffsets(
                    new PoseOffset(0.750, 0.287, -0.280),
                    new PoseOffset(0.690, 0.307, -0.260),
                    new PoseOffset(1.400, 0.280, -0.190),
                    new PoseOffset(0.766, 0.320, -0.653))),
            Map.entry(WizardingItems.ARCHMAGE_STAFF.getId(), new TierOffsets(
                    new PoseOffset(0.767, 0.283, -0.271),
                    new PoseOffset(0.707, 0.303, -0.251),
                    new PoseOffset(1.423, 0.280, -0.190),
                    new PoseOffset(0.778, 0.320, -0.676))),
            Map.entry(WizardingItems.PROSPECTOR_STAFF.getId(), new TierOffsets(
                    new PoseOffset(0.741, 0.289, -0.285),
                    new PoseOffset(0.681, 0.309, -0.265),
                    new PoseOffset(1.387, 0.280, -0.190),
                    new PoseOffset(0.759, 0.320, -0.640))),
            Map.entry(WizardingItems.EMBER_STAFF.getId(), new TierOffsets(
                    new PoseOffset(0.759, 0.285, -0.275),
                    new PoseOffset(0.699, 0.305, -0.255),
                    new PoseOffset(1.413, 0.280, -0.190),
                    new PoseOffset(0.773, 0.320, -0.666))),
            Map.entry(WizardingItems.FROSTWHISPER_STAFF.getId(), new TierOffsets(
                    new PoseOffset(0.752, 0.287, -0.279),
                    new PoseOffset(0.692, 0.307, -0.259),
                    new PoseOffset(1.403, 0.280, -0.190),
                    new PoseOffset(0.767, 0.320, -0.656))),
            Map.entry(WizardingItems.TROLLBONE_STAFF.getId(), new TierOffsets(
                    new PoseOffset(0.741, 0.289, -0.285),
                    new PoseOffset(0.681, 0.309, -0.265),
                    new PoseOffset(1.387, 0.280, -0.190),
                    new PoseOffset(0.759, 0.320, -0.640))),
            Map.entry(WizardingItems.ECLIPSE_STAFF.getId(), new TierOffsets(
                    new PoseOffset(0.744, 0.288, -0.283),
                    new PoseOffset(0.684, 0.308, -0.263),
                    new PoseOffset(1.392, 0.280, -0.190),
                    new PoseOffset(0.762, 0.320, -0.645))),
            Map.entry(WizardingItems.ELDER_WAND.getId(), DEFAULT));

    public static boolean isRegistered(Identifier itemId) {
        return BY_ITEM_ID.containsKey(itemId);
    }

    private WandTipOffsets() {
    }

    public static TierOffsets forItemId(Identifier itemId) {
        return BY_ITEM_ID.getOrDefault(itemId, DEFAULT);
    }

    public static TierOffsets forStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return DEFAULT;
        }
        return forItemId(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static Vec3 resolveWorldPos(Entity entity, float partialTick, boolean firstPerson, boolean casting) {
        ItemStack held = entity instanceof LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY;
        TierOffsets offsets = forStack(held);
        Vec3 look = entity.getViewVector(partialTick).normalize();
        float yawRad = (entity.getViewYRot(partialTick) + 90.0F) * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        Vec3 eye = entity.getEyePosition(partialTick);
        if (firstPerson) {
            Vec3 up = right.cross(look).normalize();
            PoseOffset pose = casting ? offsets.firstPersonCast() : offsets.firstPersonIdle();
            return pose.resolveFirstPerson(eye, look, right, up);
        }
        PoseOffset pose = casting ? offsets.thirdPersonCast() : offsets.thirdPersonIdle();
        return pose.resolveThirdPerson(eye, look, right);
    }
}
