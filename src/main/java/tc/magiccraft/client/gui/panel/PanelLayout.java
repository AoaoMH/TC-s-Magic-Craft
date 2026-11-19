package tc.magiccraft.client.gui.panel;

import net.minecraft.util.Mth;

/**
 * Immutable responsive layout for {@link MagicPanelScreen} and its three tab pages.
 *
 * @param screenWidth     available GUI screen width
 * @param screenHeight    available GUI screen height
 * @param panel           outer panel frame rectangle
 * @param tabBar          header tab strip inside the panel frame
 * @param body            main body area below the header divider
 * @param leftList        scrollable spell list area inside {@code body}
 * @param detail          detail area to the right of {@code leftList}
 * @param talentTrack     10-column talent track area inside {@code detail}
 * @param talentCards     option cards area below {@code talentTrack} inside {@code detail}
 * @param nodeSize        base diameter (px) for normal talent nodes (20 compact, 24 expanded)
 * @param visibleListRows number of 22px spell rows that fit in {@code leftList}
 * @param compactCards    true when vertical space requires compact cards with hover tooltips
 */
public record PanelLayout(
        int screenWidth,
        int screenHeight,
        Rect panel,
        Rect tabBar,
        Rect body,
        Rect leftList,
        Rect detail,
        Rect talentTrack,
        Rect talentCards,
        int nodeSize,
        int visibleListRows,
        boolean compactCards) {
    public static final int MIN_WIDTH = 360;
    public static final int MAX_WIDTH = 520;
    public static final int MIN_HEIGHT = 220;
    public static final int MAX_HEIGHT = 300;

    public static final int MIN_LIST_W = 118;
    public static final int MAX_LIST_W = 150;
    public static final int BODY_PAD_X = 8;
    public static final int BODY_TOP_OFFSET = 33;
    public static final int BODY_BOTTOM_PAD = 8;
    public static final int DETAIL_GAP = 6;
    public static final int TAB_Y_OFFSET = 5;
    public static final int TAB_H = 22;
    public static final int ROW_H = 22;
    public static final int RESET_FOOTER_RESERVED_H = 20;

    public record Rect(int x, int y, int width, int height) {
        public int right() {
            return x + width;
        }

        public int bottom() {
            return y + height;
        }

        public int centerX() {
            return x + width / 2;
        }

        public int centerY() {
            return y + height / 2;
        }

        public boolean containsPoint(double px, double py) {
            return px >= x && px < right() && py >= y && py < bottom();
        }

        public boolean containsRect(Rect other) {
            return other.width >= 0 && other.height >= 0
                    && other.x >= x && other.y >= y
                    && other.right() <= right() && other.bottom() <= bottom();
        }

        public boolean intersects(Rect other) {
            return width > 0 && height > 0 && other.width > 0 && other.height > 0
                    && x < other.right() && right() > other.x
                    && y < other.bottom() && bottom() > other.y;
        }
    }

    public static PanelLayout of(int screenWidth, int screenHeight) {
        int panelW = Mth.clamp(Math.round(screenWidth * 0.85F), MIN_WIDTH, MAX_WIDTH);
        int panelH = Mth.clamp(Math.round(screenHeight * 0.85F), MIN_HEIGHT, MAX_HEIGHT);
        int panelX = (screenWidth - panelW) / 2;
        int panelY = (screenHeight - panelH) / 2;
        return fromPanelBounds(screenWidth, screenHeight, panelX, panelY, panelW, panelH);
    }

    public static PanelLayout forPanelSize(int panelW, int panelH) {
        int clampedW = Mth.clamp(panelW, MIN_WIDTH, MAX_WIDTH);
        int clampedH = Mth.clamp(panelH, MIN_HEIGHT, MAX_HEIGHT);
        return fromPanelBounds(clampedW, clampedH, 0, 0, clampedW, clampedH);
    }

    private static PanelLayout fromPanelBounds(
            int screenWidth,
            int screenHeight,
            int panelX,
            int panelY,
            int panelW,
            int panelH) {
        Rect panel = new Rect(panelX, panelY, panelW, panelH);
        Rect tabBar = new Rect(panelX + BODY_PAD_X, panelY + TAB_Y_OFFSET, panelW - BODY_PAD_X * 2, TAB_H);
        int bodyY = panelY + BODY_TOP_OFFSET;
        int bodyH = panelH - BODY_TOP_OFFSET - BODY_BOTTOM_PAD;
        Rect body = new Rect(panelX + BODY_PAD_X, bodyY, panelW - BODY_PAD_X * 2, bodyH);

        float widthFactor = (float) (panelW - MIN_WIDTH) / (MAX_WIDTH - MIN_WIDTH);
        int listW = Mth.clamp(MIN_LIST_W + Math.round(widthFactor * (MAX_LIST_W - MIN_LIST_W)), MIN_LIST_W, MAX_LIST_W);
        int visibleRows = Math.max(1, bodyH / ROW_H);
        Rect leftList = new Rect(body.x(), body.y(), listW, visibleRows * ROW_H);

        int detailX = body.x() + listW + DETAIL_GAP;
        int detailW = body.right() - detailX;
        Rect detail = new Rect(detailX, body.y(), detailW, bodyH);

        boolean expandedNodes = panelW >= 460 && panelH >= 265;
        int nodeSize = expandedNodes ? 24 : 20;
        boolean compactCards = panelW < 440 || panelH < 250;

        int trackTopOffset = expandedNodes ? 16 : 14;
        int trackH = expandedNodes ? 74 : 58;
        int trackW = detailW >= 340 ? 330 : detailW;
        int trackX = detailX + (detailW - trackW) / 2;
        Rect talentTrack = new Rect(trackX, detail.y() + trackTopOffset, trackW, trackH);

        int cardsTop = talentTrack.bottom() + (expandedNodes ? 12 : 11);
        int cardsBottom = detail.bottom() - RESET_FOOTER_RESERVED_H;
        int cardsH = Math.max(48, cardsBottom - cardsTop);
        Rect talentCards = new Rect(detailX, cardsTop, detailW, cardsH);

        return new PanelLayout(
                screenWidth,
                screenHeight,
                panel,
                tabBar,
                body,
                leftList,
                detail,
                talentTrack,
                talentCards,
                nodeSize,
                visibleRows,
                compactCards);
    }
}
