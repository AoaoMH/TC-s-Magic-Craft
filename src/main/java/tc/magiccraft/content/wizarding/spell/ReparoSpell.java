package tc.magiccraft.content.wizarding.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicComponents;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

/** Reparo: restores durability to the item held in the caster's off-hand (or armor/allies with talents). */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class ReparoSpell implements SelfSpell {
    public static final Identifier PERK_OUTFIT_MEND = TcMagic.id("reparo/outfit_mend");
    public static final Identifier PERK_MASTERWORK = TcMagic.id("reparo/masterwork");
    public static final Identifier PERK_MEND_OTHER = TcMagic.id("reparo/mend_other");
    public static final Identifier PERK_PRESERVE = TcMagic.id("reparo/preserve");
    public static final Identifier PERK_FULL_RESTORE = TcMagic.id("reparo/full_restore");
    public static final Identifier PERK_EMERGENCY = TcMagic.id("reparo/emergency");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_OUTFIT_MEND,
            PERK_MASTERWORK,
            PERK_MEND_OTHER,
            PERK_PRESERVE,
            PERK_FULL_RESTORE,
            PERK_EMERGENCY);

    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final double MEND_OTHER_RANGE = 8.0;
    private static final double MEND_OTHER_RADIUS = 0.75;
    private static final double GOLEM_HEAL_AMOUNT = 25.0;
    private static final int PRESERVE_TICKS = 1200;
    private static final double FULL_RESTORE_COOLDOWN_SECONDS = 300.0;
    private static final double EMERGENCY_THRESHOLD = 0.10;

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(60.0)
                .power(25.0, SpellStat.Format.PERCENT)
                .stat(SpellStat.MIN_REPAIR, 60.0)
                .proficiency(15)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.UTILITY);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xE6C25A;
    }

    @Override
    public boolean apply(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        boolean preserve = context.has(PERK_PRESERVE);
        boolean fullRestore = context.has(PERK_FULL_RESTORE);
        long preserveUntil = level.getGameTime() + PRESERVE_TICKS;

        if (context.has(PERK_MEND_OTHER)) {
            RayHitscan.HitscanResult hit = RayHitscan.trace(
                    caster,
                    MEND_OTHER_RANGE,
                    MEND_OTHER_RADIUS,
                    entity -> entity != caster && (entity instanceof Player || entity instanceof IronGolem));
            if (hit.hitEntity() instanceof IronGolem golem && golem.getHealth() < golem.getMaxHealth()) {
                SpellDamage.heal(caster, golem, context.scaleDamage(GOLEM_HEAL_AMOUNT));
                emitSuccess(level, caster, golem.getBoundingBox().getCenter());
                return true;
            }
            if (hit.hitEntity() instanceof Player targetPlayer) {
                ItemStack mainHand = targetPlayer.getMainHandItem();
                if (isRepairable(mainHand)) {
                    int amount = repairAmount(context, mainHand, false);
                    repairStack(mainHand, fullRestore ? mainHand.getDamageValue() : amount, preserve, preserveUntil);
                    if (fullRestore) {
                        SpellCasting.overrideCurrentCastCooldownSeconds(FULL_RESTORE_COOLDOWN_SECONDS);
                    }
                    emitSuccess(level, caster, targetPlayer.getBoundingBox().getCenter());
                    return true;
                }
            }
        }

        if (context.has(PERK_OUTFIT_MEND)) {
            List<ItemStack> damagedArmor = new ArrayList<>();
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack armor = caster.getItemBySlot(slot);
                if (isRepairable(armor)) {
                    damagedArmor.add(armor);
                }
            }
            if (damagedArmor.isEmpty()) {
                return false;
            }
            int count = damagedArmor.size();
            for (ItemStack armor : damagedArmor) {
                int perPiece = Math.max(1, repairAmount(context, armor, false) / count);
                repairStack(armor, fullRestore ? armor.getDamageValue() : perPiece, preserve, preserveUntil);
            }
            if (fullRestore) {
                SpellCasting.overrideCurrentCastCooldownSeconds(FULL_RESTORE_COOLDOWN_SECONDS);
            }
            emitSuccess(level, caster, caster.getBoundingBox().getCenter());
            return true;
        }

        ItemStack offhand = caster.getOffhandItem();
        ItemStack targetStack;
        boolean masterwork;
        if (isRepairable(offhand)) {
            targetStack = offhand;
            masterwork = context.has(PERK_MASTERWORK);
        } else {
            targetStack = lowestRemainingRatioArmor(caster);
            masterwork = false;
        }
        if (targetStack.isEmpty()) {
            return false;
        }
        int amount = repairAmount(context, targetStack, masterwork);
        repairStack(targetStack, fullRestore ? targetStack.getDamageValue() : amount, preserve, preserveUntil);
        if (fullRestore) {
            SpellCasting.overrideCurrentCastCooldownSeconds(FULL_RESTORE_COOLDOWN_SECONDS);
        }
        emitSuccess(level, caster, caster.getBoundingBox().getCenter());
        return true;
    }

    private static int repairAmount(CastContext context, ItemStack stack, boolean masterwork) {
        double ratio = Math.max(0.0, context.values().power() / 100.0);
        int minRepair = Math.max(1, (int) Math.round(context.values().get(SpellStat.MIN_REPAIR)));
        int proportional = (int) Math.round(stack.getMaxDamage() * ratio);
        int amount = Math.max(minRepair, proportional);
        return masterwork ? amount * 2 : amount;
    }

    private static ItemStack lowestRemainingRatioArmor(ServerPlayer caster) {
        ItemStack worst = ItemStack.EMPTY;
        double lowestRatio = Double.POSITIVE_INFINITY;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack armor = caster.getItemBySlot(slot);
            if (!isRepairable(armor)) {
                continue;
            }
            double ratio = (armor.getMaxDamage() - armor.getDamageValue()) / (double) armor.getMaxDamage();
            if (ratio < lowestRatio) {
                lowestRatio = ratio;
                worst = armor;
            }
        }
        return worst;
    }

    private static boolean isRepairable(ItemStack stack) {
        if (stack.isEmpty() || !stack.has(DataComponents.MAX_DAMAGE) || !stack.has(DataComponents.DAMAGE)) {
            return false;
        }
        if (stack.has(DataComponents.UNBREAKABLE) && !stack.has(MagicComponents.PRESERVE_UNTIL)) {
            return false;
        }
        return stack.getDamageValue() > 0;
    }

    private static void repairStack(ItemStack stack, int amount, boolean preserve, long preserveUntil) {
        stack.setDamageValue(Math.max(0, stack.getDamageValue() - Math.max(0, amount)));
        if (preserve) {
            if (!stack.has(DataComponents.UNBREAKABLE) || stack.has(MagicComponents.PRESERVE_UNTIL)) {
                stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
                stack.set(MagicComponents.PRESERVE_UNTIL, preserveUntil);
            }
        }
    }

    private static void emitSuccess(ServerLevel level, ServerPlayer caster, net.minecraft.world.phys.Vec3 pos) {
        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.LIGHT_LIFT, -1, pos, 0xE6C25A);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.45F, 1.5F);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    private static void tickPlayer(ServerPlayer player) {
        long now = player.level().getGameTime();
        Inventory inventory = player.getInventory();
        int size = inventory.getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = inventory.getItem(i);
            Long expires = stack.get(MagicComponents.PRESERVE_UNTIL);
            if (expires != null && now >= expires) {
                stack.remove(MagicComponents.PRESERVE_UNTIL);
                stack.remove(DataComponents.UNBREAKABLE);
            }
        }

        if (!player.isAlive()) {
            return;
        }
        MagicData data = MagicData.of(player);
        if (!data.hasLearned(WizardingSpells.REPARO)) {
            return;
        }
        Set<Identifier> perks = TalentProgress.activePerks(data, WizardingSpells.REPARO, SpellTalentsManager.all());
        if (!perks.contains(PERK_EMERGENCY)) {
            return;
        }
        boolean outfitMend = perks.contains(PERK_OUTFIT_MEND);
        if (!outfitMend && isBelowEmergencyThreshold(player.getOffhandItem())) {
            SpellCasting.tryAutoCast(player, WizardingSpells.REPARO);
            return;
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (isBelowEmergencyThreshold(player.getItemBySlot(slot))) {
                SpellCasting.tryAutoCast(player, WizardingSpells.REPARO);
                return;
            }
        }
    }

    private static boolean isBelowEmergencyThreshold(ItemStack stack) {
        if (!isRepairable(stack)) {
            return false;
        }
        int max = stack.getMaxDamage();
        int remaining = max - stack.getDamageValue();
        return max > 0 && remaining < max * EMERGENCY_THRESHOLD;
    }
}
