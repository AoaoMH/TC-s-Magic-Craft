package tc.magiccraft.client;

import java.util.EnumSet;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import tc.magiccraft.TcMagic;
import tc.magiccraft.client.gui.panel.MagicPanelScreen;
import tc.magiccraft.client.gui.SpellWheelScreen;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.item.WandBasicAttack;
import tc.magiccraft.core.network.BasicCastPayload;
import tc.magiccraft.core.network.CastSlotPayload;
import tc.magiccraft.core.network.ReleaseCastPayload;
import tc.magiccraft.core.network.SpellActionPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSlot;

/**
 * Handles client input for hotkeys, bound left-click casting, wheel/panel opening, and releasing
 * held channel spells.
 */
public final class ClientCastController {
    private static final int BASIC_CAST_HOLD_INTERVAL_TICKS = 6;
    private static final Identifier ARRESTO_MOMENTUM_ID = TcMagic.id("arresto_momentum");
    private static final Identifier ACTION_AIR_STEP = TcMagic.id("arresto_momentum_air_step");
    private final Set<SpellSlot> heldSlots = EnumSet.noneOf(SpellSlot.class);
    private final Map<SpellSlot, Integer> hotbarBasicHoldTicks = new EnumMap<>(SpellSlot.class);
    private int basicHoldTicks;
    private boolean wasJumpDown;
    private boolean airStepUsed;

    @SubscribeEvent
    public void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            heldSlots.clear();
            basicHoldTicks = 0;
            hotbarBasicHoldTicks.clear();
            return;
        }
        if (mc.screen != null || mc.getOverlay() != null) {
            basicHoldTicks = 0;
            hotbarBasicHoldTicks.clear();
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
            hotbarBasicHoldTicks.clear();
            return;
        }

        MagicData data = MagicData.of(mc.player);
        Optional<Identifier> leftSpell = data.leftSpell();
        if (leftSpell.isPresent() && !WandBasicAttack.ID.equals(leftSpell.get())) {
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
            if (data.spellIn(slot).filter(WandBasicAttack.ID::equals).isPresent()) {
                if (key.consumeClick()) {
                    drainClicks(key);
                    if (sharesKeyWith(key, mc.options.keySwapOffhand)) {
                        drainClicks(mc.options.keySwapOffhand);
                    }
                    ClientPacketDistributor.sendToServer(new CastSlotPayload(slot));
                    hotbarBasicHoldTicks.put(slot, BASIC_CAST_HOLD_INTERVAL_TICKS);
                } else if (key.isDown()) {
                    if (sharesKeyWith(key, mc.options.keySwapOffhand)) {
                        drainClicks(mc.options.keySwapOffhand);
                    }
                    int remaining = hotbarBasicHoldTicks.getOrDefault(slot, 0);
                    if (remaining <= 0) {
                        ClientPacketDistributor.sendToServer(new CastSlotPayload(slot));
                        hotbarBasicHoldTicks.put(slot, BASIC_CAST_HOLD_INTERVAL_TICKS);
                    } else {
                        hotbarBasicHoldTicks.put(slot, remaining - 1);
                    }
                } else {
                    hotbarBasicHoldTicks.remove(slot);
                }
                continue;
            }
            hotbarBasicHoldTicks.remove(slot);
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
        tickSlowFallPerks(mc);
    }

    @SubscribeEvent
    public void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        heldSlots.clear();
        basicHoldTicks = 0;
        hotbarBasicHoldTicks.clear();
        wasJumpDown = false;
        airStepUsed = false;
        ClientMagicState.reset();
        WandCastAnimator.reset();
    }

    private void tickSlowFallPerks(Minecraft mc) {
        var player = mc.player;
        if (player == null) {
            return;
        }
        boolean slowFalling = player.hasEffect(MobEffects.SLOW_FALLING);
        if (player.onGround() || !slowFalling) {
            airStepUsed = false;
        }
        if (mc.screen != null || mc.getOverlay() != null || !slowFalling) {
            wasJumpDown = mc.options.keyJump.isDown();
            return;
        }
        var talents = MagicData.of(player).talentsFor(ARRESTO_MOMENTUM_ID);
        if (!player.onGround() && talents.contains("glide")) {
            Vec2 move = player.input.getMoveVector();
            if (move.lengthSquared() > 1.0E-4F) {
                float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
                double forwardX = -Mth.sin(yawRad);
                double forwardZ = Mth.cos(yawRad);
                double strafeX = Mth.cos(yawRad);
                double strafeZ = Mth.sin(yawRad);
                double dx = (forwardX * move.y + strafeX * move.x);
                double dz = (forwardZ * move.y + strafeZ * move.x);
                double len = Math.hypot(dx, dz);
                if (len > 1.0E-4) {
                    double boost = 0.014;
                    Vec3 vel = player.getDeltaMovement();
                    double nx = vel.x + (dx / len) * boost;
                    double nz = vel.z + (dz / len) * boost;
                    double horiz = Math.hypot(nx, nz);
                    if (horiz > 0.42) {
                        nx = nx / horiz * 0.42;
                        nz = nz / horiz * 0.42;
                    }
                    player.setDeltaMovement(nx, vel.y, nz);
                }
            }
        }
        boolean jumpDown = mc.options.keyJump.isDown();
        if (!player.onGround() && !player.isInWater() && !player.getAbilities().flying && !player.isFallFlying()
                && talents.contains("air_step") && jumpDown && !wasJumpDown && !airStepUsed) {
            airStepUsed = true;
            Vec3 vel = player.getDeltaMovement();
            player.setDeltaMovement(vel.x, 0.55, vel.z);
            ClientPacketDistributor.sendToServer(new SpellActionPayload(ACTION_AIR_STEP));
        }
        wasJumpDown = jumpDown;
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
