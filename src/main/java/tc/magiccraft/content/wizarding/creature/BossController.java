package tc.magiccraft.content.wizarding.creature;

import java.util.Collection;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Shared boss bookkeeping: manages the {@link ServerBossEvent} bar and resets health and combat
 * state after the boss goes 20 seconds without a valid target.
 */
public final class BossController {
    private final ServerBossEvent bossEvent;
    private int noTargetTicks;

    public BossController(Mob boss, BossEvent.BossBarColor color) {
        this.bossEvent = new ServerBossEvent(
                Mth.createInsecureUUID(boss.getRandom()),
                boss.getDisplayName(),
                color,
                BossEvent.BossBarOverlay.PROGRESS);
    }

    public void startSeenByPlayer(ServerPlayer player) {
        bossEvent.addPlayer(player);
    }

    public void stopSeenByPlayer(ServerPlayer player) {
        bossEvent.removePlayer(player);
    }

    public void removeAllPlayers() {
        bossEvent.removeAllPlayers();
    }

    public void setBarTitle(Component title) {
        bossEvent.setName(title);
    }

    public void setBarColor(BossEvent.BossBarColor color) {
        bossEvent.setColor(color);
    }

    public Component barTitle() {
        return bossEvent.getName();
    }

    public BossEvent.BossBarColor barColor() {
        return bossEvent.getColor();
    }

    public float barProgress() {
        return bossEvent.getProgress();
    }

    public Collection<ServerPlayer> viewers() {
        return bossEvent.getPlayers();
    }

    public int noTargetTicks() {
        return noTargetTicks;
    }

    public void tick(Mob boss, Runnable onCombatReset) {
        bossEvent.setProgress(Mth.clamp(boss.getHealth() / Math.max(1.0F, boss.getMaxHealth()), 0.0F, 1.0F));
        if (hasValidTarget(boss)) {
            noTargetTicks = 0;
            return;
        }
        noTargetTicks++;
        if (noTargetTicks >= WizardingCreatureConfig.bossResetTicks()) {
            boss.setHealth(boss.getMaxHealth());
            onCombatReset.run();
            noTargetTicks = 0;
            bossEvent.setProgress(1.0F);
        }
    }

    public void save(ValueOutput output) {
        output.putInt("BossNoTargetTicks", noTargetTicks);
    }

    public void load(ValueInput input) {
        noTargetTicks = input.getIntOr("BossNoTargetTicks", 0);
    }

    public static boolean hasValidTarget(Mob boss) {
        LivingEntity target = boss.getTarget();
        if (target == null || !target.isAlive() || target.isSpectator()) {
            return false;
        }
        return !(target instanceof Player player) || (!player.isCreative() && !player.isSpectator());
    }
}
