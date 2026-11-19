package tc.magiccraft.client.gui.panel;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import tc.magiccraft.client.ClientMagicState;
import tc.magiccraft.client.gui.MagicAttributeView;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.MagicProgress;
import tc.magiccraft.core.progression.TalentProgress;

/** Attributes tab: level, proficiency bar, remaining talent points, and the six magic attributes. */
public final class AttributePage implements PanelPage {
    public static String formatBonusPoints(int current, int max) {
        return current + " / " + max;
    }

    @Override
    public void render(GuiGraphicsExtractor graphics, Font font, PanelLayout layout, int mouseX, int mouseY) {
        PanelLayout.Rect body = layout.body();
        int bodyLeft = body.x();
        int bodyTop = body.y();
        int bodyRight = body.right();
        int bodyBottom = body.bottom();
        MagicData data = ClientMagicState.data();
        Player player = Minecraft.getInstance().player;
        int innerW = bodyRight - bodyLeft;
        int remainingPoints = TalentProgress.remainingPoints(data);

        graphics.text(font, Component.translatable("screen.tcmagic.attributes.level", data.level(), MagicProgress.MAX_LEVEL),
                bodyLeft + 4, bodyTop + 2, PanelTheme.COLOR_GOLD, true);
        Component pointsText = Component.translatable("screen.tcmagic.attributes.points", remainingPoints);
        graphics.text(font, pointsText, bodyRight - 4 - font.width(pointsText), bodyTop + 2,
                remainingPoints > 0 ? PanelTheme.COLOR_CYAN : PanelTheme.COLOR_MUTED, false);

        boolean maxed = data.level() >= MagicProgress.MAX_LEVEL;
        int required = MagicProgress.requiredProficiency(data.level());
        float fillFrac = maxed ? 1.0F : (required > 0 ? Mth.clamp((float) data.proficiency() / required, 0.0F, 1.0F) : 0.0F);
        Component bonusText = Component.translatable(
                "screen.tcmagic.attributes.bonus_points",
                formatBonusPoints(data.bonusTalentPoints(), ClientMagicState.maxBonusTalentPoints()));
        int bonusW = font.width(bonusText);
        Component profLabel = maxed
                ? Component.translatable("screen.tcmagic.attributes.proficiency_max")
                : Component.translatable("screen.tcmagic.attributes.proficiency", data.proficiency(), required);
        int profW = font.width(profLabel);
        int barW = Math.clamp(innerW - profW - bonusW - 28, 72, 200);
        PanelTheme.drawProgressBar(graphics, bodyLeft + 4, bodyTop + 16, barW, fillFrac);

        graphics.text(font, profLabel, bodyLeft + barW + 10, bodyTop + 16, 0xFFB8C6DF, false);
        graphics.text(font, bonusText, bodyRight - 4 - bonusW, bodyTop + 16, PanelTheme.COLOR_GOLD, false);

        PanelTheme.drawDivider(graphics, bodyLeft + 4, bodyTop + 31, innerW - 8);

        int gapX = layout.panel().width() >= 440 ? 10 : 7;
        int gapY = layout.panel().height() >= 260 ? 10 : 7;
        int columns = 3;
        int cardW = (innerW - gapX * (columns - 1)) / columns;
        int startY = bodyTop + 44;
        int cardH = Math.max(58, (bodyBottom - startY - gapY - 2) / 2);
        List<MagicAttributeView> views = MagicAttributeView.all();
        for (int index = 0; index < views.size(); index++) {
            MagicAttributeView view = views.get(index);
            int cardX = bodyLeft + (index % columns) * (cardW + gapX);
            int cardY = startY + (index / columns) * (cardH + gapY);
            drawCard(graphics, font, cardX, cardY, cardW, cardH, view, view.format(view.valueOf(player)));
        }
    }

    private static void drawCard(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            int w,
            int h,
            MagicAttributeView view,
            String valueText) {
        PanelTheme.drawCard(graphics, x, y, w, h, false, false);
        graphics.fill(x + 3, y + 3, x + w - 3, y + 5, view.color());

        PanelTheme.drawIconFrame(graphics, x + 5, y + 7, PanelTheme.IconFrameKind.NORMAL);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ClientMagicState.attributeIcon(view.attribute().getId()),
                x + 8, y + 10, 0, 0, 16, 16, 16, 16);

        Component name = Component.translatable(view.nameKey());
        PanelTheme.drawFittedText(graphics, font, name, x + 31, y + 8, w - 35, PanelTheme.COLOR_TEXT, true);
        graphics.text(font, valueText, x + 31, y + 19, view.color(), true);

        float descScale = h >= 80 ? 0.9F : 0.85F;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 6.0F, y + 34.0F);
        graphics.pose().scale(descScale, descScale);
        graphics.textWithWordWrap(font, Component.translatable(view.descriptionKey()), 0, 0, Math.round((w - 12) / descScale), 0xFF99A6C0, false);
        graphics.pose().popMatrix();
    }
}
