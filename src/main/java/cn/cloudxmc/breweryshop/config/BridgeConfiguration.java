package cn.cloudxmc.breweryshop.config;

import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** 配置生成、读取与重载统一封装；交易期间不进行文件 IO。 */
public final class BridgeConfiguration {
    private final JavaPlugin plugin;

    public BridgeConfiguration(JavaPlugin plugin) { this.plugin = plugin; }

    public BridgeOptions reload() {
        File file = new File(plugin.getDataFolder(), "config.yml");
        if (!file.isFile()) plugin.saveResource("config.yml", false);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String name = yaml.getString("hook-plugin", "CloudBrewery");
        int minimum = yaml.getInt("minimum-quality", 1);
        int maximum = yaml.getInt("maximum-quality", 10);
        if (name == null || !name.matches("[A-Za-z][A-Za-z0-9_]{0,63}")
                || minimum < 1 || maximum > 10 || minimum > maximum) {
            throw new IllegalArgumentException("config");
        }
        return new BridgeOptions(name, minimum, maximum);
    }
}
