package com.critz.warps.config;

import com.critz.warps.util.YamlFiles;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/** Owns config.yml. Missing keys fall back to the defaults bundled in the jar. */
public final class ConfigManager {
    private final Path file;
    private final Supplier<InputStream> defaults;
    private YamlConfiguration config = new YamlConfiguration();

    public ConfigManager(Path dataFolder, Supplier<InputStream> defaults) {
        this.file = dataFolder.resolve("config.yml");
        this.defaults = defaults;
    }

    /** Reads the file from disk. On failure the previously loaded settings stay active. */
    public void reload() throws IOException, InvalidConfigurationException {
        if (Files.notExists(file)) {
            Files.createDirectories(file.getParent());
            try (InputStream in = defaults.get()) {
                Files.copy(in, file);
            }
        }
        config = read();
    }

    private YamlConfiguration read() throws IOException, InvalidConfigurationException {
        YamlConfiguration loaded = YamlFiles.load(file);
        try (Reader reader = new InputStreamReader(defaults.get(), StandardCharsets.UTF_8)) {
            loaded.setDefaults(YamlConfiguration.loadConfiguration(reader));
        }
        return loaded;
    }

    public YamlConfiguration get() {
        return config;
    }

    public LocationData spawn() {
        return LocationData.read(config.getConfigurationSection("spawn.location"));
    }

    /** Re-reads the file first so manual edits that were not reloaded yet are not overwritten. */
    public void saveSpawn(LocationData spawn) throws IOException, InvalidConfigurationException {
        YamlConfiguration latest = read();
        spawn.write(latest.createSection("spawn.location"));
        YamlFiles.save(latest, file);
        config = latest;
    }
}
