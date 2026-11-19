package tc.magiccraft.client.gui;

import java.util.Optional;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import tc.magiccraft.client.ClientConfig;
import tc.magiccraft.client.ClientKeybinds;
import tc.magiccraft.client.ClientMagicState;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.item.WandItem;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSlot;

/**
 * CTE2-inspired skill hotbar HUD shown while holding a wand in the main hand. Displays mouse
 * left/right bindings plus five quick-cast hotkeys, active glow borders, and live cooldowns.
 */
public final class SpellHotbarHud {
    private static final int SLOT_SIZE = 20;
    private static final int SLOT_STEP = 22;
    private static final int GROUP_GAP = 6;
    private static final int MOUSE_SLOTS = 2;

    private static final int BG_SLOT = 0xCC10141E;
    private static final int BG_MOUSE_SLOT = 0xCC151B28;
    private static final int BORDER_DEFAULT = 0xFF3A4359;
    private static final int BORDER_MOUSE = 0xFF5D6C91;
    private static final int BORDER_ACTIVE = 0xFFFFD166;
    private static final int COOLDOWN_VEIL = 0xBE070910;
    private static final int COOLDOWN_LINE = 0xFFE6EEFF;
    private static final int KEY_PILL_BG = 0xD80A0D15;

    private SpellHotbarHud() {
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        if (!mc.player.getMainHandItem().is(MagicTags.WANDS)) {
            return;
        }

        MagicData data = MagicData.of(mc.player);
        long gameTime = mc.level.getGameTime();
        boolean showEmpty = ClientConfig.showEmptySlots();
        SpellSlot[] slots = SpellSlot.values();

        int totalLength = totalBarLength(slots, data, showEmpty);
        if (totalLength <= 0) {
            return;
        }

        ClientConfig.HudLayout layout = effectiveLayout(graphics.guiWidth(), totalLength);
        boolean vertical = layout == ClientConfig.HudLayout.LEFT_VERTICAL;
        int x = originX(layout, graphics.guiWidth(), totalLength);
        int y = originY(layout, graphics.guiHeight(), totalLength);

        int cursor = 0;
        boolean drewMouse = false;
        boolean insertedGap = false;
        for (SpellSlot slot : slots) {
            Optional<Identifier> bound = data.spellIn(slot);
            if (!showEmpty && bound.isEmpty()) {
                continue;
            }
            if (slot.isHotbar() && drewMouse && !insertedGap) {
                cursor += GROUP_GAP - (SLOT_STEP - SLOT_SIZE);
                insertedGap = true;
            }
            int sx = vertical ? x : x + cursor;
            int sy = vertical ? y + cursor : y;
            drawSlot(graphics, mc.font, data, gameTime, slot, bound, sx, sy);
            cursor += SLOT_STEP;
            if (!slot.isHotbar()) {
                drewMouse = true;
            }
        }
    }

    private static int totalBarLength(SpellSlot[] slots, MagicData data, boolean showEmpty) {
        int mouseCount = 0;
        int hotbarCount = 0;
        for (SpellSlot slot : slots) {
            if (showEmpty || data.spellIn(slot).isPresent()) {
                if (slot.isHotbar()) {
                    hotbarCount++;
                } else {
                    mouseCount++;
                }
            }
        }
        int total = mouseCount + hotbarCount;
        if (total == 0) {
            return 0;
        }
        int length = total * SLOT_STEP - (SLOT_STEP - SLOT_SIZE);
        if (mouseCount > 0 && hotbarCount > 0) {
            length += GROUP_GAP - (SLOT_STEP - SLOT_SIZE);
        }
        return length;
    }

    private static ClientConfig.HudLayout effectiveLayout(int guiWidth, int totalLength) {
        ClientConfig.HudLayout configured = ClientConfig.hudLayout();
        if (configured == ClientConfig.HudLayout.BOTTOM_RIGHT && guiWidth / 2 + 96 + totalLength + 8 > guiWidth) {
            return ClientConfig.HudLayout.LEFT_VERTICAL;
        }
        return configured;
    }

    private static int originX(ClientConfig.HudLayout layout, int guiWidth, int totalLength) {
        return switch (layout) {
            case LEFT_VERTICAL -> 6;
            case BOTTOM_RIGHT -> guiWidth - totalLength - 8;
            case ABOVE_HOTBAR -> (guiWidth - totalLength) / 2;
        };
    }

    private static int originY(ClientConfig.HudLayout layout, int guiHeight, int totalLength) {
        return switch (layout) {
            case LEFT_VERTICAL -> Math.max(8, (guiHeight - totalLength) / 2);
            case BOTTOM_RIGHT -> guiHeight - SLOT_SIZE - 5;
            case ABOVE_HOTBAR -> guiHeight - 64;
        };
    }

    private static void drawSlot(
            GuiGraphicsExtractor graphics,
            Font font,
            MagicData data,
            long gameTime,
            SpellSlot slot,
            Optional<Identifier> bound,
            int x,
            int y) {
        boolean active = bound.filter(ClientMagicState::isSpellActive).isPresent();
        int bg = slot.isHotbar() ? BG_SLOT : BG_MOUSE_SLOT;
        int border = active ? BORDER_ACTIVE : (slot.isHotbar() ? BORDER_DEFAULT : BORDER_MOUSE);

        graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, bg);
        graphics.outline(x, y, SLOT_SIZE, SLOT_SIZE, border);
        if (active) {
            graphics.outline(x - 1, y - 1, SLOT_SIZE + 2, SLOT_SIZE + 2, 0x80FFD166);
        }

        if (bound.isPresent()) {
            Identifier spellId = bound.get();
            graphics.blit(RenderPipelines.GUI_TEXTURED, ClientMagicState.spellIcon(spellId), x + 2, y + 2, 0, 0, 16, 16, 16, 16);

            long remaining = data.cooldownRemaining(spellId, gameTime);
            if (remaining > 0) {
                float progress = data.cooldownProgress(spellId, gameTime);
                int maskHeight = Mth.clamp(Mth.ceil(16.0F * progress), 1, 16);
                int maskTop = y + 18 - maskHeight;
                graphics.fill(x + 2, maskTop, x + 18, y + 18, COOLDOWN_VEIL);
                if (maskHeight < 16) {
                    graphics.horizontalLine(x + 2, x + 17, maskTop, COOLDOWN_LINE);
                }
                String cdText = ClientMagicState.formatCooldown(remaining);
                int textW = font.width(cdText);
                graphics.text(font, cdText, x + (SLOT_SIZE - textW) / 2, y + 5, 0xFFFFFFFF, true);
            }
        } else {
            graphics.fill(x + 3, y + 3, x + SLOT_SIZE - 3, y + SLOT_SIZE - 3, 0x44000000);
            if (slot == SpellSlot.LEFT) {
                Minecraft mc = Minecraft.getInstance();
                ItemStack held = mc.player != null ? mc.player.getMainHandItem() : ItemStack.EMPTY;
                int boltColor = held.getItem() instanceof WandItem ? WandItem.basicAttack(held).color() : 0x7CE8FF;
                int glow = 0xAA000000 | (boltColor & 0x00FFFFFF);
                int cx = x + SLOT_SIZE / 2;
                int cy = y + SLOT_SIZE / 2 - 1;
                graphics.fill(cx - 2, cy - 2, cx + 2, cy + 2, glow);
                graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFFFFFF);
            }
        }

        String keyLabel = ClientKeybinds.shortLabel(slot);
        if (!keyLabel.isEmpty()) {
            float scale = 0.65F;
            int labelW = Mth.ceil(font.width(keyLabel) * scale);
            int pillX = x + SLOT_SIZE - labelW - 2;
            int pillY = y + SLOT_SIZE - 7;
            graphics.fill(pillX - 1, pillY - 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, KEY_PILL_BG);
            graphics.pose().pushMatrix();
            graphics.pose().translate(pillX, pillY);
            graphics.pose().scale(scale, scale);
            graphics.text(font, keyLabel, 0, 0, bound.isPresent() ? 0xFFE8EEF8 : 0xFF8C97B0, false);
            graphics.pose().popMatrix();
        }
    }
}
