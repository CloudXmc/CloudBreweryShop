package cn.cloudxmc.breweryshop.hook;

import cn.superiormc.ultimateshop.hooks.items.AbstractItemHook;
import com.dre.brewery.Brew;
import com.dre.brewery.api.BreweryApi;
import com.dre.brewery.recipe.BRecipe;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import cn.cloudxmc.breweryshop.util.SchedulerUtil;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 使用 BreweryX 的官方公开 API 识别真实酒品。
 * ID 使用“配方 ID;;品质”，让 UltimateShop 严格区分同一种酒的不同品质。
 */
public final class BreweryItemHook extends AbstractItemHook {

    private final int minimumQuality;
    private final int maximumQuality;
    private final AtomicBoolean active = new AtomicBoolean(true);

    public BreweryItemHook(String pluginName, int minimumQuality, int maximumQuality) {
        super(pluginName);
        this.minimumQuality = minimumQuality;
        this.maximumQuality = maximumQuality;
    }

    @Override
    public ItemStack getHookItemByID(Player player, String itemId) {
        if (!active.get() || itemId == null || (player != null && !SchedulerUtil.isOwner(player))) return null;
        ItemKey key = ItemKey.parse(itemId);
        if (key == null || key.quality < minimumQuality || key.quality > maximumQuality) return null;
        BRecipe recipe = BRecipe.getById(key.recipeId);
        if (recipe == null || !recipe.isValid() || recipe.getAlcohol() < 0) {
            return null;
        }

        ItemStack item = BreweryApi.createBrewItem(recipe.getId(), key.quality, player);
        return active.get() ? item : null;
    }

    @Override
    public String getIDByItemStack(ItemStack hookItem) {
        if (!active.get() || hookItem == null || hookItem.getType().isAir()) {
            return null;
        }

        Brew brew = BreweryApi.getBrew(hookItem);
        if (brew == null || brew.getCurrentRecipe() == null
                || !brew.getCurrentRecipe().isValid() || brew.getCurrentRecipe().getAlcohol() < 0) {
            return null;
        }

        int quality = brew.getQuality();
        if (quality < minimumQuality || quality > maximumQuality) {
            return null;
        }

        String recipeId = brew.getCurrentRecipe().getId();
        return !active.get() || recipeId == null || recipeId.isBlank()
                ? null : recipeId + ";;" + quality;
    }

    public void close() {
        active.set(false);
    }

    private record ItemKey(String recipeId, int quality) {
        private static ItemKey parse(String value) {
            int separator = value.lastIndexOf(";;");
            if (separator <= 0 || separator == value.length() - 2) return null;
            try {
                String id = value.substring(0, separator).trim();
                int quality = Integer.parseInt(value.substring(separator + 2).trim());
                return id.isBlank() ? null : new ItemKey(id, quality);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
    }
}
