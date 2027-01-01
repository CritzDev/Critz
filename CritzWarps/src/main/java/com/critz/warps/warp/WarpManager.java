package com.critz.warps.warp;

import com.critz.warps.config.LocationData;
import com.critz.warps.util.YamlFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.permissions.Permissible;

/** Owns warps.yml. Changes are only kept in memory if they reach disk. */
public final class WarpManager {
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    private final Path file;
    private final Logger logger;
    private final Map<String, Warp> warps = new TreeMap<>();
    private YamlConfiguration yaml = new YamlConfiguration();
    private boolean writable = true;
    private Runnable changeListener = () -> {
    };

    public WarpManager(Path dataFolder, Logger logger) {
        this.file = dataFolder.resolve("warps.yml");
        this.logger = logger;
    }

    public void onChange(Runnable listener) {
        this.changeListener = listener;
    }

    public static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static boolean isValidName(String name) {
        String key = normalize(name);
        return NAME.matcher(key).matches() && !key.equals("list");
    }

    public void load() throws IOException, InvalidConfigurationException {
        YamlConfiguration loaded = new YamlConfiguration();
        if (Files.exists(file)) {
            try {
                loaded = YamlFiles.load(file);
            } catch (IOException | InvalidConfigurationException e) {
                // Never overwrite a file we could not read.
                writable = false;
                throw e;
            }
        }
        Map<String, Warp> result = new TreeMap<>();
        ConfigurationSection root = loaded.getConfigurationSection("warps");
        if (root != null) {
            for (String key : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(key);
                LocationData location = section == null ? null
                        : LocationData.read(section.getConfigurationSection("location"));
                if (location == null || !isValidName(key)) {
                    // The entry stays in the file so the admin can repair it.
                    logger.warning("Skipping invalid warp '" + key + "' in warps.yml");
                    continue;
                }
                String name = normalize(key);
                result.put(name, new Warp(name, section.getString("display-name", key),
                        section.getString("description", ""), section.getString("icon", "ENDER_PEARL"),
                        section.getBoolean("permission-required", false), location));
            }
        }
        yaml = loaded;
        writable = true;
        warps.clear();
        warps.putAll(result);
        changeListener.run();
    }

    public Warp get(String name) {
        return warps.get(normalize(name));
    }

    public List<Warp> all() {
        return new ArrayList<>(warps.values());
    }

    public static boolean canAccess(Permissible who, Warp warp) {
        return who.hasPermission("critzwarps.admin") || !warp.permissionRequired()
                || who.hasPermission(warp.permission());
    }

    public void put(Warp warp) throws IOException {
        String path = "warps." + existingKey(warp.name());
        ensureWritable();
        String before = yaml.saveToString();
        ConfigurationSection section = yaml.createSection(path);
        section.set("display-name", warp.displayName());
        section.set("description", warp.description());
        section.set("icon", warp.icon());
        section.set("permission-required", warp.permissionRequired());
        warp.location().write(section.createSection("location"));
        persist(before);
        warps.put(warp.name(), warp);
        changeListener.run();
    }

    public boolean delete(String name) throws IOException {
        Warp warp = get(name);
        if (warp == null) {
            return false;
        }
        ensureWritable();
        String before = yaml.saveToString();
        yaml.set("warps." + existingKey(warp.name()), null);
        persist(before);
        warps.remove(warp.name());
        changeListener.run();
        return true;
    }

    /** Hand-edited files may use capitals in keys. */
    private String existingKey(String name) {
        ConfigurationSection root = yaml.getConfigurationSection("warps");
        if (root != null) {
            for (String key : root.getKeys(false)) {
                if (normalize(key).equals(name)) {
                    return key;
                }
            }
        }
        return name;
    }

    private void ensureWritable() throws IOException {
        if (!writable) {
            throw new IOException("warps.yml could not be read; fix it and run /critzwarps reload");
        }
    }

    private void persist(String before) throws IOException {
        try {
            YamlFiles.save(yaml, file);
        } catch (IOException e) {
            try {
                yaml.loadFromString(before);
            } catch (InvalidConfigurationException impossible) {
                e.addSuppressed(impossible);
            }
            throw e;
        }
    }
}
