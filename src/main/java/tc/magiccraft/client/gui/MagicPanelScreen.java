package tc.magiccraft.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import tc.magiccraft.client.ClientKeybinds;
import tc.magiccraft.client.ClientMagicState;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.network.AllocateTalentPayload;
import tc.magiccraft.core.network.BindSpellPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSlot;
import tc.magiccraft.core.progression.MagicProgress;
import tc.magiccraft.core.progression.TalentNode;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.progression.TalentTree;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellText;
import tc.magiccraft.core.spell.SpellValues;

/**
 * The main magic panel (default K) with three tabs: Spell Book, Attributes, and Talent Tree.
 */
public final class MagicPanelScreen extends Screen {
    public enum Tab {
        SPELL_BOOK("screen.tcmagic.tab.spell_book"),
        ATTRIBUTES("screen.tcmagic.tab.attributes"),
        TALENT_TREE("screen.tcmagic.tab.talent_tree");

        private final String translationKey;

        Tab(String translationKey) {
            this.translationKey = translationKey;
        }

        public Component title() {
            return Component.translatable(translationKey);
        }
    }

    private static final int PANEL_W = 344;
    private static final int PANEL_H = 216;
    private static final int TAB_H = 20;
    private static final int LIST_W = 134;
    private static final int ROW_H = 24;
    private static final int NODE_SIZE = 24;
    private static final int RESET_BTN_W = 38;
    private static final int RESET_BTN_H = 14;

    private Tab activeTab = Tab.SPELL_BOOK;
    private int selectedIndex;
    private int scrollOffset;
    private double panX;
    private double panY;
    private double zoom = 1.0;
    private boolean draggingTree;
    private boolean dragMoved;

    public MagicPanelScreen() {
        super(Component.translatable("screen.tcmagic.main_panel"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(0, 0, width, height, 0x86070910);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int left = panelLeft();
        int top = panelTop();

        // Outer frame
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xEE111520);
        graphics.outline(left, top, PANEL_W, PANEL_H, 0xFF475372);

        drawTabs(graphics, left, top, mouseX, mouseY);

        int bodyTop = top + TAB_H + 6;
        int bodyBottom = top + PANEL_H - 8;
        switch (activeTab) {
            case SPELL_BOOK -> drawSpellBook(graphics, left + 8, bodyTop, left + PANEL_W - 8, bodyBottom, mouseX, mouseY);
            case ATTRIBUTES -> drawAttributesTab(graphics, left + 8, bodyTop, left + PANEL_W - 8, bodyBottom);
            case TALENT_TREE -> drawTalentTreeTab(graphics, left + 8, bodyTop, left + PANEL_W - 8, bodyBottom, mouseX, mouseY);
        }
    }

    private void drawTabs(GuiGraphicsExtractor graphics, int left, int top, int mouseX, int mouseY) {
        Tab[] tabs = Tab.values();
        int tabWidth = PANEL_W / tabs.length;
        for (int index = 0; index < tabs.length; index++) {
            Tab tab = tabs[index];
            int tx = left + index * tabWidth;
            int tw = (index == tabs.length - 1) ? (PANEL_W - index * tabWidth) : tabWidth;
            boolean selected = tab == activeTab;
            boolean hovered = mouseX >= tx && mouseX < tx + tw && mouseY >= top && mouseY < top + TAB_H;
            int bg = selected ? 0xFF1E263B : (hovered ? 0xFF181F30 : 0xFF0E121B);
            graphics.fill(tx, top, tx + tw, top + TAB_H, bg);
            graphics.outline(tx, top, tw, TAB_H, selected ? 0xFFFFD166 : 0xFF39445E);
            Component label = tab.title();
            graphics.centeredText(font, label, tx + tw / 2, top + 6, selected ? 0xFFFFE799 : 0xFFB8C4DC);
        }
    }

    private void drawSpellBook(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int mouseX, int mouseY) {
        List<Identifier> spells = ClientMagicState.allSpells();
        MagicData data = ClientMagicState.data();
        if (spells.isEmpty()) {
            return;
        }
        selectedIndex = Math.clamp(selectedIndex, 0, spells.size() - 1);

        // Left spell list
        int listRight = left + LIST_W;
        graphics.fill(left, top, listRight, bottom, 0xFF0B0E16);
        graphics.outline(left, top, LIST_W, bottom - top, 0xFF303950);

        int visibleRows = (bottom - top - 4) / ROW_H;
        int maxScroll = Math.max(0, spells.size() - visibleRows);
        scrollOffset = Math.clamp(scrollOffset, 0, maxScroll);

        for (int row = 0; row < visibleRows && scrollOffset + row < spells.size(); row++) {
            int index = scrollOffset + row;
            Identifier spellId = spells.get(index);
            ClientMagicState.SpellBookEntry entry = ClientMagicState.spellEntry(spellId, data);
            int ry = top + 2 + row * ROW_H;
            boolean isSelected = index == selectedIndex;
            boolean isHovered = mouseX >= left + 2 && mouseX < listRight - 2 && mouseY >= ry && mouseY < ry + ROW_H - 1;

            int rowBg = isSelected ? 0xFF25304A : (isHovered ? 0xFF192033 : 0xFF111623);
            graphics.fill(left + 2, ry, listRight - 2, ry + ROW_H - 2, rowBg);
            if (isSelected) {
                graphics.outline(left + 2, ry, LIST_W - 4, ROW_H - 2, 0xFFFFD166);
            }

            if (entry.learned()) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, ClientMagicState.spellIcon(spellId), left + 6, ry + 3, 0, 0, 16, 16, 16, 16);
                graphics.text(font, SpellText.name(spellId), left + 26, ry + 7, 0xFFEAF0FA, false);
            } else {
                graphics.fill(left + 6, ry + 3, left + 22, ry + 19, 0xFF1C2230);
                graphics.outline(left + 6, ry + 3, 16, 16, 0xFF343D54);
                graphics.centeredText(font, "?", left + 14, ry + 7, 0xFF6B7691);
                graphics.text(font, Component.translatable("screen.tcmagic.spell_book.locked"), left + 26, ry + 7, 0xFF6F7A94, false);
            }
        }

        // Right spell detail + slot binder
        int detailLeft = listRight + 8;
        int detailW = right - detailLeft;
        graphics.fill(detailLeft, top, right, bottom, 0xFF0E131E);
        graphics.outline(detailLeft, top, detailW, bottom - top, 0xFF303950);

        Identifier selectedId = spells.get(selectedIndex);
        ClientMagicState.SpellBookEntry selected = ClientMagicState.spellEntry(selectedId, data, Minecraft.getInstance().player);
        if (!selected.learned()) {
            graphics.centeredText(font, Component.translatable("screen.tcmagic.spell_book.locked_title"), detailLeft + detailW / 2, top + 58, 0xFFA2AEC8);
            graphics.textWithWordWrap(font, Component.translatable("screen.tcmagic.spell_book.locked_desc"), detailLeft + 14, top + 78, detailW - 28, 0xFF707B96, false);
            return;
        }

        graphics.fill(detailLeft + 10, top + 10, detailLeft + 30, top + 30, 0xFF192133);
        graphics.outline(detailLeft + 10, top + 10, 20, 20, 0xFF4F5D80);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ClientMagicState.spellIcon(selectedId), detailLeft + 12, top + 12, 0, 0, 16, 16, 16, 16);

        graphics.text(font, SpellText.name(selectedId), detailLeft + 36, top + 11, 0xFFFFE799, true);
        CastForm form = selected.form().orElseThrow();
        graphics.text(font, Component.translatable("screen.tcmagic.form." + form.name().toLowerCase(Locale.ROOT)), detailLeft + 36, top + 23, 0xFF8CC8FF, false);

        graphics.textWithWordWrap(font, SpellText.description(selectedId), detailLeft + 10, top + 38, detailW - 20, 0xFFD4DDF0, false);

        SpellValues values = selected.values().orElseThrow();
        int statsY = top + 78;
        graphics.fill(detailLeft + 10, statsY, right - 10, statsY + 38, 0xFF141B29);
        graphics.outline(detailLeft + 10, statsY, detailW - 20, 38, 0xFF2E3850);
        String cdValue = formatSeconds(values.cooldownTicks());
        String rangeValue = values.range() > 0 ? String.format(Locale.ROOT, "%.0f", values.range()) : "—";
        String durValue = values.durationTicks() > 0 ? formatSeconds(values.durationTicks()) : "—";
        graphics.text(font, Component.translatable("screen.tcmagic.stat.cooldown", cdValue), detailLeft + 16, statsY + 6, 0xFFBFD0EA, false);
        graphics.text(font, Component.translatable("screen.tcmagic.stat.range", rangeValue), detailLeft + 16, statsY + 16, 0xFFBFD0EA, false);
        graphics.text(font, Component.translatable("screen.tcmagic.stat.duration", durValue), detailLeft + 16, statsY + 26, 0xFFBFD0EA, false);

        // Slot binding bar
        int bindY = top + 124;
        graphics.text(font, Component.translatable("screen.tcmagic.spell_book.bind_title"), detailLeft + 10, bindY, 0xFFE6ECF8, false);
        SpellSlot[] allSlots = SpellSlot.values();
        for (int index = 0; index < allSlots.length; index++) {
            SpellSlot slot = allSlots[index];
            int col = index < 2 ? index : (index - 2);
            int row = index < 2 ? 0 : 1;
            int btnW = row == 0 ? 78 : 30;
            int bx = detailLeft + 10 + col * (btnW + 4);
            int by = bindY + 13 + row * 22;
            int btnH = 18;
            boolean boundHere = data.spellIn(slot).filter(selectedId::equals).isPresent();
            boolean occupiedByOther = !boundHere && data.spellIn(slot).isPresent();
            boolean hovered = mouseX >= bx && mouseX < bx + btnW && mouseY >= by && mouseY < by + btnH;

            int bg = boundHere ? 0xFF2E2A4A : (hovered ? 0xFF232E47 : 0xFF151C2B);
            int border = boundHere ? 0xFFFFD166 : (occupiedByOther ? 0xFF6B7DA8 : 0xFF3A445E);
            graphics.fill(bx, by, bx + btnW, by + btnH, bg);
            graphics.outline(bx, by, btnW, btnH, border);
            String label = row == 0 ? ClientKeybinds.fullSlotName(slot).getString() : ClientKeybinds.shortLabel(slot);
            graphics.centeredText(font, label, bx + btnW / 2, by + 5, boundHere ? 0xFFFFF2B2 : 0xFFD9E2F4);
        }
    }

    private void drawAttributesTab(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, 0xFF0C1019);
        graphics.outline(left, top, right - left, bottom - top, 0xFF303950);

        MagicData data = ClientMagicState.data();
        TalentTree tree = ClientMagicState.talentTree();
        Player player = Minecraft.getInstance().player;
        int remainingPoints = TalentProgress.remainingPoints(data, tree);
        int innerW = right - left - 20;
        int x0 = left + 10;

        graphics.fill(x0, top + 8, right - 10, top + 54, 0xFF131A28);
        graphics.outline(x0, top + 8, innerW, 46, 0xFF35425E);

        graphics.text(font, Component.translatable("screen.tcmagic.attributes.level", data.level(), MagicProgress.MAX_LEVEL),
                x0 + 10, top + 15, 0xFFFFE799, true);
        Component pointsText = Component.translatable("screen.tcmagic.attributes.points", remainingPoints);
        int ptsW = font.width(pointsText);
        graphics.text(font, pointsText, right - 20 - ptsW, top + 15, remainingPoints > 0 ? 0xFF66E3FF : 0xFF8C97B2, false);

        int barX = x0 + 10;
        int barY = top + 30;
        int barW = innerW - 20;
        int barH = 8;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF080B12);
        graphics.outline(barX, barY, barW, barH, 0xFF384564);

        boolean maxed = data.level() >= MagicProgress.MAX_LEVEL;
        int required = MagicProgress.requiredProficiency(data.level());
        float fillFrac = maxed ? 1.0F : (required > 0 ? Mth.clamp((float) data.proficiency() / required, 0.0F, 1.0F) : 0.0F);
        int fillW = Math.round((barW - 2) * fillFrac);
        if (fillW > 0) {
            graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, maxed ? 0xFFE8B948 : 0xFF4CA8FF);
        }
        Component profLabel = maxed
                ? Component.translatable("screen.tcmagic.attributes.proficiency_max")
                : Component.translatable("screen.tcmagic.attributes.proficiency", data.proficiency(), required);
        graphics.text(font, profLabel, barX, top + 41, 0xFFB8C6DF, false);

        double spellPower = player != null ? MagicAttributes.spellPower(player) : MagicAttributes.DEFAULT_SPELL_POWER;
        double rawCdr = player != null ? MagicAttributes.rawCooldownReduction(player) : MagicAttributes.DEFAULT_COOLDOWN_REDUCTION;
        double effCdr = player != null ? MagicAttributes.effectiveCooldownReduction(player) : MagicAttributes.DEFAULT_COOLDOWN_REDUCTION;
        double castRange = player != null ? MagicAttributes.castRangeMultiplier(player) : MagicAttributes.DEFAULT_CAST_RANGE;
        double profGain = player != null ? MagicAttributes.proficiencyGain(player) : MagicAttributes.DEFAULT_PROFICIENCY_GAIN;

        int gap = 8;
        int cardW = (innerW - gap) / 2;
        int cardH = 54;
        int row1Y = top + 62;
        int row2Y = row1Y + cardH + gap;

        drawAttributeCard(graphics, x0, row1Y, cardW, cardH,
                Component.translatable("attribute.name.tcmagic.spell_power"),
                String.format(Locale.ROOT, "%.2fx", spellPower),
                Component.translatable("screen.tcmagic.attributes.spell_power.desc"),
                0xFFFFB86B);

        String cdrVal = rawCdr > MagicAttributes.MAX_COOLDOWN_REDUCTION + 1.0E-4
                ? String.format(Locale.ROOT, "%.0f%% (cap 50%%)", effCdr * 100.0)
                : String.format(Locale.ROOT, "%.0f%%", effCdr * 100.0);
        drawAttributeCard(graphics, x0 + cardW + gap, row1Y, cardW, cardH,
                Component.translatable("attribute.name.tcmagic.cooldown_reduction"),
                cdrVal,
                Component.translatable("screen.tcmagic.attributes.cooldown_reduction.desc"),
                0xFF66D9FF);

        drawAttributeCard(graphics, x0, row2Y, cardW, cardH,
                Component.translatable("attribute.name.tcmagic.cast_range"),
                String.format(Locale.ROOT, "%.2fx", castRange),
                Component.translatable("screen.tcmagic.attributes.cast_range.desc"),
                0xFFC58BFF);

        drawAttributeCard(graphics, x0 + cardW + gap, row2Y, cardW, cardH,
                Component.translatable("attribute.name.tcmagic.proficiency_gain"),
                String.format(Locale.ROOT, "%.2fx", profGain),
                Component.translatable("screen.tcmagic.attributes.proficiency_gain.desc"),
                0xFF8BE2FF);
    }

    private void drawAttributeCard(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int w,
            int h,
            Component name,
            String valueText,
            Component desc,
            int accentColor) {
        graphics.fill(x, y, x + w, y + h, 0xFF121826);
        graphics.outline(x, y, w, h, 0xFF2D3750);
        graphics.fill(x + 1, y + 1, x + 4, y + h - 1, accentColor);
        graphics.text(font, name, x + 9, y + 7, 0xFFE6EEF9, true);
        int valW = font.width(valueText);
        graphics.text(font, valueText, x + w - 8 - valW, y + 7, accentColor, true);
        graphics.textWithWordWrap(font, desc, x + 9, y + 21, w - 16, 0xFF99A6C0, false);
    }

    private void drawTalentTreeTab(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int mouseX, int mouseY) {
        graphics.fill(left, top, right, bottom, 0xFF0A0E17);
        graphics.outline(left, top, right - left, bottom - top, 0xFF303950);

        MagicData data = ClientMagicState.data();
        TalentTree tree = ClientMagicState.talentTree();
        int headerH = 20;
        graphics.fill(left + 1, top + 1, right - 1, top + headerH, 0xFF121826);
        graphics.horizontalLine(left + 1, right - 2, top + headerH, 0xFF2D3750);

        int remaining = TalentProgress.remainingPoints(data, tree);
        int allocatedCount = (int) tree.nodes().stream().filter(node -> data.talents().contains(node.id())).count();
        graphics.text(font, Component.translatable("screen.tcmagic.talents.header", remaining, allocatedCount, tree.nodes().size()),
                left + 8, top + 6, remaining > 0 ? 0xFFFFE599 : 0xFFD4DEEE, false);

        int centerBtnX = right - RESET_BTN_W - 6;
        int centerBtnY = top + 3;
        boolean btnHover = mouseX >= centerBtnX && mouseX < centerBtnX + RESET_BTN_W && mouseY >= centerBtnY && mouseY < centerBtnY + RESET_BTN_H;
        graphics.fill(centerBtnX, centerBtnY, centerBtnX + RESET_BTN_W, centerBtnY + RESET_BTN_H, btnHover ? 0xFF24304A : 0xFF161E2F);
        graphics.outline(centerBtnX, centerBtnY, RESET_BTN_W, RESET_BTN_H, 0xFF475778);
        graphics.centeredText(font, Component.translatable("screen.tcmagic.talents.center"), centerBtnX + RESET_BTN_W / 2, centerBtnY + 3, 0xFFDCE5F5);

        int canvasLeft = left + 1;
        int canvasTop = top + headerH + 1;
        int canvasRight = right - 1;
        int canvasBottom = bottom - 1;

        if (tree.isEmpty()) {
            graphics.centeredText(font, Component.translatable("screen.tcmagic.talents.empty"),
                    (canvasLeft + canvasRight) / 2, (canvasTop + canvasBottom) / 2 - 4, 0xFF8C97B2);
            return;
        }

        double originX = (canvasLeft + canvasRight) * 0.5 + panX;
        double originY = (canvasTop + canvasBottom) * 0.5 + panY;

        graphics.enableScissor(canvasLeft, canvasTop, canvasRight, canvasBottom);

        for (TalentNode node : tree.nodes()) {
            TalentProgress.NodeState state = TalentProgress.stateOf(node, data, tree);
            int x1 = (int) Math.round(originX + node.x() * zoom);
            int y1 = (int) Math.round(originY + node.y() * zoom);
            for (Identifier prereqId : node.prerequisites()) {
                TalentNode prereq = tree.node(prereqId).orElse(null);
                if (prereq == null) {
                    continue;
                }
                int x0 = (int) Math.round(originX + prereq.x() * zoom);
                int y0 = (int) Math.round(originY + prereq.y() * zoom);
                boolean prereqDone = data.talents().contains(prereqId);
                int lineColor;
                if (state == TalentProgress.NodeState.ALLOCATED && prereqDone) {
                    lineColor = 0xFFE8B948;
                } else if (state == TalentProgress.NodeState.AVAILABLE && prereqDone) {
                    lineColor = 0xFF52C8FF;
                } else if (prereqDone) {
                    lineColor = 0xFF4F648C;
                } else {
                    lineColor = 0xFF283249;
                }
                drawLine(graphics, x0, y0, x1, y1, lineColor);
            }
        }

        TalentNode hoveredNode = null;
        TalentProgress.NodeState hoveredState = null;
        boolean mouseInsideCanvas = mouseX >= canvasLeft && mouseX < canvasRight && mouseY >= canvasTop && mouseY < canvasBottom;
        float pulse = 0.5F + 0.5F * Mth.sin(Util.getMillis() * 0.006F);

        for (TalentNode node : tree.nodes()) {
            TalentProgress.NodeState state = TalentProgress.stateOf(node, data, tree);
            int cx = (int) Math.round(originX + node.x() * zoom);
            int cy = (int) Math.round(originY + node.y() * zoom);
            int size = Math.max(14, (int) Math.round(NODE_SIZE * zoom));
            int nx = cx - size / 2;
            int ny = cy - size / 2;

            boolean isHovered = mouseInsideCanvas && mouseX >= nx && mouseX < nx + size && mouseY >= ny && mouseY < ny + size;
            if (isHovered) {
                hoveredNode = node;
                hoveredState = state;
            }

            int bg;
            int border;
            switch (state) {
                case ALLOCATED -> {
                    bg = isHovered ? 0xFF2B2846 : 0xFF20203A;
                    border = 0xFFFFD166;
                }
                case AVAILABLE -> {
                    bg = isHovered ? 0xFF1D324D : 0xFF132238;
                    border = lerpRgb(0x3D9EDB, 0x8CE6FF, isHovered ? 1.0F : pulse);
                }
                default -> {
                    bg = isHovered ? 0xFF161C29 : 0xFF0E131D;
                    border = isHovered ? 0xFF516080 : 0xFF303950;
                }
            }

            graphics.fill(nx, ny, nx + size, ny + size, bg);
            graphics.outline(nx, ny, size, size, border);

            int iconSize = Math.max(10, Math.round(16 * (float) zoom));
            int ix = cx - iconSize / 2;
            int iy = cy - iconSize / 2;
            if (node.icon().isPresent()) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, node.icon().get(), ix, iy, 0, 0, iconSize, iconSize, iconSize, iconSize);
                if (state == TalentProgress.NodeState.LOCKED) {
                    graphics.fill(nx + 1, ny + 1, nx + size - 1, ny + size - 1, 0x88070A10);
                }
            } else {
                int glyphColor = switch (state) {
                    case ALLOCATED -> 0xFFFFE599;
                    case AVAILABLE -> 0xFF8CE6FF;
                    case LOCKED -> 0xFF6B7792;
                };
                graphics.centeredText(font, "✦", cx, cy - 4, glyphColor);
            }

            if (node.cost() > 1) {
                String costStr = String.valueOf(node.cost());
                graphics.text(font, costStr, nx + size - font.width(costStr) - 1, ny + size - 8,
                        state == TalentProgress.NodeState.ALLOCATED ? 0xFFFFD166 : 0xFFD9E3F4, true);
            }
        }

        graphics.disableScissor();

        if (hoveredNode != null && hoveredState != null) {
            graphics.setComponentTooltipForNextFrame(font, buildTalentTooltip(hoveredNode, hoveredState, data, tree), mouseX, mouseY);
        }
    }

    private List<Component> buildTalentTooltip(TalentNode node, TalentProgress.NodeState state, MagicData data, TalentTree tree) {
        List<Component> lines = new ArrayList<>();
        ChatFormatting titleColor = switch (state) {
            case ALLOCATED -> ChatFormatting.GOLD;
            case AVAILABLE -> ChatFormatting.AQUA;
            case LOCKED -> ChatFormatting.GRAY;
        };
        lines.add(resolveNodeText(node.name()).copy().withStyle(titleColor, ChatFormatting.BOLD));

        if (!node.description().isBlank()) {
            lines.add(resolveNodeText(node.description()).copy().withStyle(ChatFormatting.GRAY));
        }

        for (TalentNode.ModifierSpec spec : node.modifiers()) {
            Holder<Attribute> attr = BuiltInRegistries.ATTRIBUTE.get(spec.attribute()).orElse(null);
            Component attrName = attr != null
                    ? Component.translatable(attr.value().getDescriptionId())
                    : Component.literal(spec.attribute().toString());
            lines.add(Component.literal("+ " + formatModifier(spec) + " ")
                    .append(attrName)
                    .withStyle(ChatFormatting.BLUE));
        }

        int remaining = TalentProgress.remainingPoints(data, tree);
        lines.add(Component.translatable("screen.tcmagic.talents.cost", node.cost())
                .withStyle(remaining >= node.cost() || state == TalentProgress.NodeState.ALLOCATED ? ChatFormatting.YELLOW : ChatFormatting.RED));

        Component statusLine = switch (state) {
            case ALLOCATED -> Component.translatable("screen.tcmagic.talents.status.allocated").withStyle(ChatFormatting.GOLD);
            case AVAILABLE -> Component.translatable("screen.tcmagic.talents.status.available").withStyle(ChatFormatting.AQUA);
            case LOCKED -> {
                if (!TalentProgress.prerequisitesMet(node, data)) {
                    yield Component.translatable("screen.tcmagic.talents.status.need_prereq").withStyle(ChatFormatting.RED);
                }
                yield Component.translatable("screen.tcmagic.talents.status.need_points").withStyle(ChatFormatting.RED);
            }
        };
        lines.add(statusLine);
        return lines;
    }

    private static Component resolveNodeText(String keyOrLiteral) {
        return I18n.exists(keyOrLiteral) ? Component.translatable(keyOrLiteral) : Component.literal(keyOrLiteral);
    }

    private static String formatModifier(TalentNode.ModifierSpec spec) {
        if (spec.operation() == AttributeModifier.Operation.ADD_VALUE) {
            if (spec.attribute().getPath().equals("cooldown_reduction")) {
                return String.format(Locale.ROOT, "%.0f%%", spec.amount() * 100.0);
            }
            return String.format(Locale.ROOT, "%.2f", spec.amount());
        }
        return String.format(Locale.ROOT, "%.0f%%", spec.amount() * 100.0);
    }

    private void drawLine(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double length = Math.hypot(dx, dy);
        if (length < 1.0) {
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(x0, y0);
        graphics.pose().rotate((float) Math.atan2(dy, dx));
        graphics.fill(0, -1, (int) Math.ceil(length), 1, color);
        graphics.pose().popMatrix();
    }

    private static int lerpRgb(int rgbA, int rgbB, float t) {
        int r = (int) Mth.lerp(t, (rgbA >> 16) & 0xFF, (rgbB >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (rgbA >> 8) & 0xFF, (rgbB >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, rgbA & 0xFF, rgbB & 0xFF);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int left = panelLeft();
            int top = panelTop();
            if (event.y() >= top && event.y() < top + TAB_H && event.x() >= left && event.x() < left + PANEL_W) {
                Tab[] tabs = Tab.values();
                int tabIdx = Math.clamp((int) ((event.x() - left) / (PANEL_W / (double) tabs.length)), 0, tabs.length - 1);
                activeTab = tabs[tabIdx];
                draggingTree = false;
                playClick();
                return true;
            }
            if (activeTab == Tab.SPELL_BOOK && handleSpellBookClick(event.x(), event.y())) {
                return true;
            }
            if (activeTab == Tab.TALENT_TREE && handleTalentTreeClick(event.x(), event.y())) {
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (activeTab == Tab.TALENT_TREE && draggingTree && event.button() == 0) {
            if (Math.abs(dx) > 0.2 || Math.abs(dy) > 0.2) {
                dragMoved = true;
            }
            panX = Mth.clamp(panX + dx, -360.0, 360.0);
            panY = Mth.clamp(panY + dy, -360.0, 360.0);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (activeTab == Tab.TALENT_TREE && event.button() == 0 && draggingTree) {
            boolean shouldClickNode = !dragMoved;
            draggingTree = false;
            dragMoved = false;
            if (shouldClickNode) {
                tryAllocateHoveredNode(event.x(), event.y());
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    private boolean handleTalentTreeClick(double mouseX, double mouseY) {
        int left = panelLeft() + 8;
        int right = panelLeft() + PANEL_W - 8;
        int top = panelTop() + TAB_H + 6;
        int bottom = panelTop() + PANEL_H - 8;
        int centerBtnX = right - RESET_BTN_W - 6;
        int centerBtnY = top + 3;
        if (mouseX >= centerBtnX && mouseX < centerBtnX + RESET_BTN_W && mouseY >= centerBtnY && mouseY < centerBtnY + RESET_BTN_H) {
            panX = 0.0;
            panY = 0.0;
            zoom = 1.0;
            playClick();
            return true;
        }
        int canvasTop = top + 21;
        if (mouseX >= left + 1 && mouseX < right - 1 && mouseY >= canvasTop && mouseY < bottom - 1) {
            draggingTree = true;
            dragMoved = false;
            return true;
        }
        return false;
    }

    private void tryAllocateHoveredNode(double mouseX, double mouseY) {
        int left = panelLeft() + 8;
        int right = panelLeft() + PANEL_W - 8;
        int top = panelTop() + TAB_H + 6;
        int bottom = panelTop() + PANEL_H - 8;
        int canvasLeft = left + 1;
        int canvasTop = top + 21;
        int canvasRight = right - 1;
        int canvasBottom = bottom - 1;
        if (mouseX < canvasLeft || mouseX >= canvasRight || mouseY < canvasTop || mouseY >= canvasBottom) {
            return;
        }
        TalentTree tree = ClientMagicState.talentTree();
        MagicData data = ClientMagicState.data();
        double originX = (canvasLeft + canvasRight) * 0.5 + panX;
        double originY = (canvasTop + canvasBottom) * 0.5 + panY;
        int size = Math.max(14, (int) Math.round(NODE_SIZE * zoom));

        for (TalentNode node : tree.nodes()) {
            int cx = (int) Math.round(originX + node.x() * zoom);
            int cy = (int) Math.round(originY + node.y() * zoom);
            int nx = cx - size / 2;
            int ny = cy - size / 2;
            if (mouseX >= nx && mouseX < nx + size && mouseY >= ny && mouseY < ny + size) {
                if (TalentProgress.stateOf(node, data, tree) == TalentProgress.NodeState.AVAILABLE) {
                    ClientPacketDistributor.sendToServer(new AllocateTalentPayload(node.id()));
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F));
                }
                return;
            }
        }
    }

    private boolean handleSpellBookClick(double mouseX, double mouseY) {
        List<Identifier> spells = ClientMagicState.allSpells();
        if (spells.isEmpty()) {
            return false;
        }
        int left = panelLeft() + 8;
        int top = panelTop() + TAB_H + 6;
        int bottom = panelTop() + PANEL_H - 8;
        int listRight = left + LIST_W;

        if (mouseX >= left + 2 && mouseX < listRight - 2 && mouseY >= top + 2 && mouseY < bottom) {
            int row = (int) ((mouseY - (top + 2)) / ROW_H);
            int index = scrollOffset + row;
            if (index >= 0 && index < spells.size()) {
                selectedIndex = index;
                playClick();
                return true;
            }
        }

        MagicData data = ClientMagicState.data();
        Identifier selectedId = spells.get(Math.clamp(selectedIndex, 0, spells.size() - 1));
        if (!data.hasLearned(selectedId)) {
            return false;
        }
        int detailLeft = listRight + 8;
        int bindY = top + 124;
        SpellSlot[] allSlots = SpellSlot.values();
        for (int index = 0; index < allSlots.length; index++) {
            SpellSlot slot = allSlots[index];
            int col = index < 2 ? index : (index - 2);
            int row = index < 2 ? 0 : 1;
            int btnW = row == 0 ? 78 : 30;
            int bx = detailLeft + 10 + col * (btnW + 4);
            int by = bindY + 13 + row * 22;
            if (mouseX >= bx && mouseX < bx + btnW && mouseY >= by && mouseY < by + 18) {
                boolean boundHere = data.spellIn(slot).filter(selectedId::equals).isPresent();
                ClientPacketDistributor.sendToServer(new BindSpellPayload(slot, boundHere ? Optional.empty() : Optional.of(selectedId)));
                playClick();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (activeTab == Tab.SPELL_BOOK) {
            int visibleRows = (PANEL_H - TAB_H - 18) / ROW_H;
            int maxScroll = Math.max(0, ClientMagicState.allSpells().size() - visibleRows);
            scrollOffset = Math.clamp(scrollOffset - (int) Math.signum(scrollY), 0, maxScroll);
            return true;
        }
        if (activeTab == Tab.TALENT_TREE) {
            zoom = Mth.clamp(zoom + Math.signum(scrollY) * 0.12, 0.65, 1.45);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ClientKeybinds.MAIN_PANEL.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private int panelLeft() {
        return (width - PANEL_W) / 2;
    }

    private int panelTop() {
        return (height - PANEL_H) / 2;
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static String formatSeconds(int ticks) {
        double seconds = ticks / (double) SpellValues.TICKS_PER_SECOND;
        return seconds == Math.rint(seconds)
                ? String.valueOf((int) seconds)
                : String.format(Locale.ROOT, "%.1f", seconds);
    }
}
