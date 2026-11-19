package tc.magiccraft.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.joml.Matrix3x2f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import tc.magiccraft.client.ClientKeybinds;
import tc.magiccraft.client.ClientMagicState;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.network.BindSpellPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSlot;
import tc.magiccraft.core.spell.SpellText;

/**
 * Circular sector spell wheel for quick mouse and hotkey binding. Learned spells fill a seamless
 * 360-degree annular ring around a circular hub. Supports hold-and-release and tap-to-toggle.
 */
public final class SpellWheelScreen extends Screen {
    private static final double INNER_RADIUS = 41.0;
    private static final double OUTER_RADIUS = 112.0;
    private static final double HOVER_OUTER_RADIUS = 117.0;
    private static final double ITEM_RADIUS = 77.0;
    private static final double HUB_RADIUS = 38.0;
    private static final double SECTOR_GAP_RAD = 0.022;
    private static final int HOLD_TICKS_THRESHOLD = 4;

    private final boolean openedWithHold;
    private boolean tapMode;
    private boolean interacted;
    private int ticksOpen;
    private int lastHovered = -1;
    private int currentPage;

    public SpellWheelScreen(boolean openedWithHold) {
        super(Component.translatable("screen.tcmagic.spell_wheel"));
        this.openedWithHold = openedWithHold;
        this.tapMode = !openedWithHold;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        ticksOpen++;
        if (openedWithHold && !tapMode && !ClientKeybinds.SPELL_WHEEL.isDown() && (interacted || ticksOpen >= HOLD_TICKS_THRESHOLD)) {
            onClose();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(0, 0, width, height, 0x6A060810);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        MagicData data = ClientMagicState.data();
        List<Identifier> entries = SpellWheelLayout.wheelEntries(data.learnedSpells());
        double cx = width / 2.0;
        double cy = height / 2.0;
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());

        if (entries.isEmpty()) {
            lastHovered = -1;
            graphics.submitGuiElementRenderState(RadialSectorRenderState.circle(pose, cx, cy, 56.0, 0xCC111624, 0xCC0B0E17, null));
            graphics.submitGuiElementRenderState(RadialSectorRenderState.sector(pose, cx, cy, 55.0, 56.5, 0.0, Math.PI * 2.0, 0xFF475473, 0xFF475473, null));
            graphics.nextStratum();
            graphics.centeredText(font, Component.translatable("screen.tcmagic.spell_wheel.empty"), width / 2, height / 2 - 10, 0xFFE4E8F5);
            graphics.centeredText(font,
                    Component.translatable("screen.tcmagic.spell_wheel.close_hint", ClientKeybinds.SPELL_WHEEL.getTranslatedKeyMessage()),
                    width / 2, height / 2 + 8, 0xFF98A3BC);
            return;
        }

        int pages = SpellWheelLayout.pageCount(entries.size());
        currentPage = SpellWheelLayout.clampPage(currentPage, entries.size());
        List<Identifier> pageSpells = SpellWheelLayout.pageSlice(entries, currentPage);
        long gameTime = ClientMagicState.gameTime();
        int count = pageSpells.size();
        int hovered = SpellWheelLayout.hoveredIndex(mouseX, mouseY, cx, cy, count, INNER_RADIUS, HOVER_OUTER_RADIUS);
        lastHovered = hovered;

        double sectorSpan = (2.0 * Math.PI) / count;
        double gap = count > 1 ? Math.min(SECTOR_GAP_RAD, sectorSpan * 0.12) : 0.0;

        graphics.submitGuiElementRenderState(RadialSectorRenderState.sector(
                pose, cx, cy, INNER_RADIUS - 1.5, OUTER_RADIUS + 1.5, 0.0, Math.PI * 2.0, 0x80070910, 0x80070910, null));

        for (int index = 0; index < count; index++) {
            Identifier spellId = pageSpells.get(index);
            boolean isHovered = index == hovered;
            boolean active = ClientMagicState.isSpellActive(spellId);
            double midAngle = SpellWheelLayout.centerAngle(index, count);
            double startAngle = midAngle - sectorSpan * 0.5 + gap;
            double endAngle = midAngle + sectorSpan * 0.5 - gap;
            double rOut = isHovered ? HOVER_OUTER_RADIUS : OUTER_RADIUS;

            int innerFill = isHovered ? 0xE6263554 : (active ? 0xD815293A : 0xCC101522);
            int outerFill = isHovered ? 0xE61B253D : (active ? 0xD8111E2D : 0xCC0B0F1A);
            graphics.submitGuiElementRenderState(RadialSectorRenderState.sector(
                    pose, cx, cy, INNER_RADIUS, rOut, startAngle, endAngle, innerFill, outerFill, null));

            int rimColor = isHovered ? 0xFFFFD166 : (active ? 0xFF7CE8FF : 0xFF3A4664);
            graphics.submitGuiElementRenderState(RadialSectorRenderState.sector(
                    pose, cx, cy, rOut - 2.2, rOut, startAngle, endAngle, rimColor, rimColor, null));
            int innerRim = isHovered ? 0xCCFFD166 : 0x883A4664;
            graphics.submitGuiElementRenderState(RadialSectorRenderState.sector(
                    pose, cx, cy, INNER_RADIUS, INNER_RADIUS + 1.2, startAngle, endAngle, innerRim, innerRim, null));
        }

        // Center circular hub
        graphics.submitGuiElementRenderState(RadialSectorRenderState.circle(pose, cx, cy, HUB_RADIUS, 0xE2111624, 0xE20B0E18, null));
        int hubRim = hovered >= 0 ? 0xCCFFD166 : 0xFF475473;
        graphics.submitGuiElementRenderState(RadialSectorRenderState.sector(pose, cx, cy, HUB_RADIUS - 1.5, HUB_RADIUS, 0.0, Math.PI * 2.0, hubRim, hubRim, null));

        graphics.nextStratum();

        if (hovered >= 0) {
            Identifier hoveredSpell = pageSpells.get(hovered);
            drawFittedCenteredText(graphics, SpellText.name(hoveredSpell), (int) cx, (int) cy - 16, (int) (HUB_RADIUS * 1.65), 0xFFFFE599);
            drawFittedCenteredText(graphics, Component.translatable("screen.tcmagic.spell_wheel.bind_hint"), (int) cx, (int) cy - 3, (int) (HUB_RADIUS * 1.75), 0xFFB8C4DC);
        } else {
            drawFittedCenteredText(graphics, Component.translatable("screen.tcmagic.spell_wheel"), (int) cx, (int) cy - 16, (int) (HUB_RADIUS * 1.65), 0xFFE2E8F6);
            drawFittedCenteredText(graphics, Component.translatable("screen.tcmagic.spell_wheel.bind_hint"), (int) cx, (int) cy - 3, (int) (HUB_RADIUS * 1.75), 0xFF93A0BC);
        }
        drawFittedCenteredText(graphics, Component.translatable("screen.tcmagic.spell_wheel.page", currentPage + 1, pages),
                (int) cx, (int) cy + 11, (int) (HUB_RADIUS * 1.5), pages > 1 ? 0xFF7CE8FF : 0xFF7E8AA8);

        for (int index = 0; index < count; index++) {
            Identifier spellId = pageSpells.get(index);
            boolean isHovered = index == hovered;
            double itemRadius = isHovered ? ITEM_RADIUS + 2.5 : ITEM_RADIUS;
            SpellWheelLayout.Point pos = SpellWheelLayout.itemCenter(index, count, cx, cy, itemRadius);
            int nx = (int) Math.round(pos.x());
            int ny = (int) Math.round(pos.y());

            graphics.blit(RenderPipelines.GUI_TEXTURED, ClientMagicState.spellIcon(spellId), nx - 8, ny - 11, 0, 0, 16, 16, 16, 16);

            long remaining = data.cooldownRemaining(spellId, gameTime);
            if (remaining > 0) {
                graphics.fill(nx - 8, ny - 11, nx + 8, ny + 5, 0xA8070910);
                String cd = ClientMagicState.formatCooldown(remaining);
                graphics.centeredText(font, cd, nx, ny - 7, 0xFFFFFFFF);
            }

            String slotBadges = wheelSlotBadges(data, spellId);
            if (!slotBadges.isEmpty()) {
                float scale = 0.7F;
                int badgeW = (int) (font.width(slotBadges) * scale);
                graphics.pose().pushMatrix();
                graphics.pose().translate(nx - badgeW / 2.0F, ny - 19);
                graphics.pose().scale(scale, scale);
                graphics.text(font, slotBadges, 0, 0, 0xFFFFD166, false);
                graphics.pose().popMatrix();
            }

            drawFittedCenteredText(graphics, SpellText.name(spellId), nx, ny + 8, 52, isHovered ? 0xFFFFFFFF : 0xFFD2DBEE);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        List<Identifier> pageSpells = currentPageSpells();
        int hovered = SpellWheelLayout.hoveredIndex(event.x(), event.y(), width / 2.0, height / 2.0, pageSpells.size(), INNER_RADIUS, HOVER_OUTER_RADIUS);
        if (hovered < 0) {
            return super.mouseClicked(event, doubleClick);
        }
        Identifier spell = pageSpells.get(hovered);
        if (event.button() == 0) {
            bind(SpellSlot.LEFT, spell);
            return true;
        }
        if (event.button() == 1) {
            bind(SpellSlot.RIGHT, spell);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        List<Identifier> entries = SpellWheelLayout.wheelEntries(ClientMagicState.data().learnedSpells());
        int pages = SpellWheelLayout.pageCount(entries.size());
        if (pages <= 1 || scrollY == 0.0) {
            return super.mouseScrolled(x, y, scrollX, scrollY);
        }
        int delta = scrollY < 0.0 ? 1 : -1;
        int next = SpellWheelLayout.clampPage(currentPage + delta, entries.size());
        if (next != currentPage) {
            currentPage = next;
            lastHovered = -1;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.05F));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (tapMode && ClientKeybinds.SPELL_WHEEL.matches(event)) {
            onClose();
            return true;
        }
        if (lastHovered >= 0) {
            List<Identifier> pageSpells = currentPageSpells();
            if (lastHovered < pageSpells.size()) {
                Identifier spell = pageSpells.get(lastHovered);
                for (SpellSlot slot : SpellSlot.HOTBAR) {
                    if (ClientKeybinds.hotbarKey(slot).matches(event)) {
                        bind(slot, spell);
                        return true;
                    }
                }
            }
        }
        return super.keyPressed(event);
    }

    private List<Identifier> currentPageSpells() {
        List<Identifier> entries = SpellWheelLayout.wheelEntries(ClientMagicState.data().learnedSpells());
        currentPage = SpellWheelLayout.clampPage(currentPage, entries.size());
        return SpellWheelLayout.pageSlice(entries, currentPage);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (openedWithHold && !tapMode && ClientKeybinds.SPELL_WHEEL.matches(event)) {
            if (interacted || ticksOpen >= HOLD_TICKS_THRESHOLD) {
                onClose();
            } else {
                tapMode = true;
            }
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (openedWithHold && !tapMode && ClientKeybinds.SPELL_WHEEL.matchesMouse(event)) {
            if (interacted || ticksOpen >= HOLD_TICKS_THRESHOLD) {
                onClose();
            } else {
                tapMode = true;
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    private void bind(SpellSlot slot, Identifier spell) {
        interacted = true;
        ClientPacketDistributor.sendToServer(new BindSpellPayload(slot, Optional.of(spell)));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.15F));
    }

    private static String wheelSlotBadges(MagicData data, Identifier spellId) {
        List<SpellSlot> slots = new ArrayList<>(data.slotsFor(spellId));
        if (WandBasicAttack.ID.equals(spellId) && data.leftSpell().isEmpty() && !slots.contains(SpellSlot.LEFT)) {
            slots.addFirst(SpellSlot.LEFT);
        }
        return slotBadges(slots);
    }

    private static String slotBadges(List<SpellSlot> slots) {
        if (slots.isEmpty()) {
            return "";
        }
        List<String> labels = new ArrayList<>(slots.size());
        for (SpellSlot slot : slots) {
            labels.add(ClientKeybinds.shortLabel(slot));
        }
        return String.join("/", labels);
    }

    private void drawFittedCenteredText(GuiGraphicsExtractor graphics, Component text, int cx, int y, int maxWidth, int color) {
        int rawWidth = font.width(text);
        float scale = rawWidth > maxWidth ? Math.max(0.55F, (float) maxWidth / rawWidth) : 0.85F;
        int scaledW = (int) (rawWidth * scale);
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx - scaledW / 2.0F, y);
        graphics.pose().scale(scale, scale);
        graphics.text(font, text, 0, 0, color, false);
        graphics.pose().popMatrix();
    }
}
