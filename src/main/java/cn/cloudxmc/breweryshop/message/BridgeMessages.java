package cn.cloudxmc.breweryshop.message;

import java.io.File;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.entity.Player;

/** 消息在启动时载入，运行时只读取文本快照并用 MiniMessage 输出。 */
public final class BridgeMessages {
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Map<String, String> messages = new ConcurrentHashMap<>();

    public BridgeMessages(JavaPlugin plugin) {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.isFile()) plugin.saveResource("messages.yml", false);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        // 兼容旧桥接消息文件：新增键从本版本默认资源补齐，不覆盖服主原有文案。
        try (var resource = plugin.getResource("messages.yml")) {
            if (resource != null) {
                var defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(resource, StandardCharsets.UTF_8));
                for (String key : defaults.getKeys(false)) {
                    messages.put(key, defaults.getString(key, key));
                }
            }
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
        for (String key : yaml.getKeys(false)) messages.put(key, yaml.getString(key, key));
    }

    public void console(String key, String value) {
        Bukkit.getConsoleSender().sendMessage(miniMessage.deserialize(
                messages.getOrDefault(key, key), Placeholder.unparsed("value", value)));
    }

    public void player(Player player, String key, String value) {
        player.sendMessage(miniMessage.deserialize(messages.getOrDefault(key, key),
                Placeholder.unparsed("value", value)));
    }
}
