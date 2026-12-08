package cn.cloudxmc.breweryshop.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/** 唯一调度入口；交易钩子同步返回，不在内部异步交易。 */
public final class SchedulerUtil {
    private static volatile Boolean folia;
    private SchedulerUtil() { }

    public static synchronized void initialize() {
        if (folia != null) return;
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            folia = true;
        } catch (ClassNotFoundException ignored) {
            folia = false;
        }
    }

    public static boolean isOwner(Entity entity) {
        return Boolean.TRUE.equals(folia) ? Bukkit.isOwnedByCurrentRegion(entity) : Bukkit.isPrimaryThread();
    }

    public static void runAtEntity(Plugin plugin, Entity entity, Runnable action) {
        if (Boolean.TRUE.equals(folia)) {
            entity.getScheduler().runDelayed(plugin, task -> action.run(), null, 1L);
        } else {
            Bukkit.getScheduler().runTaskLater(plugin, action, 1L);
        }
    }

    /** 最短下一实体 tick；退休时也释放交易令牌。返回取消入口，null 表示实体已退休。 */
    public static Runnable cleanupNextTick(Plugin plugin, Entity entity, Runnable action) {
        if (Boolean.TRUE.equals(folia)) {
            var task = entity.getScheduler().runDelayed(plugin, ignored -> action.run(), action, 1L);
            return task == null ? null : () -> task.cancel();
        }
        var task = Bukkit.getScheduler().runTaskLater(plugin, action, 1L);
        return task::cancel;
    }
}
