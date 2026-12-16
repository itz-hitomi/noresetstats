package com.speedrunstats.core;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Persistent, save-independent history of every world the mod has seen.
 *
 * <p>The archive lives in {@code <game dir>/noresetstats/}. Its metadata is stored in
 * {@code history.tsv}, and the first completion of a save also copies the small SpeedRunIGT
 * evidence files ({@code record.json}, {@code events.log} and {@code logs/igt_timer.log}) into
 * {@code evidence/<save name>/}. Once a save has been seen it stays in the archive even when
 * its world folder is removed, so deleting a save cannot change the statistics. Completed
 * results are immutable snapshots: editing the source logs later does not change them.</p>
 */
public final class RunArchive {
    private static final String HISTORY_FILE = "history.tsv";
    private static final String EVIDENCE_DIR = "evidence";
    private static final String[] EVIDENCE_FILES = {
            "record.json",
            "events.log",
            "logs/igt_timer.log"
    };

    private final Path archiveRoot;
    private final Path savesDirectory;
    private final Path historyFile;
    private final Path evidenceRoot;
    private final Map<String, Entry> entries = new LinkedHashMap<String, Entry>();
    private final List<String> warnings = new ArrayList<String>();
    private long revision;
    private boolean dirty;

    private RunArchive(Path gameDirectory) {
        this.archiveRoot = gameDirectory.resolve("noresetstats");
        this.savesDirectory = gameDirectory.resolve("saves");
        this.historyFile = this.archiveRoot.resolve(HISTORY_FILE);
        this.evidenceRoot = this.archiveRoot.resolve(EVIDENCE_DIR);
    }

    /**
     * Loads the archive. An unreadable archive file is moved aside with a {@code .corrupt-*}
     * suffix instead of being overwritten; the problem is reported through {@link #drainWarnings()}.
     */
    public static RunArchive open(Path gameDirectory) {
        RunArchive archive = new RunArchive(gameDirectory);
        try {
            archive.load();
        } catch (IOException | RuntimeException exception) {
            archive.warnings.add("Could not read run archive " + archive.historyFile + ": " + exception);
            archive.backupBrokenArchive();
        }
        archive.purgeCheatedEntries();
        return archive;
    }

    public synchronized long revision() {
        return this.revision;
    }

    public synchronized List<String> drainWarnings() {
        if (this.warnings.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> drained = new ArrayList<String>(this.warnings);
        this.warnings.clear();
        return drained;
    }

    /**
     * Whether the current instance has a save that is present on disk, unfinished and not
     * cheated. Deleted archived records do not count.
     */
    public synchronized boolean hasUnfinishedPresentSave() {
        for (Entry entry : this.entries.values()) {
            if (entry.present && !entry.completed && !entry.cheated) {
                return true;
            }
        }
        return false;
    }

    public synchronized boolean isUnfinishedPresent(String saveName) {
        Entry entry = this.entries.get(saveName);
        return entry != null && entry.present && !entry.completed && !entry.cheated;
    }

    /**
     * Forgets all in-memory history. Used after the caller has removed the archive files.
     */
    public synchronized void clearAll() {
        this.entries.clear();
        this.warnings.clear();
        this.revision++;
        this.dirty = false;
    }

    /**
     * Merges a fresh scan into the archive. Saves that disappeared from disk stay archived.
     */
    public synchronized boolean updateFromScan(SavesScanner.ScanResult scan) {
        if (scan == null) {
            return false;
        }
        boolean changed = false;
        Set<String> seen = new HashSet<String>();
        for (SaveEntry save : scan.saves) {
            String saveName = save.getSaveName();
            if (save.isCheated()) {
                // A world with cheats enabled before the first credits event is not a valid
                // run at all. Discard its archive row and any evidence that was already saved.
                Entry removed = this.entries.remove(saveName);
                boolean evidenceExisted = deleteEvidence(saveName);
                if (removed != null || evidenceExisted) {
                    changed = true;
                }
                seen.add(saveName);
                continue;
            }
            seen.add(saveName);
            Entry entry = this.entries.get(saveName);
            if (entry == null) {
                entry = new Entry(saveName);
                this.entries.put(saveName, entry);
                changed = true;
            }
            if (!entry.present) {
                entry.present = true;
                changed = true;
            }
            RunRecord run = save.getRun();
            if (run != null) {
                if (!entry.completed) {
                    entry.completed = true;
                    entry.igtMillis = run.getIgtMillis();
                    entry.rtaMillis = run.getRtaMillis();
                    entry.cheated = run.isCheated();
                    entry.completedAtMillis = run.getCompletedAtMillis();
                    changed = true;
                } else {
                    // A completed result is immutable. Only a later conservative cheat
                    // detection or a previously unknown completion time is allowed to fill in.
                    if (run.isCheated() && !entry.cheated) {
                        entry.cheated = true;
                        changed = true;
                    }
                    if (entry.completedAtMillis <= 0L && run.getCompletedAtMillis() > 0L) {
                        entry.completedAtMillis = run.getCompletedAtMillis();
                        changed = true;
                    }
                }
            }
        }
        for (Entry entry : this.entries.values()) {
            if (entry.present && !seen.contains(entry.saveName)) {
                entry.present = false;
                changed = true;
            }
        }
        for (Entry entry : this.entries.values()) {
            if (entry.completed) {
                copyEvidenceIfMissing(entry);
            }
        }
        if (changed) {
            this.revision++;
            this.dirty = true;
        }
        return changed;
    }

    /**
     * Writes the archive metadata when something changed.
     */
    public synchronized boolean saveIfDirty() throws IOException {
        if (!this.dirty) {
            return false;
        }
        Files.createDirectories(this.archiveRoot);
        List<Entry> sorted = new ArrayList<Entry>(this.entries.values());
        Collections.sort(sorted, new Comparator<Entry>() {
            @Override
            public int compare(Entry first, Entry second) {
                int result = first.saveName.compareToIgnoreCase(second.saveName);
                return result != 0 ? result : first.saveName.compareTo(second.saveName);
            }
        });
        StringBuilder text = new StringBuilder();
        text.append("# NoResetStats archive v1\n");
        text.append("# saveName\tpresent\tcompleted\tigtMillis\trtaMillis\tcheated\tcompletedAtMillis\n");
        for (Entry entry : sorted) {
            text.append(encode(entry.saveName)).append('\t')
                    .append(entry.present ? '1' : '0').append('\t')
                    .append(entry.completed ? '1' : '0').append('\t')
                    .append(entry.igtMillis).append('\t')
                    .append(entry.rtaMillis).append('\t')
                    .append(entry.cheated ? '1' : '0').append('\t')
                    .append(entry.completedAtMillis).append('\n');
        }
        Path temp = this.historyFile.resolveSibling(HISTORY_FILE + ".tmp");
        Files.write(temp, text.toString().getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE);
        try {
            Files.move(temp, this.historyFile, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temp, this.historyFile, StandardCopyOption.REPLACE_EXISTING);
        }
        this.dirty = false;
        return true;
    }

    /**
     * Returns an immutable view of every archived save, including saves that were deleted from
     * disk.
     */
    public synchronized Snapshot snapshot() {
        List<SaveEntry> saves = new ArrayList<SaveEntry>(this.entries.size());
        List<RunRecord> runs = new ArrayList<RunRecord>();
        for (Entry entry : this.entries.values()) {
            if (entry.completed) {
                RunRecord run = new RunRecord(entry.saveName, entry.igtMillis, entry.rtaMillis,
                        entry.cheated, entry.completedAtMillis);
                saves.add(new SaveEntry(entry.saveName, run));
                runs.add(run);
            } else {
                saves.add(new SaveEntry(entry.saveName, null));
            }
        }
        Comparator<SaveEntry> saveOrder = new Comparator<SaveEntry>() {
            @Override
            public int compare(SaveEntry first, SaveEntry second) {
                int result = first.getSaveName().compareToIgnoreCase(second.getSaveName());
                return result != 0 ? result : first.getSaveName().compareTo(second.getSaveName());
            }
        };
        Comparator<RunRecord> runOrder = new Comparator<RunRecord>() {
            @Override
            public int compare(RunRecord first, RunRecord second) {
                int result = first.getSaveName().compareToIgnoreCase(second.getSaveName());
                return result != 0 ? result : first.getSaveName().compareTo(second.getSaveName());
            }
        };
        Collections.sort(saves, saveOrder);
        Collections.sort(runs, runOrder);
        return new Snapshot(saves.size(), Collections.unmodifiableList(saves),
                Collections.unmodifiableList(runs));
    }

    public static final class Snapshot {
        public final int totalSaves;
        public final List<SaveEntry> saves;
        public final List<RunRecord> runs;

        Snapshot(int totalSaves, List<SaveEntry> saves, List<RunRecord> runs) {
            this.totalSaves = totalSaves;
            this.saves = saves;
            this.runs = runs;
        }
    }

    private void load() throws IOException {
        if (!Files.isRegularFile(this.historyFile)) {
            return;
        }
        List<String> lines = Files.readAllLines(this.historyFile, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.trim().isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] fields = line.split("\t", -1);
            if (fields.length != 7) {
                throw new IOException("Malformed archive line " + (i + 1) + ": expected 7 fields");
            }
            try {
                String saveName = decode(fields[0]);
                if (saveName.isEmpty() || this.entries.containsKey(saveName)) {
                    throw new IOException("Invalid or duplicate save name on archive line " + (i + 1));
                }
                Entry entry = new Entry(saveName);
                entry.present = parseBit(fields[1], i + 1);
                entry.completed = parseBit(fields[2], i + 1);
                entry.igtMillis = Long.parseLong(fields[3]);
                entry.rtaMillis = Long.parseLong(fields[4]);
                entry.cheated = parseBit(fields[5], i + 1);
                entry.completedAtMillis = Long.parseLong(fields[6]);
                this.entries.put(saveName, entry);
            } catch (IllegalArgumentException exception) {
                throw new IOException("Malformed archive line " + (i + 1), exception);
            }
        }
    }

    private void backupBrokenArchive() {
        if (!Files.isRegularFile(this.historyFile)) {
            return;
        }
        Path backup = this.historyFile.resolveSibling(
                HISTORY_FILE + ".corrupt-" + System.currentTimeMillis());
        try {
            Files.move(this.historyFile, backup, StandardCopyOption.REPLACE_EXISTING);
            this.warnings.add("Moved unreadable run archive to " + backup);
        } catch (IOException exception) {
            this.warnings.add("Could not move unreadable run archive aside: " + exception);
        }
    }

    private void copyEvidenceIfMissing(Entry entry) {
        Path sourceRoot = this.savesDirectory.resolve(entry.saveName).resolve("speedrunigt");
        if (!Files.isDirectory(sourceRoot)) {
            return;
        }
        Path destinationRoot = this.evidenceRoot.resolve(entry.saveName);
        for (String relativePath : EVIDENCE_FILES) {
            Path source = sourceRoot.resolve(relativePath);
            if (!Files.isRegularFile(source)) {
                continue;
            }
            Path destination = destinationRoot.resolve(relativePath);
            if (Files.isRegularFile(destination)) {
                continue;
            }
            try {
                Path parent = destination.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Path temp = destination.resolveSibling(destination.getFileName().toString() + ".tmp");
                Files.copy(source, temp, StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.move(temp, destination, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException | RuntimeException exception) {
                this.warnings.add("Could not archive evidence file " + source + ": " + exception);
            }
        }
    }

    private void purgeCheatedEntries() {
        List<String> names = new ArrayList<String>();
        for (Entry entry : this.entries.values()) {
            if (entry.cheated) {
                names.add(entry.saveName);
            }
        }
        for (String name : names) {
            this.entries.remove(name);
            deleteEvidence(name);
            this.revision++;
            this.dirty = true;
        }
    }

    private boolean deleteEvidence(String saveName) {
        Path directory = this.evidenceRoot.resolve(saveName);
        if (!Files.exists(directory)) {
            return false;
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException exception) {
                    this.warnings.add("Could not delete invalid save evidence " + path + ": " + exception);
                }
            });
        } catch (IOException exception) {
            this.warnings.add("Could not delete invalid save evidence " + directory + ": " + exception);
        }
        return true;
    }

    private static boolean parseBit(String value, int lineNumber) throws IOException {
        if ("1".equals(value)) {
            return true;
        }
        if ("0".equals(value)) {
            return false;
        }
        throw new IOException("Invalid flag on archive line " + lineNumber);
    }

    private static String encode(String value) throws IOException {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException exception) {
            throw new IOException("UTF-8 is not available", exception);
        }
    }

    private static String decode(String value) throws IOException {
        try {
            return URLDecoder.decode(value, "UTF-8");
        } catch (UnsupportedEncodingException exception) {
            throw new IOException("UTF-8 is not available", exception);
        }
    }

    private static final class Entry {
        final String saveName;
        boolean present;
        boolean completed;
        long igtMillis;
        long rtaMillis;
        boolean cheated;
        long completedAtMillis;

        Entry(String saveName) {
            this.saveName = saveName;
        }
    }
}
