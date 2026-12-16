package com.speedrunstats;

import com.speedrunstats.core.Language;
import com.speedrunstats.core.RunArchive;
import com.speedrunstats.core.StatsExporter;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Glue between the title-screen export button and the pure-Java exporter.
 *
 * <p>Scanning every save and writing the export files happens on a background thread so the
 * title screen does not freeze while the export is running.</p>
 */
public final class SpeedrunStatsExporter {
    private static final Logger LOGGER = LogManager.getLogger("noresetstats");
    private static final long FEEDBACK_VISIBLE_MILLIS = 30000L;
    private static final AtomicBoolean EXPORTING = new AtomicBoolean(false);
    private static final ExecutorService EXPORT_EXECUTOR = Executors.newSingleThreadExecutor(
            new ThreadFactory() {
                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "noresetstats-export");
                    thread.setDaemon(true);
                    return thread;
                }
            });

    private static volatile Feedback lastFeedback;

    private SpeedrunStatsExporter() {
    }

    public static boolean isExporting() {
        return EXPORTING.get();
    }

    public static void exportFromTitleScreen() {
        if (!EXPORTING.compareAndSet(false, true)) {
            return;
        }
        final ClientConfig config = SpeedrunStatsClient.getConfig();
        final Language language = config == null || config.language == null
                ? Language.ENGLISH : config.language;
        if (config == null) {
            EXPORTING.set(false);
            lastFeedback = new Feedback(Feedback.State.FAILURE, language.exportFailed(),
                    "Config is not loaded", System.currentTimeMillis() + FEEDBACK_VISIBLE_MILLIS);
            return;
        }
        final boolean useRta = config.useRta;
        lastFeedback = new Feedback(Feedback.State.WORKING, language.exporting(), "",
                Long.MAX_VALUE);

        try {
            EXPORT_EXECUTOR.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        Path gameDirectory = FabricLoader.getInstance().getGameDir();
                        StatsManager manager = SpeedrunStatsClient.getStatsManager();
                        if (manager == null) {
                            throw new IllegalStateException("Stats manager is not loaded");
                        }
                        RunArchive.Snapshot history = manager.getArchive().snapshot();
                        StatsExporter.ExportResult result = StatsExporter.export(
                                gameDirectory.resolve("noresetstats-exports"),
                                history,
                                useRta,
                                language);
                        lastFeedback = new Feedback(
                                Feedback.State.SUCCESS,
                                language.exportedSuccess(),
                                "noresetstats-exports/" + result.directory.getFileName() + "/",
                                System.currentTimeMillis() + FEEDBACK_VISIBLE_MILLIS);
                        LOGGER.info("Exported speedrun data to {}", result.directory);
                    } catch (Exception exception) {
                        String detail = exception.getClass().getSimpleName();
                        if (exception.getMessage() != null && !exception.getMessage().isEmpty()) {
                            detail = detail + ": " + exception.getMessage();
                        }
                        detail = detail.replace('\n', ' ').replace('\r', ' ');
                        lastFeedback = new Feedback(Feedback.State.FAILURE, language.exportFailed(),
                                detail, System.currentTimeMillis() + FEEDBACK_VISIBLE_MILLIS);
                        LOGGER.error("Failed to export speedrun data", exception);
                    } finally {
                        EXPORTING.set(false);
                    }
                }
            });
        } catch (RejectedExecutionException exception) {
            EXPORTING.set(false);
            lastFeedback = new Feedback(Feedback.State.FAILURE, language.exportFailed(),
                    "Export queue is unavailable", System.currentTimeMillis() + FEEDBACK_VISIBLE_MILLIS);
            LOGGER.error("Could not schedule speedrun data export", exception);
        }
    }

    public static Feedback getLastFeedback() {
        return lastFeedback;
    }

    public static final class Feedback {
        public enum State {
            WORKING,
            SUCCESS,
            FAILURE
        }

        public final State state;
        public final String line1;
        public final String line2;
        public final long expiresAtMillis;

        Feedback(State state, String line1, String line2, long expiresAtMillis) {
            this.state = state;
            this.line1 = line1;
            this.line2 = line2;
            this.expiresAtMillis = expiresAtMillis;
        }
    }
}
