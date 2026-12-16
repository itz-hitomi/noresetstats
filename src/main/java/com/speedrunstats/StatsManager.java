package com.speedrunstats;

import com.speedrunstats.core.DurationFormat;
import com.speedrunstats.core.Language;
import com.speedrunstats.core.RunArchive;
import com.speedrunstats.core.RunRecord;
import com.speedrunstats.core.SaveEntry;
import com.speedrunstats.core.SavesScanner;
import com.speedrunstats.core.StatsCalculator;
import com.speedrunstats.core.StatsSnapshot;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import net.minecraft.class_310;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Polls the saves directory in the background, merges the results into the persistent archive
 * and publishes immutable snapshots.
 */
public final class StatsManager {
    private static final Logger LOGGER = LogManager.getLogger("noresetstats");

    private final Path gameDirectory;
    private final Path savesDirectory;
    private final ClientConfig config;
    private final SavesScanner scanner = new SavesScanner();
    private final RunArchive archive;
    private final AtomicReference<StatsSnapshot> snapshot;
    private String lastSignature;
    private ScheduledExecutorService executor;
    private volatile boolean wipeInProgress;
    private volatile boolean wipeComplete;
    private volatile Throwable wipeError;
    private volatile boolean cleanupInProgress;
    private volatile boolean cleanupComplete;
    private volatile Throwable cleanupError;
    private volatile int cleanupDeleted;
    private volatile int cleanupKept;

    public StatsManager(Path gameDirectory, ClientConfig config) {
        this.gameDirectory = gameDirectory;
        this.savesDirectory = gameDirectory.resolve("saves");
        this.config = config;
        this.archive = RunArchive.open(gameDirectory);
        logWarnings();
        RunArchive.Snapshot history = this.archive.snapshot();
        this.snapshot = new AtomicReference<StatsSnapshot>(
                StatsCalculator.compute(history.runs, history.totalSaves, config.useRta,
                        config.language));
    }

    public StatsSnapshot getSnapshot() {
        return this.snapshot.get();
    }

    public RunArchive getArchive() {
        return this.archive;
    }

    public boolean hasUnfinishedSave() {
        return this.archive.hasUnfinishedPresentSave();
    }

    public boolean isUnfinishedSave(String saveName) {
        return this.archive.isUnfinishedPresent(saveName);
    }

    public boolean isWipeInProgress() {
        return this.wipeInProgress;
    }

    public boolean isWipeComplete() {
        return this.wipeComplete;
    }

    public Throwable getWipeError() {
        return this.wipeError;
    }

    public boolean isCleanupInProgress() {
        return this.cleanupInProgress;
    }

    public boolean isCleanupComplete() {
        return this.cleanupComplete;
    }

    public Throwable getCleanupError() {
        return this.cleanupError;
    }

    public int getCleanupDeleted() {
        return this.cleanupDeleted;
    }

    public int getCleanupKept() {
        return this.cleanupKept;
    }

    /**
     * Deletes old world folders while keeping the current unfinished run, PB, slowest and the
     * 10 most recent completed saves that are still on disk. The archive and evidence remain
     * untouched, so statistics do not change.
     */
    public void cleanupWorlds() {
        if (this.cleanupInProgress) {
            return;
        }
        this.cleanupInProgress = true;
        this.cleanupComplete = false;
        this.cleanupError = null;
        this.cleanupDeleted = 0;
        this.cleanupKept = 0;
        final String currentWorld = currentWorldName();
        ScheduledExecutorService currentExecutor;
        synchronized (this) {
            currentExecutor = this.executor;
        }
        if (currentExecutor == null) {
            runCleanup(currentWorld);
            return;
        }
        currentExecutor.execute(new Runnable() {
            @Override
            public void run() {
                runCleanup(currentWorld);
            }
        });
    }

    private void runCleanup(String currentWorld) {
        try {
            SavesScanner.ScanResult scan = this.scanner.scanCached(this.savesDirectory);
            if (!scan.complete) {
                throw new IOException("Could not read the saves directory");
            }
            this.archive.updateFromScan(scan);
            try {
                this.archive.saveIfDirty();
            } catch (IOException exception) {
                LOGGER.error("Could not save the NoResetStats run archive before cleanup", exception);
            }

            RunArchive.Snapshot history = this.archive.snapshot();
            StatsSnapshot stats = StatsCalculator.compute(history.runs, history.totalSaves,
                    this.config.useRta, this.config.language);
            Set<String> keep = new HashSet<String>();
            for (SaveEntry save : history.saves) {
                if (!save.isCompleted() && !save.isCheated()) {
                    keep.add(save.getSaveName());
                }
            }
            List<RunRecord> runs = new ArrayList<RunRecord>(history.runs);
            Collections.sort(runs, new Comparator<RunRecord>() {
                @Override
                public int compare(RunRecord left, RunRecord right) {
                    return Long.compare(right.getCompletedAtMillis(), left.getCompletedAtMillis());
                }
            });
            int recentAdded = 0;
            for (RunRecord run : runs) {
                if (recentAdded >= 10) {
                    break;
                }
                if (Files.isDirectory(this.savesDirectory.resolve(run.getSaveName()))) {
                    keep.add(run.getSaveName());
                    recentAdded++;
                }
            }
            if (stats.fastestSave != null && !stats.fastestSave.isEmpty()) {
                keep.add(stats.fastestSave);
            }
            if (stats.slowestSave != null && !stats.slowestSave.isEmpty()) {
                keep.add(stats.slowestSave);
            }
            if (currentWorld != null) {
                keep.add(currentWorld);
            }

            int deleted = 0;
            int kept = 0;
            Exception firstError = null;
            if (Files.isDirectory(this.savesDirectory)) {
                try (DirectoryStream<Path> worlds = Files.newDirectoryStream(this.savesDirectory)) {
                    for (Path world : worlds) {
                        if (!Files.isDirectory(world)) {
                            continue;
                        }
                        String name = world.getFileName().toString();
                        if (keep.contains(name)) {
                            kept++;
                            continue;
                        }
                        if (!Files.isRegularFile(world.resolve("level.dat"))) {
                            continue;
                        }
                        try {
                            deleteRecursively(world);
                            deleted++;
                        } catch (Exception exception) {
                            if (firstError == null) {
                                firstError = exception;
                            }
                            LOGGER.error("Could not delete old world {}", name, exception);
                        }
                    }
                }
            }
            this.cleanupDeleted = deleted;
            this.cleanupKept = kept;
            if (firstError != null) {
                this.cleanupError = firstError;
            }
            refresh();
            LOGGER.info("World cleanup deleted {} worlds and kept {}", deleted, kept);
        } catch (Exception exception) {
            if (this.cleanupError == null) {
                this.cleanupError = exception;
            }
            LOGGER.error("Could not clean up old worlds", exception);
        } finally {
            this.cleanupInProgress = false;
            this.cleanupComplete = true;
        }
    }

    private static String currentWorldName() {
        class_310 client = class_310.method_1551();
        if (client == null) {
            return null;
        }
        MinecraftServer server = client.method_1576();
        if (server == null) {
            return null;
        }
        File iconFile = server.method_3725();
        if (iconFile == null || iconFile.getParentFile() == null) {
            return null;
        }
        return iconFile.getParentFile().getName();
    }

    /**
     * Deletes every world in the instance's saves directory, the run archive and the exports,
     * then resets the statistics to zero. Configuration and mods are kept.
     */
    public void wipeAllData() {
        if (this.wipeInProgress) {
            return;
        }
        this.wipeInProgress = true;
        this.wipeComplete = false;
        this.wipeError = null;
        ScheduledExecutorService currentExecutor;
        synchronized (this) {
            currentExecutor = this.executor;
        }
        if (currentExecutor == null) {
            runWipe();
            return;
        }
        currentExecutor.execute(new Runnable() {
            @Override
            public void run() {
                runWipe();
            }
        });
    }

    private void runWipe() {
        try {
            deleteChildren(this.gameDirectory.resolve("saves"));
            deleteRecursively(this.gameDirectory.resolve("noresetstats"));
            deleteRecursively(this.gameDirectory.resolve("noresetstats-exports"));
            synchronized (this) {
                this.archive.clearAll();
                this.lastSignature = null;
                this.snapshot.set(StatsCalculator.compute(Collections.<com.speedrunstats.core.RunRecord>emptyList(),
                        0, this.config.useRta, this.config.language));
            }
            LOGGER.info("Deleted all saves, the run archive and exports; statistics start from zero");
        } catch (Exception exception) {
            this.wipeError = exception;
            LOGGER.error("Could not wipe all NoResetStats data", exception);
        } finally {
            this.wipeInProgress = false;
            this.wipeComplete = true;
        }
    }

    private static void deleteChildren(Path directory) throws IOException {
        if (directory == null || !Files.isDirectory(directory)) {
            return;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory)) {
            for (Path child : stream) {
                deleteRecursively(child);
            }
        }
    }

    private static void deleteRecursively(Path path) throws IOException {
        if (path == null || !Files.exists(path)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(path)) {
            stream.sorted(Comparator.reverseOrder()).forEach(file -> {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            });
        } catch (UncheckedIOException exception) {
            throw exception.getCause();
        }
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
        this.archive.updateFromScan(scan);
        logWarnings();
        try {
            this.archive.saveIfDirty();
        } catch (IOException exception) {
            LOGGER.error("Could not save the NoResetStats run archive", exception);
        }

        String signature = (useRta ? "1" : "0") + "|" + language.configValue() + "|"
                + this.archive.revision();
        if (signature.equals(this.lastSignature)) {
            return;
        }

        RunArchive.Snapshot history = this.archive.snapshot();
        StatsSnapshot updated = StatsCalculator.compute(history.runs, history.totalSaves, useRta,
                language);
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

    private void logWarnings() {
        for (String warning : this.archive.drainWarnings()) {
            LOGGER.warn(warning);
        }
    }
}
