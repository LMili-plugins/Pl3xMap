package net.pl3x.map.bukkit.util;

import net.pl3x.map.bukkit.lmili.scheduler.Cancellable;
import net.pl3x.map.bukkit.lmili.scheduler.PlatformDetector;
import net.pl3x.map.bukkit.lmili.scheduler.SchedulerAdapter;
import net.pl3x.map.core.scheduler.Scheduler;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.NullMarked;

/**
 * Drives the core {@link Scheduler} once per tick through the universal
 * scheduler adapter: BukkitScheduler on Bukkit/Paper, the
 * GlobalRegionScheduler on Folia (as before), and LMili unified scheduling
 * on LMili. Platform detection checks LMili before Folia because LMili is
 * Folia-based; the Folia/LMili adapter classes are only loaded on their
 * own platform.
 */
@NullMarked
public class SchedulerUtil {

    public static Cancellable runTaskTimer(Plugin plugin, Scheduler scheduler) {
        SchedulerAdapter adapter = PlatformDetector.createAdapter(plugin);
        plugin.getLogger().info("[Pl3xMap] platform=" + adapter.platform());
        return adapter.runRepeating(scheduler::tick, 20, 1);
    }
}
