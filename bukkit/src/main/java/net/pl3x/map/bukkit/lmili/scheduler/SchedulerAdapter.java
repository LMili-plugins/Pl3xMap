package net.pl3x.map.bukkit.lmili.scheduler;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Location;
import org.bukkit.entity.Entity;

/**
 * One scheduling API for Bukkit, Paper, Folia and LMili.
 *
 * <p>Rules that hold on every platform:</p>
 * <ul>
 *   <li>Never create your own threads or executors. All work goes through
 *       this adapter, which delegates to the platform scheduler
 *       (LMili unified scheduling / Folia region schedulers /
 *       BukkitScheduler).</li>
 *   <li>Touch world/entity state only inside {@link #runAt} /
 *       {@link #runForEntity} (or an event/command handler, which already
 *       runs on the owning thread). {@link #runGlobal} and the delayed /
 *       repeating / async variants are for work that does not touch the
 *       world directly.</li>
 *   <li>Delays and periods are in server ticks (20 ticks = 1 second).</li>
 * </ul>
 *
 * <p>This interface only references Bukkit types, so it loads safely on a
 * plain Bukkit server. The Folia and LMili implementations live in separate
 * classes that are only loaded after runtime detection confirms the
 * platform.</p>
 */
public interface SchedulerAdapter {

    Platform platform();

    /** Run as soon as possible on the global/main thread equivalent. */
    void runGlobal(Runnable task);

    /** Run after {@code delayTicks} on the global/main thread equivalent. */
    Cancellable runDelayed(Runnable task, long delayTicks);

    /** Run repeatedly on the global/main thread equivalent. */
    Cancellable runRepeating(Runnable task, long delayTicks, long periodTicks);

    /** Run on the thread that owns {@code location} (region thread on Folia/LMili). */
    void runAt(Location location, Runnable task);

    /** Run on the thread that owns {@code entity}; dropped if it is removed first. */
    void runForEntity(Entity entity, Runnable task);

    /** Run off the tick threads. Never touch world/entity state here. */
    Cancellable runAsync(Runnable task);

    /** Run off the tick threads after {@code delayTicks}. */
    Cancellable runAsyncDelayed(Runnable task, long delayTicks);

    /** Run repeatedly off the tick threads. Never touch world/entity state here. */
    Cancellable runAsyncRepeating(Runnable task, long delayTicks, long periodTicks);

    /**
     * {@code BukkitScheduler.callSyncMethod} equivalent: run on the
     * global/main thread equivalent and complete the future with the result.
     * On Folia this is the global region thread, on LMili the unified
     * scheduler; neither owns region/world state, so the callable must only
     * read state that is safe from there (or dispatch further via
     * {@link #runAt} / {@link #runForEntity}).
     */
    default <T> CompletableFuture<T> callGlobal(Callable<T> task) {
        CompletableFuture<T> future = new CompletableFuture<>();
        runGlobal(() -> {
            try {
                future.complete(task.call());
            } catch (Throwable throwable) {
                future.completeExceptionally(throwable);
            }
        });
        return future;
    }
}
