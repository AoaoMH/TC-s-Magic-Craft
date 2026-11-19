package tc.magiccraft.core.cast;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import tc.magiccraft.TcMagic;

/**
 * Lightweight in-memory scheduler for short-lived delayed or periodic spell effects.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class ServerTickTasks {
    private static final List<ScheduledTask> TASKS = new ArrayList<>();

    private ServerTickTasks() {
    }

    /** Runs {@code action} once on {@code level} after {@code delayTicks}. */
    public static void schedule(ServerLevel level, int delayTicks, Runnable action) {
        long due = level.getGameTime() + Math.max(1, delayTicks);
        TASKS.add(new ScheduledTask(level.dimension(), due, 0, 1, () -> {
            action.run();
            return false;
        }));
    }

    /**
     * Runs {@code action} starting after {@code initialDelayTicks}, repeating every {@code intervalTicks}
     * up to {@code maxRuns} times or until {@code action} returns {@code false}.
     */
    public static void repeat(
            ServerLevel level,
            int initialDelayTicks,
            int intervalTicks,
            int maxRuns,
            BooleanSupplier action) {
        if (maxRuns <= 0) {
            return;
        }
        long due = level.getGameTime() + Math.max(1, initialDelayTicks);
        TASKS.add(new ScheduledTask(level.dimension(), due, Math.max(1, intervalTicks), maxRuns, action));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (TASKS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        List<ScheduledTask> snapshot = new ArrayList<>(TASKS);
        for (ScheduledTask task : snapshot) {
            ServerLevel level = server.getLevel(task.dimension);
            if (level == null) {
                TASKS.remove(task);
                continue;
            }
            long now = level.getGameTime();
            if (now < task.nextRunTick) {
                continue;
            }
            boolean keep = false;
            try {
                keep = task.action.getAsBoolean();
            } finally {
                task.remainingRuns--;
                if (!keep || task.remainingRuns <= 0) {
                    TASKS.remove(task);
                } else {
                    task.nextRunTick = now + task.intervalTicks;
                }
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TASKS.clear();
    }

    private static final class ScheduledTask {
        private final ResourceKey<Level> dimension;
        private long nextRunTick;
        private final int intervalTicks;
        private int remainingRuns;
        private final BooleanSupplier action;

        private ScheduledTask(
                ResourceKey<Level> dimension,
                long nextRunTick,
                int intervalTicks,
                int remainingRuns,
                BooleanSupplier action) {
            this.dimension = dimension;
            this.nextRunTick = nextRunTick;
            this.intervalTicks = intervalTicks;
            this.remainingRuns = remainingRuns;
            this.action = action;
        }
    }
}
