package cn.cloudxmc.breweryshop.manager;

import cn.superiormc.ultimateshop.managers.CacheManager;
import cn.superiormc.ultimateshop.objects.buttons.ObjectItem;
import com.dre.brewery.recipe.BRecipe;
import org.bukkit.entity.Player;
import cn.cloudxmc.breweryshop.util.SchedulerUtil;
import cn.superiormc.ultimateshop.managers.ConfigManager;

/** 只合计 UltimateShop 已有成交记录；不保存第二份次数，不负责库存或经济。 */
public final class RecycleQuotaManager {
    public static final String SHOP_PREFIX = "brew-recycle-";
    private static final String GRADES = "ABCDEFGHIJ";
    private final String hookName;

    public RecycleQuotaManager(String hookName) { this.hookName = hookName; }

    public boolean concerns(ObjectItem item) {
        if (item.getShop().startsWith(SHOP_PREFIX)) return true;
        var products = item.getItemConfig().getConfigurationSection("products");
        if (products == null) return false;
        for (String key : products.getKeys(false)) {
            if (hookName.equals(products.getString(key + ".hook-plugin"))) return true;
        }
        return false;
    }

    /** 调用方已核实 Entity 所有权；每次最多检查10条，成功才由商店增加对应计数。 */
    public Decision check(Player player, ObjectItem selected, int amount) {
        String shopId = selected.getShop();
        if (!shopId.startsWith(SHOP_PREFIX) || amount < 1) return new Decision("invalid-shop", "");
        if (selected.getProduct().length() != 1 || GRADES.indexOf(selected.getProduct()) < 0
                || selected != selected.getShopObject().getProduct(selected.getProduct())) {
            return new Decision("invalid-shop", "");
        }
        String recipeId = shopId.substring(SHOP_PREFIX.length());
        BRecipe recipe = BRecipe.getById(recipeId);
        if (recipe == null || !recipe.isValid() || recipe.getAlcohol() < 0) {
            return new Decision("excluded-drink", "");
        }
        var manager = CacheManager.cacheManager;
        var cache = manager == null ? null : manager.getObjectCache(player);
        if (cache == null || cache.canNotModify()) return new Decision("cache-not-ready", "");
        // 展示和授权共用同一读取入口，避免两份合计逻辑不一致。
        Usage usage = getUsage(player, recipeId);
        if (!usage.ready()) return new Decision("invalid-shop", "");
        return usage.used() + amount > usage.limit()
                ? new Decision("quota-reached", usage.used() + "/" + usage.limit())
                : new Decision(null, "");
    }

    private boolean validGrade(ObjectItem grade, String recipeId, int quality) {
        var config = grade.getItemConfig();
        var products = config.getConfigurationSection("products");
        return products != null && products.getKeys(false).size() == 1
                && hookName.equals(products.getString("1.hook-plugin"))
                && (recipeId + ";;" + quality).equals(products.getString("1.hook-item"))
                && products.getInt("1.amount", 1) == 1
                && grade.getSharedUseTimesKey() == null
                && grade.getBuyPrice().empty && !grade.getSellPrice().empty
                && "TIMED".equalsIgnoreCase(config.getString("sell-times-reset-mode"))
                && "00:00:00".equals(config.getString("sell-times-reset-time"));
    }

    /** 展示与交易使用同一组十档成交记录；没有异步读取活状态或第二份持久化计数。 */
    public Usage getUsage(Player player, String recipeId) {
        if (!SchedulerUtil.isOwner(player) || !recipeId.matches("[a-z0-9_]{1,128}")) return Usage.unavailable();
        BRecipe recipe = BRecipe.getById(recipeId);
        if (recipe == null || !recipe.isValid() || recipe.getAlcohol() < 0) return Usage.unavailable();
        var shop = ConfigManager.configManager.getShop(SHOP_PREFIX + recipeId);
        var cache = CacheManager.cacheManager.getObjectCache(player);
        if (shop == null || cache == null || cache.canNotModify()) return Usage.unavailable();
        ObjectItem first = shop.getProduct("A");
        if (first == null) return Usage.unavailable();
        int limit = first.getPlayerSellLimit(player);
        if (limit < 1 || limit > 10000) return Usage.unavailable();
        long used = 0;
        for (int quality = 1; quality <= 10; quality++) {
            ObjectItem grade = shop.getProduct(String.valueOf(GRADES.charAt(quality - 1)));
            if (grade == null || !validGrade(grade, recipeId, quality)
                    || grade.getPlayerSellLimit(player) != limit) return Usage.unavailable();
            var counter = cache.getUseTimesCache(grade);
            if (counter == null) return Usage.unavailable();
            counter.refreshTimes();
            int count = counter.getSellUseTimes();
            if (count < 0) return Usage.unavailable();
            used += count;
        }
        return new Usage(used, limit, true);
    }

    public record Usage(long used, int limit, boolean ready) {
        private static Usage unavailable() { return new Usage(0, 0, false); }
    }

    public record Decision(String messageKey, String value) {
        public boolean allowed() { return messageKey == null; }
    }
}
