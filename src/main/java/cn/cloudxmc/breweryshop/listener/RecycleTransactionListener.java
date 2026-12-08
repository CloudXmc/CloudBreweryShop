package cn.cloudxmc.breweryshop.listener;

import cn.cloudxmc.breweryshop.manager.RecycleQuotaManager;
import cn.cloudxmc.breweryshop.message.BridgeMessages;
import cn.cloudxmc.breweryshop.util.SchedulerUtil;
import cn.superiormc.ultimateshop.api.ItemPreTransactionEvent;
import cn.superiormc.ultimateshop.api.ItemFinishTransactionEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** 交易前只做拒绝判定；库存、发钱、成交计数由 UltimateShop 同步完成。 */
public final class RecycleTransactionListener implements Listener, AutoCloseable {
    private final Plugin plugin;
    private final RecycleQuotaManager quota;
    private final BridgeMessages messages;
    private final ConcurrentMap<UUID, Lease> inFlight = new ConcurrentHashMap<>();
    private volatile boolean active = true;

    public RecycleTransactionListener(Plugin plugin, RecycleQuotaManager quota, BridgeMessages messages) {
        this.plugin = plugin; this.quota = quota; this.messages = messages;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void before(ItemPreTransactionEvent event) {
        if (!quota.concerns(event.getItem())) return;
        var player = event.getPlayer();
        if (!active || !SchedulerUtil.isOwner(player)) { event.setCancelled(true); return; }
        if (event.isBuyOrSell()) {
            event.setCancelled(true); messages.player(player, "sell-only", ""); return;
        }
        UUID id = player.getUniqueId();
        Lease lease = new Lease();
        if (inFlight.putIfAbsent(id, lease) != null) {
            event.setCancelled(true); messages.player(player, "transaction-busy", ""); return;
        }
        try {
            var decision = quota.check(player, event.getItem(), event.getAmount());
            if (!decision.allowed()) {
                event.setCancelled(true);
                messages.player(player, decision.messageKey(), decision.value());
                release(id, lease);
                return;
            }
            // 后续插件取消或交易失败没有完成事件，也必须在下一 tick/实体退休时解除占用。
            Runnable cancel = SchedulerUtil.cleanupNextTick(plugin, player, () -> release(id, lease));
            lease.install(cancel);
            if (cancel == null) { event.setCancelled(true); release(id, lease); }
        } catch (RuntimeException | LinkageError error) {
            event.setCancelled(true); release(id, lease);
            messages.player(player, "invalid-shop", "");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void finished(ItemFinishTransactionEvent event) {
        if (!quota.concerns(event.getItem()) || !SchedulerUtil.isOwner(event.getPlayer())) return;
        UUID id = event.getPlayer().getUniqueId();
        Lease lease = inFlight.get(id);
        if (lease != null) release(id, lease);
    }

    private void release(UUID id, Lease lease) {
        if (inFlight.remove(id, lease)) lease.close();
    }

    @Override public void close() {
        active = false;
        inFlight.forEach(this::release);
        inFlight.clear();
    }

    private static final class Lease {
        private Runnable cancel;
        private boolean closed;
        synchronized void install(Runnable taskCancellation) {
            if (closed) { if (taskCancellation != null) taskCancellation.run(); }
            else cancel = taskCancellation;
        }
        synchronized void close() {
            closed = true;
            if (cancel != null) cancel.run();
            cancel = null;
        }
    }
}
