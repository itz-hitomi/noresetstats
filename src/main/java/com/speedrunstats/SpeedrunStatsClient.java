package com.speedrunstats;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Client entry point. The mod is intentionally client-only and does not touch world data.
 */
public final class SpeedrunStatsClient implements ClientModInitializer {
    public static final Logger LOGGER = LogManager.getLogger("noresetstats");

    private static volatile StatsManager statsManager;
    private static volatile ClientConfig config;

    @Override
    public void onInitializeClient() {
        Path gameDirectory = FabricLoader.getInstance().getGameDir();
        Path configDirectory = gameDirectory.resolve("config");
        Path configFile = configDirectory.resolve("noresetstats.properties");
        migrateLegacyConfig(configDirectory, configFile);
        config = ClientConfig.load(configFile);
        statsManager = new StatsManager(gameDirectory.resolve("saves"), config);
        statsManager.start();
        LOGGER.info("NoResetStats initialized; watching {}", gameDirectory.resolve("saves"));
    }

    private static void migrateLegacyConfig(Path configDirectory, Path configFile) {
        Path legacyFile = configDirectory.resolve("speedrunstats.properties");
        if (Files.isRegularFile(legacyFile) && !Files.exists(configFile)) {
            try {
                Files.createDirectories(configDirectory);
                Files.copy(legacyFile, configFile);
                LOGGER.info("Migrated legacy config {} to {}", legacyFile, configFile);
            } catch (IOException exception) {
                LOGGER.warn("Failed to migrate legacy config {}; using defaults", legacyFile, exception);
            }
        }
    }

    public static StatsManager getStatsManager() {
        return statsManager;
    }

    public static ClientConfig getConfig() {
        return config;
    }
}
