package tc.magiccraft.client.gui.panel;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import tc.magiccraft.client.ClientKeybinds;
import tc.magiccraft.client.ClientMagicState;
import tc.magiccraft.core.network.BindSpellPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSlot;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellText;

/** Spell book tab: scrollable 26-spell catalog, resolved declared stats, tags, and slot binding. */
final class SpellBookPage implements PanelPage {
    private final SpellListPane listPane = new SpellListPane();

    @Override
    public void render(GuiGraphicsExtractor graphics, Font font, PanelLayout layout, int mouseX, int mouseY) {
        List<Identifier> spells = ClientMagicState.allSpells();
        MagicData data = ClientMagicState.data();
        listPane.render(graphics, font, layout, spells, data, true, null, mouseX, mouseY);

        Identifier selectedId = listPane.selectedSpell(spells);
        if (selectedId == null) {
            return;
        }
        PanelLayout.Rect detail = layout.detail();
        int detailLeft = detail.x();
        int detailTop = detail.y();
        int detailW = detail.width();
        int detailBottom = detail.bottom();
        ClientMagicState.SpellBookEntry entry = ClientMagicState.spellEntry(selectedId, data, Minecraft.getInstance().player);
        if (!entry.learned()) {
            int frameX = detailLeft + (detailW - PanelTheme.ICON_FRAME_SIZE) / 2;
            int centerY = detailTop + Math.max(24, detail.height() / 2 - 36);
            PanelTheme.drawIconFrame(graphics, frameX, centerY, PanelTheme.IconFrameKind.LOCKED);
            graphics.centeredText(font, Component.translatable("screen.tcmagic.spell_book.locked_title"), detailLeft + detailW / 2, centerY + 30, PanelTheme.COLOR_MUTED);
            graphics.textWithWordWrap(font, Component.translatable("screen.tcmagic.spell_book.locked_desc"), detailLeft + 12, centerY + 48, detailW - 24, 0xFF707B96, false);
            return;
        }

        // Header: icon frame + name + form
        PanelTheme.drawIconFrame(graphics, detailLeft + 2, detailTop + 2, PanelTheme.IconFrameKind.SELECTED);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ClientMagicState.spellIcon(selectedId), detailLeft + 5, detailTop + 5, 0, 0, 16, 16, 16, 16);
        PanelTheme.drawFittedText(graphics, font, SpellText.name(selectedId), detailLeft + 29, detailTop + 3, detailW - 32, PanelTheme.COLOR_GOLD, true);
        CastForm form = entry.form().orElseThrow();
        graphics.text(font, Component.translatable("screen.tcmagic.form." + form.name().toLowerCase(Locale.ROOT)), detailLeft + 29, detailTop + 15, PanelTheme.COLOR_CYAN, false);

        // Effective tags row
        int tagsY = detailTop + 28;
        int tagsH = drawTagsRow(graphics, font, detailLeft + 2, tagsY, detailW - 4, entry.tags());

        // Description
        int descY = tagsY + tagsH + 4;
        Component desc = SpellText.description(selectedId);
        float descScale = layout.panel().width() >= 440 ? 0.95F : 0.88F;
        int descH = drawScaledWordWrap(graphics, font, desc, detailLeft + 2, descY, detailW - 4, descScale, 0xFFD4DDF0);

        int bindY = detailBottom - 49;
        List<ClientMagicState.StatDisplay> stats = entry.displayedStats();
        int statRows = Math.max(1, (stats.size() + 1) / 2);
        int maxDividerY = bindY - 14 - statRows * 11;
        int dividerY = Math.min(maxDividerY, Math.max(detailTop + 73, descY + descH + 4));
        PanelTheme.drawDivider(graphics, detailLeft + 2, dividerY, detailW - 4);

        // Only stats declared by this spell
        int statsY = dividerY + 11;
        int colW = (detailW - 8) / 2;
        for (int index = 0; index < stats.size(); index++) {
            ClientMagicState.StatDisplay stat = stats.get(index);
            int sx = detailLeft + 4 + (index % 2) * colW;
            int sy = statsY + (index / 2) * 11;
            if (sy + 9 > bindY - 2) {
                break;
            }
            Component line = formatStatLine(stat);
            PanelTheme.drawFittedText(graphics, font, line, sx, sy, colW - 4, 0xFFBFD0EA, false);
        }

        // Slot binding bar
        graphics.text(font, Component.translatable("screen.tcmagic.spell_book.bind_title"), detailLeft + 2, bindY, PanelTheme.COLOR_TEXT, false);
        SpellSlot[] allSlots = SpellSlot.values();
        for (int index = 0; index < allSlots.length; index++) {
            SpellSlot slot = allSlots[index];
            SlotRect rect = slotButtonRect(detailLeft, detailW, bindY, index);
            boolean boundHere = data.spellIn(slot).filter(selectedId::equals).isPresent();
            boolean occupied = !boundHere && data.spellIn(slot).isPresent();
            boolean hovered = mouseX >= rect.x() && mouseX < rect.x() + rect.w() && mouseY >= rect.y() && mouseY < rect.y() + rect.h();
            PanelTheme.ButtonState btnState = boundHere
                    ? PanelTheme.ButtonState.PRESSED
                    : (hovered ? PanelTheme.ButtonState.HOVERED : PanelTheme.ButtonState.IDLE);
            int tint = boundHere ? 0xFFFFE599 : (occupied ? 0xFFC2CEEA : -1);
            PanelTheme.drawButton(graphics, rect.x(), rect.y(), rect.w(), rect.h(), btnState, tint);
            String label = index < 2 ? ClientKeybinds.fullSlotName(slot).getString() : ClientKeybinds.shortLabel(slot);
            int textColor = boundHere ? PanelTheme.COLOR_GOLD : (occupied ? PanelTheme.COLOR_CYAN : PanelTheme.COLOR_TEXT);
            PanelTheme.drawFittedCenteredText(graphics, font, Component.literal(label), rect.x() + rect.w() / 2, rect.y() + 4, rect.w() - 6, textColor);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick, PanelLayout layout) {
        if (event.button() != 0) {
            return false;
        }
        List<Identifier> spells = ClientMagicState.allSpells();
        if (listPane.handleClick(event.x(), event.y(), layout, spells)) {
            return true;
        }
        Identifier selectedId = listPane.selectedSpell(spells);
        MagicData data = ClientMagicState.data();
        if (selectedId == null || !data.hasLearned(selectedId)) {
            return false;
        }
        PanelLayout.Rect detail = layout.detail();
        int detailLeft = detail.x();
        int detailW = detail.width();
        int bindY = detail.bottom() - 49;
        SpellSlot[] allSlots = SpellSlot.values();
        for (int index = 0; index < allSlots.length; index++) {
            SlotRect rect = slotButtonRect(detailLeft, detailW, bindY, index);
            if (event.x() >= rect.x() && event.x() < rect.x() + rect.w() && event.y() >= rect.y() && event.y() < rect.y() + rect.h()) {
                SpellSlot slot = allSlots[index];
                boolean boundHere = data.spellIn(slot).filter(selectedId::equals).isPresent();
                ClientPacketDistributor.sendToServer(new BindSpellPayload(slot, boundHere ? Optional.empty() : Optional.of(selectedId)));
                PanelTheme.playClick();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY, PanelLayout layout) {
        return listPane.handleScroll(scrollY, layout, ClientMagicState.allSpells());
    }

    static Component formatStatLine(ClientMagicState.StatDisplay statDisplay) {
        SpellStat stat = statDisplay.stat();
        String number = ClientMagicState.formatStatValue(stat, statDisplay.value());
        Component valueComp = switch (stat.format()) {
            case SECONDS -> Component.translatable("screen.tcmagic.unit.seconds", number);
            case BLOCKS -> Component.translatable("screen.tcmagic.unit.blocks", number);
            case PERCENT -> Component.translatable("screen.tcmagic.unit.percent", number);
            case COUNT -> Component.translatable("screen.tcmagic.unit.count", number);
            case NUMBER -> Component.literal(number);
        };
        return Component.translatable("screen.tcmagic.stat.entry", Component.translatable(stat.translationKey()), valueComp);
    }

    private static int drawTagsRow(GuiGraphicsExtractor graphics, Font font, int x, int y, int maxW, List<Identifier> tags) {
        if (tags.isEmpty()) {
            return 0;
        }
        int cursorX = x;
        int cursorY = y;
        int rows = 1;
        for (Identifier tagId : tags) {
            Component label = Component.translatable("spell_tag." + tagId.getNamespace() + "." + tagId.getPath());
            int pillW = Math.max(28, 16 + Math.round(font.width(label) * 0.85F) + 4);
            if (cursorX + pillW > x + maxW && cursorX > x) {
                if (rows >= 2) {
                    break;
                }
                cursorX = x;
                cursorY += 13;
                rows++;
            }
            PanelTheme.drawTagPlate(graphics, cursorX, cursorY, pillW);
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    TalentIcons.tagTexture(tagId),
                    cursorX + 3, cursorY + 1,
                    0, 0,
                    9, 9,
                    16, 16,
                    16, 16);
            graphics.pose().pushMatrix();
            graphics.pose().translate(cursorX + 14.0F, cursorY + 2.0F);
            graphics.pose().scale(0.85F, 0.85F);
            graphics.text(font, label, 0, 0, PanelTheme.COLOR_TEXT, false);
            graphics.pose().popMatrix();
            cursorX += pillW + 3;
        }
        return rows * 11 + (rows - 1) * 2;
    }

    private static int drawScaledWordWrap(
            GuiGraphicsExtractor graphics,
            Font font,
            Component text,
            int x,
            int y,
            int maxWidth,
            float scale,
            int color) {
        int wrapW = Math.max(40, Math.round(maxWidth / scale));
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.textWithWordWrap(font, text, 0, 0, wrapW, color, false);
        graphics.pose().popMatrix();
        int lines = Math.max(1, font.split(text, wrapW).size());
        return Math.round(lines * 9 * scale);
    }

    private static SlotRect slotButtonRect(int detailLeft, int detailW, int bindY, int index) {
        if (index < 2) {
            int gap = 6;
            int btnW = (detailW - 4 - gap) / 2;
            return new SlotRect(detailLeft + 2 + index * (btnW + gap), bindY + 12, btnW, 16);
        }
        int col = index - 2;
        int gap = 4;
        int btnW = (detailW - 4 - gap * 4) / 5;
        return new SlotRect(detailLeft + 2 + col * (btnW + gap), bindY + 32, btnW, 16);
    }

    private record SlotRect(int x, int y, int w, int h) {
    }
}
