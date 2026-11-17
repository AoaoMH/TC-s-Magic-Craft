package tc.magiccraft.client;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.player.SpellSlot;

/** Registers all rebindable magic key mappings and formats their short HUD labels. */
public final class ClientKeybinds {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(TcMagic.id("magic"));

    public static final KeyMapping SPELL_WHEEL = new KeyMapping(
            "key.tcmagic.spell_wheel", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping MAIN_PANEL = new KeyMapping(
            "key.tcmagic.main_panel", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);

    private static final Map<SpellSlot, KeyMapping> HOTBAR_KEYS = new EnumMap<>(SpellSlot.class);
    private static final int[] DEFAULT_HOTBAR_CODES = {
            GLFW.GLFW_KEY_R,
            GLFW.GLFW_KEY_F,
            GLFW.GLFW_KEY_Z,
            GLFW.GLFW_KEY_X,
            GLFW.GLFW_KEY_C
    };

    static {
        List<SpellSlot> slots = SpellSlot.HOTBAR;
        for (int index = 0; index < slots.size(); index++) {
            SpellSlot slot = slots.get(index);
            HOTBAR_KEYS.put(slot, new KeyMapping(
                    "key.tcmagic.hotbar_" + (index + 1),
                    KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM,
                    DEFAULT_HOTBAR_CODES[index],
                    CATEGORY));
        }
    }

    private ClientKeybinds() {
    }

    public static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        for (SpellSlot slot : SpellSlot.HOTBAR) {
            event.register(HOTBAR_KEYS.get(slot));
        }
        event.register(SPELL_WHEEL);
        event.register(MAIN_PANEL);
    }

    public static KeyMapping hotbarKey(SpellSlot slot) {
        KeyMapping mapping = HOTBAR_KEYS.get(slot);
        if (mapping == null) {
            throw new IllegalArgumentException("Not a hotbar slot: " + slot);
        }
        return mapping;
    }

    public static String shortLabel(SpellSlot slot) {
        return switch (slot) {
            case LEFT -> Component.translatable("hud.tcmagic.slot.left").getString();
            case RIGHT -> Component.translatable("hud.tcmagic.slot.right").getString();
            case HOTBAR_1, HOTBAR_2, HOTBAR_3, HOTBAR_4, HOTBAR_5 ->
                    ClientMagicState.compactKeyLabel(hotbarKey(slot).getTranslatedKeyMessage().getString());
        };
    }

    public static Component fullSlotName(SpellSlot slot) {
        return switch (slot) {
            case LEFT -> Component.translatable("hud.tcmagic.slot.left.full");
            case RIGHT -> Component.translatable("hud.tcmagic.slot.right.full");
            case HOTBAR_1, HOTBAR_2, HOTBAR_3, HOTBAR_4, HOTBAR_5 -> hotbarKey(slot).getTranslatedKeyMessage();
        };
    }
}
