package cn.cloudxmc.breweryshop;

import cn.cloudxmc.breweryshop.hook.BreweryItemHook;
import cn.superiormc.ultimateshop.managers.HookManager;
import cn.cloudxmc.breweryshop.config.BridgeConfiguration;
import cn.cloudxmc.breweryshop.config.BridgeOptions;
import cn.cloudxmc.breweryshop.message.BridgeMessages;
import cn.cloudxmc.breweryshop.util.SchedulerUtil;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import cn.cloudxmc.breweryshop.listener.RecycleTransactionListener;
import cn.cloudxmc.breweryshop.manager.RecycleQuotaManager;
import org.bukkit.event.HandlerList;
import cn.cloudxmc.breweryshop.hook.BreweryPlaceholderExpansion;

/**
 * BreweryX 与 UltimateShop 的公开 API 桥接插件。
 * 业务交易仍由 UltimateShop 执行，本插件只负责物品生成和识别。
 */
public final class CloudBreweryShopPlugin extends JavaPlugin {

    private BreweryItemHook itemHook;
    private RecycleTransactionListener transactionListener;
    private BreweryPlaceholderExpansion expansion;

    @Override
    public void onEnable() {
        SchedulerUtil.initialize();
        BridgeMessages messages = new BridgeMessages(this);
        for (String name : new String[]{"BreweryX", "UltimateShop", "PlaceholderAPI"}) {
            Plugin dependency = Bukkit.getPluginManager().getPlugin(name);
            if (dependency == null || !dependency.isEnabled()) {
                messages.console("missing-dependency", name);
                Bukkit.getPluginManager().disablePlugin(this);
                return;
            }
        }
        BridgeOptions options;
        try {
            options = new BridgeConfiguration(this).reload();
        } catch (IllegalArgumentException error) {
            messages.console("invalid-config", "");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        try {
            HookManager manager = HookManager.hookManager;
            if (manager == null) throw new IllegalStateException();
            if (manager.getItemHookNames().contains(options.hookName())) {
                messages.console("duplicate-hook", options.hookName());
                Bukkit.getPluginManager().disablePlugin(this);
                return;
            }
            itemHook = new BreweryItemHook(options.hookName(), options.minimumQuality(), options.maximumQuality());
            manager.registerNewItemHook(options.hookName(), itemHook);
            var quota = new RecycleQuotaManager(options.hookName());
            expansion = new BreweryPlaceholderExpansion(quota, getDescription().getVersion());
            if (!expansion.install()) throw new IllegalStateException();
            transactionListener = new RecycleTransactionListener(this, quota, messages);
            Bukkit.getPluginManager().registerEvents(transactionListener, this);
            messages.console("enabled", options.hookName());
        } catch (LinkageError | RuntimeException error) {
            messages.console("invalid-api", error.getClass().getSimpleName());
            Bukkit.getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        if (itemHook != null) itemHook.close();
        if (expansion != null) expansion.close();
        if (transactionListener != null) transactionListener.close();
        HandlerList.unregisterAll(this);
        transactionListener = null;
        itemHook = null;
        expansion = null;
    }
}
