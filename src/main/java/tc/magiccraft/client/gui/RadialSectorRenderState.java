package tc.magiccraft.client.gui;

import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.Mth;

/**
 * Renders a filled circular sector or annular ring slice directly as vertex-colored quads so the
 * spell wheel renders cleanly as seamless wedges around a circular hub.
 */
public record RadialSectorRenderState(
        RenderPipeline pipeline,
        TextureSetup textureSetup,
        Matrix3x2fc pose,
        float centerX,
        float centerY,
        float innerRadius,
        float outerRadius,
        double startAngleRad,
        double endAngleRad,
        int innerColor,
        int outerColor,
        int segments,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds) implements GuiElementRenderState {

    public static RadialSectorRenderState sector(
            Matrix3x2fc pose,
            double centerX,
            double centerY,
            double innerRadius,
            double outerRadius,
            double startAngleRad,
            double endAngleRad,
            int innerColor,
            int outerColor,
            @Nullable ScreenRectangle scissorArea) {
        double span = Math.abs(endAngleRad - startAngleRad);
        int segs = Math.max(8, Mth.ceil(span * 18.0 / Math.PI));
        ScreenRectangle bounds = computeBounds(
                (float) centerX, (float) centerY, (float) innerRadius, (float) outerRadius,
                startAngleRad, endAngleRad, segs, pose, scissorArea);
        return new RadialSectorRenderState(
                RenderPipelines.GUI,
                TextureSetup.noTexture(),
                pose,
                (float) centerX,
                (float) centerY,
                (float) innerRadius,
                (float) outerRadius,
                startAngleRad,
                endAngleRad,
                innerColor,
                outerColor,
                segs,
                scissorArea,
                bounds);
    }

    public static RadialSectorRenderState circle(
            Matrix3x2fc pose,
            double centerX,
            double centerY,
            double radius,
            int innerColor,
            int outerColor,
            @Nullable ScreenRectangle scissorArea) {
        return sector(pose, centerX, centerY, 0.0, radius, 0.0, Math.PI * 2.0, innerColor, outerColor, scissorArea);
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
        double step = (endAngleRad - startAngleRad) / segments;
        for (int index = 0; index < segments; index++) {
            double a0 = startAngleRad + step * index;
            double a1 = startAngleRad + step * (index + 1);
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);

            float ix0 = centerX + c0 * innerRadius;
            float iy0 = centerY + s0 * innerRadius;
            float ox0 = centerX + c0 * outerRadius;
            float oy0 = centerY + s0 * outerRadius;
            float ox1 = centerX + c1 * outerRadius;
            float oy1 = centerY + s1 * outerRadius;
            float ix1 = centerX + c1 * innerRadius;
            float iy1 = centerY + s1 * innerRadius;

            vertexConsumer.addVertexWith2DPose(pose, ix0, iy0).setColor(innerColor);
            vertexConsumer.addVertexWith2DPose(pose, ox0, oy0).setColor(outerColor);
            vertexConsumer.addVertexWith2DPose(pose, ox1, oy1).setColor(outerColor);
            vertexConsumer.addVertexWith2DPose(pose, ix1, iy1).setColor(innerColor);
        }
    }

    private static @Nullable ScreenRectangle computeBounds(
            float cx,
            float cy,
            float rIn,
            float rOut,
            double startRad,
            double endRad,
            int segs,
            Matrix3x2fc pose,
            @Nullable ScreenRectangle scissorArea) {
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        double step = (endRad - startRad) / segs;
        for (int index = 0; index <= segs; index++) {
            double angle = startRad + step * index;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            for (float r : new float[]{rIn, rOut}) {
                float px = cx + cos * r;
                float py = cy + sin * r;
                minX = Math.min(minX, px);
                minY = Math.min(minY, py);
                maxX = Math.max(maxX, px);
                maxY = Math.max(maxY, py);
            }
        }
        int x0 = Mth.floor(minX) - 1;
        int y0 = Mth.floor(minY) - 1;
        int w = Math.max(1, Mth.ceil(maxX) - x0 + 1);
        int h = Math.max(1, Mth.ceil(maxY) - y0 + 1);
        ScreenRectangle rect = new ScreenRectangle(x0, y0, w, h).transformMaxBounds(pose);
        return scissorArea != null ? scissorArea.intersection(rect) : rect;
    }
}
