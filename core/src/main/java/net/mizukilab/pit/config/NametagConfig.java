package net.mizukilab.pit.config;

import net.mizukilab.pit.util.configuration.ConfigFiles;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.util.Map;

public final class NametagConfig {
    private NametagConfig() { }
    public static YamlConfiguration load(JavaPlugin plugin, YamlConfiguration tab) {
        File file = new File(plugin.getDataFolder(), "tag.yml");
        if (!file.exists()) {
            YamlConfiguration migrated = new YamlConfiguration();
            Map.of("enabled", "enabled", "prefix", "tagprefix", "suffix", "tagsuffix").forEach((oldKey, newKey) -> {
                if (tab.contains("nametag." + oldKey)) migrated.set(newKey, tab.get("nametag." + oldKey));
            });
            if (!migrated.getKeys(false).isEmpty()) {
                try { migrated.save(file); } catch (IOException ex) { throw new IllegalStateException("Cannot migrate " + file, ex); }
            }
        }
        return ConfigFiles.load(plugin, file, "tag.yml");
    }
}
