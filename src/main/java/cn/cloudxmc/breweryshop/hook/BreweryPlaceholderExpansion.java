package cn.cloudxmc.breweryshop.hook;

import cn.cloudxmc.breweryshop.manager.RecycleQuotaManager;
import cn.cloudxmc.breweryshop.util.SchedulerUtil;
import cn.superiormc.ultimateshop.managers.LanguageManager;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;

/** 仅在玩家所属上下文读取回收合计次数；不持有玩家、不创建定时任务或次数副本。 */
public final class BreweryPlaceholderExpansion extends PlaceholderExpansion implements AutoCloseable {
    private final RecycleQuotaManager quota;
    private final String version;
    private volatile boolean active = true;
    private boolean installed;

    public BreweryPlaceholderExpansion(RecycleQuotaManager quota, String version) {
        this.quota = quota; this.version = version;
    }
    @Override public String getIdentifier() { return "cloudbreweryshop"; }
    @Override public String getAuthor() { return "xWtree"; }
    @Override public String getVersion() { return version; }
    @Override public boolean persist() { return true; }

    /** 记录本实例注册结果，避免启动失败时注销其他实例的同名扩展。 */
    public boolean install() {
        installed = register();
        return installed;
    }

    @Override public String onPlaceholderRequest(Player player, String params) {
        if (!active || player == null || !SchedulerUtil.isOwner(player)) return "--";
        int separator = params.indexOf('_');
        if (separator < 1 || params.length() > 200) return null;
        String kind = params.substring(0, separator);
        if (!kind.equals("used") && !kind.equals("limit") && !kind.equals("hint")) return null;
        try {
            var usage = quota.getUsage(player, params.substring(separator + 1));
            if (!usage.ready()) return "--";
            return switch (kind) {
                case "used" -> Long.toString(usage.used());
                case "limit" -> Integer.toString(usage.limit());
                // 直接取原商店语言，不重新设计一套提示文本或配色。
                case "hint" -> LanguageManager.languageManager.getStringText(player,
                        "override-lang.placeholder.click." + (usage.used() >= usage.limit()
                                ? "sell-max-limit-player" : "sell-with-no-buy"));
                default -> null;
            };
        } catch (RuntimeException | LinkageError error) {
            return "--";
        }
    }

    @Override public void close() {
        active = false;
        if (installed) {
            installed = false;
            unregister();
        }
    }
}
