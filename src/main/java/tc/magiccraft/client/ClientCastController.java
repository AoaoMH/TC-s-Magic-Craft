package tc.magiccraft.client;

import java.util.EnumSet;
import java.util.Iterator;
import java.util.Set;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import tc.magiccraft.client.gui.MagicPanelScreen;
import tc.magiccraft.client.gui.SpellWheelScreen;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.network.BasicCastPayload;
import tc.magiccraft.core.network.CastSlotPayload;
import tc.magiccraft.core.network.ReleaseCastPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSlot;

/**
 * Handles client input for hotkeys, bound left-click casting, wheel/panel opening, and releasing
 * held channel spells.
 */
public final class ClientCastController {
    private static final int BASIC_CAST_HOLD_INTERVAL_TICKS = 6;
    private final Set<SpellSlot> heldSlots = EnumSet.noneOf(SpellSlot.class);
    private int basicHoldTicks;

    @SubscribeEvent
    public void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            heldSlots.clear();
            basicHoldTicks = 0;
            return;
        }
        if (mc.screen != null || mc.getOverlay() != null) {
            basicHoldTicks = 0;
            return;
        }

        if (ClientKeybinds.MAIN_PANEL.consumeClick()) {
            drainClicks(ClientKeybinds.MAIN_PANEL);
            mc.setScreen(new MagicPanelScreen());
            return;
        }
        if (ClientKeybinds.SPELL_WHEEL.consumeClick()) {
            drainClicks(ClientKeybinds.SPELL_WHEEL);
            mc.setScreen(new SpellWheelScreen(ClientKeybinds.SPELL_WHEEL.isDown()));
            return;
        }

        if (!mc.player.getMainHandItem().is(MagicTags.WANDS) || mc.player.isSpectator()) {
            basicHoldTicks = 0;
            return;
        }

        MagicData data = MagicData.of(mc.player);
        if (data.leftSpell().isPresent()) {
            basicHoldTicks = 0;
            if (heldSlots.contains(SpellSlot.LEFT)) {
                drainClicks(mc.options.keyAttack);
            } else if (mc.options.keyAttack.consumeClick()) {
                drainClicks(mc.options.keyAttack);
                ClientPacketDistributor.sendToServer(new CastSlotPayload(SpellSlot.LEFT));
                heldSlots.add(SpellSlot.LEFT);
            }
        } else {
            boolean clicked = mc.options.keyAttack.consumeClick();
            if (clicked) {
                drainClicks(mc.options.keyAttack);
                ClientPacketDistributor.sendToServer(BasicCastPayload.INSTANCE);
                basicHoldTicks = BASIC_CAST_HOLD_INTERVAL_TICKS;
            } else if (mc.options.keyAttack.isDown()) {
                if (basicHoldTicks <= 0) {
                    ClientPacketDistributor.sendToServer(BasicCastPayload.INSTANCE);
                    basicHoldTicks = BASIC_CAST_HOLD_INTERVAL_TICKS;
                } else {
                    basicHoldTicks--;
                }
            } else {
                basicHoldTicks = 0;
            }
        }

        for (SpellSlot slot : SpellSlot.HOTBAR) {
            KeyMapping key = ClientKeybinds.hotbarKey(slot);
            if (heldSlots.contains(slot)) {
                // Ignore OS key-repeat clicks while the trigger key stays held down.
                drainClicks(key);
                if (sharesKeyWith(key, mc.options.keySwapOffhand)) {
                    drainClicks(mc.options.keySwapOffhand);
                }
                continue;
            }
            if (key.consumeClick()) {
                drainClicks(key);
                if (data.spellIn(slot).isPresent()) {
                    if (sharesKeyWith(key, mc.options.keySwapOffhand)) {
                        drainClicks(mc.options.keySwapOffhand);
                    }
                    ClientPacketDistributor.sendToServer(new CastSlotPayload(slot));
                    heldSlots.add(slot);
                }
            }
        }
    }

    @SubscribeEvent
    public void onInteractionTriggered(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.player.isSpectator()) {
            return;
        }
        if (mc.player.getMainHandItem().is(MagicTags.WANDS)) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public void onClientTickPost(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            heldSlots.clear();
            return;
        }
        boolean holdingWand = mc.screen == null && mc.getOverlay() == null && mc.player.getMainHandItem().is(MagicTags.WANDS);
        Iterator<SpellSlot> iterator = heldSlots.iterator();
        while (iterator.hasNext()) {
            SpellSlot slot = iterator.next();
            if (!holdingWand || !isSlotKeyDown(mc, slot)) {
                ClientPacketDistributor.sendToServer(new ReleaseCastPayload(slot));
                iterator.remove();
            }
        }
        ClientWandEffects.tick(mc);
        WandCastAnimator.tickClient(mc);
    }

    @SubscribeEvent
    public void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        heldSlots.clear();
        basicHoldTicks = 0;
        ClientMagicState.reset();
        WandCastAnimator.reset();
    }

    private static boolean isSlotKeyDown(Minecraft mc, SpellSlot slot) {
        return switch (slot) {
            case LEFT -> mc.options.keyAttack.isDown();
            case RIGHT -> mc.options.keyUse.isDown();
            case HOTBAR_1, HOTBAR_2, HOTBAR_3, HOTBAR_4, HOTBAR_5 -> ClientKeybinds.hotbarKey(slot).isDown();
        };
    }

    private static boolean sharesKeyWith(KeyMapping first, KeyMapping second) {
        return first.getKey().equals(second.getKey()) && first.getKeyModifier() == second.getKeyModifier();
    }

    private static void drainClicks(KeyMapping key) {
        while (key.consumeClick()) {
            // Discard extra clicks queued within the same tick.
        }
    }
}
