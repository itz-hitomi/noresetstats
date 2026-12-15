package com.speedrunstats;

import com.speedrunstats.core.StatsExporter;
import com.speedrunstats.core.Language;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Glue between the title-screen export button and the pure-Java exporter.
 */
public final class SpeedrunStatsExporter {
    private static final Logger LOGGER = LogManager.getLogger("noresetstats");
    private static final long FEEDBACK_VISIBLE_MILLIS = 30000L;

    private static volatile Feedback lastFeedback;

    private SpeedrunStatsExporter() {
    }

    public static void exportFromTitleScreen() {
        long now = System.currentTimeMillis();
        Language language = Language.ENGLISH;
        try {
            ClientConfig config = SpeedrunStatsClient.getConfig();
            if (config == null) {
                throw new IllegalStateException("Config is not loaded");
            }
            Path gameDirectory = FabricLoader.getInstance().getGameDir();
            StatsExporter.ExportResult result = StatsExporter.export(
                    gameDirectory.resolve("noresetstats-exports"),
                    gameDirectory.resolve("saves"),
                    config.useRta,
                    config.excludeCheatedRuns,
                    config.language);
            language = config.language == null ? Language.ENGLISH : config.language;
            lastFeedback = new Feedback(
                    true,
                    language.exportedSuccess(),
                    "noresetstats-exports/" + result.directory.getFileName() + "/",
                    now + FEEDBACK_VISIBLE_MILLIS);
            LOGGER.info("Exported speedrun data to {}", result.directory);
        } catch (Exception exception) {
            String detail = exception.getClass().getSimpleName();
            if (exception.getMessage() != null && !exception.getMessage().isEmpty()) {
                detail = detail + ": " + exception.getMessage();
            }
            detail = detail.replace('\n', ' ').replace('\r', ' ');
            lastFeedback = new Feedback(false, language.exportFailed(), detail, now + FEEDBACK_VISIBLE_MILLIS);
            LOGGER.error("Failed to export speedrun data", exception);
        }
    }

    public static Feedback getLastFeedback() {
        return lastFeedback;
    }

    public static final class Feedback {
        public final boolean success;
        public final String line1;
        public final String line2;
        public final long expiresAtMillis;

        Feedback(boolean success, String line1, String line2, long expiresAtMillis) {
            this.success = success;
            this.line1 = line1;
            this.line2 = line2;
            this.expiresAtMillis = expiresAtMillis;
        }
    }
}
