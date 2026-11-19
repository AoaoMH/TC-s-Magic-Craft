package tc.magiccraft.client.gui.panel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.TalentProgress;

/**
 * Texture coordinates, sizing constants, grimoire colors, and shared drawing primitives for the
 * main magic panel.
 */
public final class PanelTheme {
    public static final Identifier SPRITE_FRAME = TcMagic.id("panel/frame");
    public static final Identifier SPRITE_LIST_ROW = TcMagic.id("panel/list_row");
    public static final Identifier SPRITE_LIST_ROW_HOVERED = TcMagic.id("panel/list_row_hovered");
    public static final Identifier SPRITE_LIST_ROW_SELECTED = TcMagic.id("panel/list_row_selected");
    public static final Identifier SPRITE_CARD = TcMagic.id("panel/card");
    public static final Identifier SPRITE_CARD_HOVERED = TcMagic.id("panel/card_hovered");
    public static final Identifier SPRITE_CARD_LOCKED = TcMagic.id("panel/card_locked");

    public static final Identifier PANEL_TABS = TcMagic.id("textures/gui/panel/panel_tabs.png");
    public static final Identifier LIST_ROWS = TcMagic.id("textures/gui/panel/list_rows.png");
    public static final Identifier ICON_FRAMES = TcMagic.id("textures/gui/panel/icon_frames.png");
    public static final Identifier TALENT_NODES = TcMagic.id("textures/gui/panel/talent_nodes.png");
    public static final Identifier WIDGETS = TcMagic.id("textures/gui/panel/widgets.png");

    public static final int TAB_W = 88;
    public static final int TAB_H = 22;
    public static final int TAB_GAP = 6;
    public static final int TABS_TEX_W = 88;
    public static final int TABS_TEX_H = 66;

    public static final int ROW_H = 22;
    public static final int ROWS_TEX_W = 118;
    public static final int ROWS_TEX_H = 66;

    public static final int ICON_FRAME_SIZE = 22;
    public static final int ICON_FRAMES_TEX_W = 66;
    public static final int ICON_FRAMES_TEX_H = 22;

    public static final int NODES_TEX_W = 90;
    public static final int NODES_TEX_H = 76;

    public static final int WIDGETS_TEX_W = 200;
    public static final int WIDGETS_TEX_H = 82;

    public static final int DETAIL_GAP = 6;

    public static final int COLOR_TEXT = 0xFFEAF0FA;
    public static final int COLOR_MUTED = 0xFF8C97B2;
    public static final int COLOR_GOLD = 0xFFFFE599;
    public static final int COLOR_CYAN = 0xFF7CE8FF;
    public static final int COLOR_GREEN = 0xFF9BE58A;
    public static final int COLOR_EXCLUDED = 0xFF9E7078;
    public static final int COLOR_CARD_BG = 0xD80D1222;
    public static final int COLOR_CARD_BORDER = 0xFF3A4664;

    public enum ButtonState {
        IDLE(0),
        HOVERED(16),
        PRESSED(32);

        final int v;

        ButtonState(int v) {
            this.v = v;
        }
    }

    public enum IconFrameKind {
        NORMAL(0),
        SELECTED(22),
        LOCKED(44);

        final int u;

        IconFrameKind(int u) {
            this.u = u;
        }
    }

    public record SpriteRect(int u, int v, int srcW, int srcH, int drawSize) {
    }

    private PanelTheme() {
    }

    public static void drawFrame(GuiGraphicsExtractor graphics, PanelLayout.Rect panel) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_FRAME, panel.x(), panel.y(), panel.width(), panel.height());
    }

    public static void drawTab(GuiGraphicsExtractor graphics, int x, int y, boolean selected, boolean hovered) {
        int v = selected ? TAB_H * 2 : (hovered ? TAB_H : 0);
        graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_TABS, x, y, 0, v, TAB_W, TAB_H, TABS_TEX_W, TABS_TEX_H);
    }

    public static void drawListRow(GuiGraphicsExtractor graphics, int x, int y, int width, boolean selected, boolean hovered) {
        Identifier sprite = selected
                ? SPRITE_LIST_ROW_SELECTED
                : (hovered ? SPRITE_LIST_ROW_HOVERED : SPRITE_LIST_ROW);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, ROW_H);
    }

    public static void drawCard(GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean hovered, boolean locked) {
        Identifier sprite = locked
                ? SPRITE_CARD_LOCKED
                : (hovered ? SPRITE_CARD_HOVERED : SPRITE_CARD);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
    }

    public static void drawIconFrame(GuiGraphicsExtractor graphics, int x, int y, IconFrameKind kind) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, ICON_FRAMES, x, y, kind.u, 0, ICON_FRAME_SIZE, ICON_FRAME_SIZE, ICON_FRAMES_TEX_W, ICON_FRAMES_TEX_H);
    }

    public static void drawButton(GuiGraphicsExtractor graphics, int x, int y, int width, int height, ButtonState state, int tint) {
        blitHorizontal3Slice(graphics, WIDGETS, x, y, width, height, 0, state.v, 64, 16, 4, WIDGETS_TEX_W, WIDGETS_TEX_H, tint);
    }

    public static void drawProgressBar(GuiGraphicsExtractor graphics, int x, int y, int width, float fraction) {
        blitHorizontal3Slice(graphics, WIDGETS, x, y, width, 9, 0, 48, 200, 9, 4, WIDGETS_TEX_W, WIDGETS_TEX_H, -1);
        int maxFillW = Math.max(0, width - 4);
        int fillW = Math.round(maxFillW * Math.clamp(fraction, 0.0F, 1.0F));
        if (fillW > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, x + 2, y + 2, 0, 57, fillW, 5, Math.min(196, fillW), 5, WIDGETS_TEX_W, WIDGETS_TEX_H);
        }
    }

    public static void drawTagPlate(GuiGraphicsExtractor graphics, int x, int y, int width) {
        blitHorizontal3Slice(graphics, WIDGETS, x, y, width, 11, 0, 62, 28, 11, 4, WIDGETS_TEX_W, WIDGETS_TEX_H, -1);
    }

    public static void drawDivider(GuiGraphicsExtractor graphics, int x, int y, int width) {
        int sideW = Math.max(0, (width - 14) / 2);
        if (sideW > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, x, y, 0, 73, sideW, 9, 93, 9, WIDGETS_TEX_W, WIDGETS_TEX_H);
            graphics.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, x + width - sideW, y, 107, 73, sideW, 9, 93, 9, WIDGETS_TEX_W, WIDGETS_TEX_H);
        }
        int centerX = x + (width - 14) / 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, centerX, y, 93, 73, 14, 9, WIDGETS_TEX_W, WIDGETS_TEX_H);
    }

    public static SpriteRect talentNodeSprite(int levelNumber, TalentProgress.OptionState state) {
        int col = switch (state) {
            case SELECTED -> 2;
            case AVAILABLE -> 1;
            case UNAVAILABLE, EXCLUDED -> 0;
        };
        int uCol = col * 30;
        if (levelNumber == SpellTalents.LEVEL_COUNT) {
            return new SpriteRect(uCol, 46, 30, 30, 25);
        }
        if (SpellTalents.isKeyNode(levelNumber)) {
            return new SpriteRect(uCol + 2, 20, 26, 26, 22);
        }
        return new SpriteRect(uCol + 5, 0, 20, 20, 18);
    }

    public static int talentNodeDrawnSize(int levelNumber, int baseNodeSize) {
        if (levelNumber == SpellTalents.LEVEL_COUNT) {
            return baseNodeSize >= 24 ? 28 : 22;
        }
        if (SpellTalents.isKeyNode(levelNumber)) {
            return baseNodeSize >= 24 ? 26 : 21;
        }
        return baseNodeSize;
    }

    public static void drawTalentNode(
            GuiGraphicsExtractor graphics,
            int centerX,
            int centerY,
            int levelNumber,
            TalentProgress.OptionState state,
            boolean hovered) {
        SpriteRect rect = talentNodeSprite(levelNumber, state);
        drawTalentNodeFrame(graphics, centerX, centerY, levelNumber, state, hovered, rect.drawSize());
    }

    public static void drawTalentNode(
            GuiGraphicsExtractor graphics,
            int centerX,
            int centerY,
            int levelNumber,
            SpellTalents.Option option,
            TalentProgress.OptionState state,
            boolean hovered,
            int drawnSize) {
        drawTalentNodeFrame(graphics, centerX, centerY, levelNumber, state, hovered, drawnSize);
        int iconTint = switch (state) {
            case EXCLUDED -> 0x99807078;
            case UNAVAILABLE -> 0xCC9FA8C0;
            case AVAILABLE, SELECTED -> 0xFFFFFFFF;
        };
        int iconSize = drawnSize >= 22 ? 16 : 14;
        int iconX = centerX - iconSize / 2;
        int iconY = centerY - iconSize / 2;
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TalentIcons.resolveOptionTexture(option),
                iconX, iconY,
                0, 0,
                iconSize, iconSize,
                16, 16,
                16, 16,
                iconTint);
    }

    private static void drawTalentNodeFrame(
            GuiGraphicsExtractor graphics,
            int centerX,
            int centerY,
            int levelNumber,
            TalentProgress.OptionState state,
            boolean hovered,
            int drawnSize) {
        SpriteRect rect = talentNodeSprite(levelNumber, state);
        int tint = switch (state) {
            case EXCLUDED -> 0xB8886870;
            case AVAILABLE -> hovered ? 0xFFFFFFFF : 0xFFEAEFFF;
            case SELECTED -> hovered ? 0xFFFFFFFF : 0xFFF5F8FF;
            case UNAVAILABLE -> hovered ? 0xFFE0E5F0 : 0xFFC5CCE0;
        };
        int x = centerX - drawnSize / 2;
        int y = centerY - drawnSize / 2;
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TALENT_NODES,
                x, y,
                rect.u(), rect.v(),
                drawnSize, drawnSize,
                rect.srcW(), rect.srcH(),
                NODES_TEX_W, NODES_TEX_H,
                tint);
    }

    public static void drawFittedText(
            GuiGraphicsExtractor graphics,
            Font font,
            Component text,
            int x,
            int y,
            int maxWidth,
            int color,
            boolean shadow) {
        int rawW = font.width(text);
        if (rawW <= maxWidth) {
            graphics.text(font, text, x, y, color, shadow);
            return;
        }
        String trimmed = font.plainSubstrByWidth(text.getString(), Math.max(4, maxWidth - font.width("…")));
        graphics.text(font, Component.literal(trimmed + "…"), x, y, color, shadow);
    }

    public static void drawFittedCenteredText(
            GuiGraphicsExtractor graphics,
            Font font,
            Component text,
            int centerX,
            int y,
            int maxWidth,
            int color) {
        int rawW = font.width(text);
        if (rawW <= maxWidth) {
            graphics.centeredText(font, text, centerX, y, color);
            return;
        }
        float scale = Math.max(0.6F, (float) maxWidth / rawW);
        int scaledW = Math.round(rawW * scale);
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX - scaledW / 2.0F, y);
        graphics.pose().scale(scale, scale);
        graphics.text(font, text, 0, 0, color, true);
        graphics.pose().popMatrix();
    }

    public static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static void blitHorizontal3Slice(
            GuiGraphicsExtractor graphics,
            Identifier texture,
            int x,
            int y,
            int width,
            int height,
            int u,
            int v,
            int srcW,
            int srcH,
            int capW,
            int texW,
            int texH,
            int tint) {
        int cap = Math.min(capW, width / 2);
        int midW = Math.max(0, width - cap * 2);
        int srcMidW = Math.max(1, srcW - capW * 2);
        if (cap > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, cap, height, capW, srcH, texW, texH, tint);
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x + width - cap, y, u + srcW - capW, v, cap, height, capW, srcH, texW, texH, tint);
        }
        if (midW > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x + cap, y, u + capW, v, midW, height, srcMidW, srcH, texW, texH, tint);
        }
    }
}
