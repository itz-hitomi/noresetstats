package com.speedrunstats;

import com.speedrunstats.core.DurationFormat;
import com.speedrunstats.core.Language;
import com.speedrunstats.core.RunRecord;
import com.speedrunstats.core.SavesScanner;
import com.speedrunstats.core.StatsCalculator;
import com.speedrunstats.core.StatsSnapshot;
import java.nio.file.Path;
import java.util.Collections;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Polls the saves directory in the background and publishes immutable snapshots.
 */
public final class StatsManager {
    private static final Logger LOGGER = LogManager.getLogger("noresetstats");

    private final Path savesDirectory;
    private final ClientConfig config;
    private final SavesScanner scanner = new SavesScanner();
    private final AtomicReference<StatsSnapshot> snapshot;
    private String lastSignature;
    private ScheduledExecutorService executor;

    public StatsManager(Path savesDirectory, ClientConfig config) {
        this.savesDirectory = savesDirectory;
        this.config = config;
        this.snapshot = new AtomicReference<StatsSnapshot>(
                StatsCalculator.compute(Collections.<RunRecord>emptyList(), 0, config.useRta,
                        config.language));
    }

    public StatsSnapshot getSnapshot() {
        return this.snapshot.get();
    }

    public void requestRefresh() {
        ScheduledExecutorService currentExecutor;
        synchronized (this) {
            currentExecutor = this.executor;
        }
        if (currentExecutor != null) {
            currentExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        refresh();
                    } catch (Throwable throwable) {
                        LOGGER.error("Unexpected error while refreshing speedrun statistics", throwable);
                    }
                }
            });
        }
    }

    public synchronized void start() {
        if (this.executor != null) {
            return;
        }
        this.executor = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "noresetstats-watcher");
                thread.setDaemon(true);
                return thread;
            }
        });
        this.executor.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                try {
                    refresh();
                } catch (Throwable throwable) {
                    LOGGER.error("Unexpected error while refreshing speedrun statistics", throwable);
                }
            }
        }, 0L, (long) this.config.pollIntervalMillis, TimeUnit.MILLISECONDS);
    }

    private void refresh() {
        boolean useRta = this.config.useRta;
        Language language = this.config.language;
        SavesScanner.ScanResult scan = this.scanner.scanCached(this.savesDirectory);
        if (!scan.complete) {
            // The saves directory could not be listed completely. Keep the last good snapshot
            // instead of publishing statistics that silently miss some saves.
            return;
        }

        StringBuilder signatureBuilder = new StringBuilder();
        signatureBuilder.append(useRta).append('|')
                .append(language.configValue()).append('|')
                .append(scan.totalSaves).append('|');
        for (RunRecord run : scan.runs) {
            signatureBuilder.append(run.getSaveName()).append('|')
                    .append(run.getIgtMillis()).append('|')
                    .append(run.getRtaMillis()).append('|')
                    .append(run.isCheated()).append(';');
        }
        String signature = signatureBuilder.toString();
        if (signature.equals(this.lastSignature)) {
            return;
        }

        StatsSnapshot updated = StatsCalculator.compute(scan.runs, scan.totalSaves, useRta, language);
        this.lastSignature = signature;
        this.snapshot.set(updated);
        LOGGER.info(
                "Speedrun statistics updated: {}/{} completed, mean {}, median {}, stddev {}, fastest {}, slowest {}",
                Integer.valueOf(updated.completedRuns), Integer.valueOf(updated.totalSaves),
                updated.completedRuns == 0 ? "--" : DurationFormat.formatDuration(Math.round(updated.meanMillis)),
                updated.completedRuns == 0 ? "--" : DurationFormat.formatDuration(Math.round(updated.medianMillis)),
                updated.completedRuns == 0 ? "--" : DurationFormat.formatDuration(Math.round(updated.populationStdDevMillis)),
                updated.completedRuns == 0 ? "--" : DurationFormat.formatDuration(updated.fastestMillis),
                updated.completedRuns == 0 ? "--" : DurationFormat.formatDuration(updated.slowestMillis));
    }
}
