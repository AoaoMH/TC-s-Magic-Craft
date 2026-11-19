package tc.magiccraft.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.core.item.WandItem;

/**
 * Connects all wizarding wands to {@link WandCastAnimator} for custom first-person and
 * third-person casting poses.
 */
public final class WandRenderExtensions {
    public static final EnumProxy<HumanoidModel.ArmPose> WAND_CAST_POSE = new EnumProxy<>(
            HumanoidModel.ArmPose.class,
            false,
            false,
            (IArmPoseTransformer) WandCastAnimator::applyThirdPersonPose);

    private static final IClientItemExtensions WAND_EXTENSIONS = new IClientItemExtensions() {
        @Override
        public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
            return hand == InteractionHand.MAIN_HAND ? WAND_CAST_POSE.getValue() : null;
        }

        @Override
        public boolean applyForgeHandTransform(
                PoseStack poseStack,
                LocalPlayer player,
                HumanoidArm arm,
                ItemStack itemInHand,
                float partialTick,
                float equipProcess,
                float swingProcess) {
            return WandCastAnimator.applyFirstPersonTransform(poseStack, player, arm, itemInHand, partialTick, equipProcess);
        }
    };

    private WandRenderExtensions() {
    }

    static List<WandItem> targetWands() {
        return WizardingItems.ALL_WANDS.stream().map(DeferredItem::get).toList();
    }

    public static void register(RegisterClientExtensionsEvent event) {
        targetWands().forEach(wand -> event.registerItem(WAND_EXTENSIONS, wand));
    }
}
