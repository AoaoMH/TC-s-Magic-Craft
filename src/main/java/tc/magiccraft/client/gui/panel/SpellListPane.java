package tc.magiccraft.client.gui.panel;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import tc.magiccraft.client.ClientMagicState;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.spell.SpellText;

/** Scrollable spell list shared between the spell book and talent pages. */
final class SpellListPane {
    @FunctionalInterface
    interface BadgeProvider {
        @Nullable Component badge(Identifier spellId, boolean learned);
    }

    private int selectedIndex;
    private int scrollOffset;

    void render(
            GuiGraphicsExtractor graphics,
            Font font,
            PanelLayout layout,
            List<Identifier> spells,
            MagicData data,
            boolean hideUnlearnedNames,
            @Nullable BadgeProvider badgeProvider,
            int mouseX,
            int mouseY) {
        if (spells.isEmpty()) {
            return;
        }
        PanelLayout.Rect area = layout.leftList();
        int x = area.x();
        int y = area.y();
        int listW = area.width();
        int visibleRows = layout.visibleListRows();
        clamp(spells.size(), visibleRows);
        for (int row = 0; row < visibleRows && scrollOffset + row < spells.size(); row++) {
            int index = scrollOffset + row;
            Identifier spellId = spells.get(index);
            int rowY = y + row * PanelTheme.ROW_H;
            boolean selected = index == selectedIndex;
            boolean hovered = mouseX >= x && mouseX < x + listW && mouseY >= rowY && mouseY < rowY + PanelTheme.ROW_H;

            PanelTheme.drawListRow(graphics, x, rowY, listW, selected, hovered);
            boolean learned = data.hasLearned(spellId);
            if (learned || !hideUnlearnedNames) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, ClientMagicState.spellIcon(spellId), x + 3, rowY + 3, 0, 0, 16, 16, 16, 16);
            } else {
                graphics.centeredText(font, "?", x + 11, rowY + 7, PanelTheme.COLOR_MUTED);
            }

            Component badge = badgeProvider != null ? badgeProvider.badge(spellId, learned) : null;
            int badgeW = badge != null ? font.width(badge) + 4 : 0;
            int textMaxW = listW - 28 - badgeW;
            Component label = (learned || !hideUnlearnedNames)
                    ? SpellText.name(spellId)
                    : Component.translatable("screen.tcmagic.spell_book.locked");
            int color = selected ? PanelTheme.COLOR_GOLD : (learned ? PanelTheme.COLOR_TEXT : PanelTheme.COLOR_MUTED);
            PanelTheme.drawFittedText(graphics, font, label, x + 25, rowY + 7, textMaxW, color, false);
            if (badge != null) {
                graphics.text(font, badge, x + listW - 4 - font.width(badge), rowY + 7, PanelTheme.COLOR_CYAN, false);
            }
        }

        int maxScroll = Math.max(0, spells.size() - visibleRows);
        if (maxScroll > 0) {
            int trackX = x + listW + 1;
            int trackH = visibleRows * PanelTheme.ROW_H;
            graphics.fill(trackX, y, trackX + 2, y + trackH, 0xFF0A0D18);
            int thumbH = Math.max(14, trackH * visibleRows / spells.size());
            int thumbY = y + (trackH - thumbH) * scrollOffset / maxScroll;
            graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFFC9A24A);
        }
    }

    boolean handleClick(double mouseX, double mouseY, PanelLayout layout, List<Identifier> spells) {
        if (spells.isEmpty()) {
            return false;
        }
        PanelLayout.Rect area = layout.leftList();
        int visibleRows = layout.visibleListRows();
        clamp(spells.size(), visibleRows);
        int totalH = Math.min(visibleRows, spells.size()) * PanelTheme.ROW_H;
        if (mouseX < area.x() || mouseX >= area.right() || mouseY < area.y() || mouseY >= area.y() + totalH) {
            return false;
        }
        int row = (int) ((mouseY - area.y()) / PanelTheme.ROW_H);
        int index = scrollOffset + row;
        if (index >= 0 && index < spells.size()) {
            selectedIndex = index;
            PanelTheme.playClick();
            return true;
        }
        return false;
    }

    boolean handleScroll(double scrollY, PanelLayout layout, List<Identifier> spells) {
        int maxScroll = Math.max(0, spells.size() - layout.visibleListRows());
        if (maxScroll <= 0) {
            return false;
        }
        int next = Math.clamp(scrollOffset - (int) Math.signum(scrollY), 0, maxScroll);
        if (next != scrollOffset) {
            scrollOffset = next;
            return true;
        }
        return false;
    }

    @Nullable Identifier selectedSpell(List<Identifier> spells) {
        if (spells.isEmpty()) {
            return null;
        }
        selectedIndex = Math.clamp(selectedIndex, 0, Math.max(0, spells.size() - 1));
        return spells.get(selectedIndex);
    }

    private void clamp(int size, int visibleRows) {
        selectedIndex = Math.clamp(selectedIndex, 0, Math.max(0, size - 1));
        int maxScroll = Math.max(0, size - visibleRows);
        scrollOffset = Math.clamp(scrollOffset, 0, maxScroll);
    }
}
