package com.speedrunstats;

import com.speedrunstats.core.Language;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Client-side settings stored in config/noresetstats.properties.
 */
public final class ClientConfig {
    private static final Logger LOGGER = LogManager.getLogger("noresetstats");

    private final Path file;

    public volatile boolean showOnTitle = true;
    public volatile boolean showInHud = true;
    public volatile Language language = Language.ENGLISH;
    public volatile boolean useRta = false;
    public volatile int pollIntervalMillis = 1500;
    public volatile int titleX = 4;
    public volatile int titleY = 4;
    public volatile int hudX = 0;
    public volatile int hudY = 4;
    public volatile int backgroundAlpha = 160;
    public volatile boolean debugMode = false;

    private ClientConfig(Path file) {
        this.file = file;
    }

    public static ClientConfig load(Path file) {
        ClientConfig config = new ClientConfig(file);
        if (Files.isRegularFile(file)) {
            config.read();
        } else {
            config.save();
        }
        return config;
    }

    private void read() {
        Properties properties = new Properties();
        try (BufferedReader reader = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not read {}; using defaults", this.file, exception);
            return;
        }

        this.showOnTitle = readBoolean(properties, "show_on_title", this.showOnTitle);
        this.showInHud = readBoolean(properties, "show_in_hud", this.showInHud);
        this.language = Language.fromConfig(properties.getProperty("language"));
        this.useRta = readBoolean(properties, "use_rta", this.useRta);
        this.pollIntervalMillis = clamp(readInt(properties, "poll_interval_ms", this.pollIntervalMillis), 500, 60000);
        this.titleX = Math.max(0, readInt(properties, "title_x", this.titleX));
        this.titleY = Math.max(0, readInt(properties, "title_y", this.titleY));
        this.hudX = readInt(properties, "hud_x", this.hudX);
        this.hudY = Math.max(0, readInt(properties, "hud_y", this.hudY));
        this.backgroundAlpha = clamp(readInt(properties, "background_alpha", this.backgroundAlpha), 0, 255);
        this.debugMode = readBoolean(properties, "debug_mode", this.debugMode);
    }

    public synchronized void save() {
        Properties properties = new Properties();
        properties.setProperty("show_on_title", Boolean.toString(this.showOnTitle));
        properties.setProperty("show_in_hud", Boolean.toString(this.showInHud));
        properties.setProperty("language", this.language.configValue());
        properties.setProperty("use_rta", Boolean.toString(this.useRta));
        properties.setProperty("poll_interval_ms", Integer.toString(this.pollIntervalMillis));
        properties.setProperty("title_x", Integer.toString(this.titleX));
        properties.setProperty("title_y", Integer.toString(this.titleY));
        properties.setProperty("hud_x", Integer.toString(this.hudX));
        properties.setProperty("hud_y", Integer.toString(this.hudY));
        properties.setProperty("background_alpha", Integer.toString(this.backgroundAlpha));
        properties.setProperty("debug_mode", Boolean.toString(this.debugMode));

        Path temp = this.file.resolveSibling(this.file.getFileName().toString() + ".tmp");
        try {
            Path parent = this.file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                properties.store(writer, "NoResetStats client settings. Restart the game after editing this file.");
            }
            try {
                Files.move(temp, this.file, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temp, this.file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not save {}", this.file, exception);
            try {
                Files.deleteIfExists(temp);
            } catch (IOException ignored) {
                // Best effort cleanup of the temporary config file.
            }
        }
    }

    private static boolean readBoolean(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        return "true".equalsIgnoreCase(value.trim());
    }

    private static int readInt(Properties properties, String key, int fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
