package com.speedrunstats.core;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads completed runs from the instance's saves directory.
 *
 * <p>SpeedRunIGT writes the completion event {@code rsg.credits <RTA> <IGT>} into
 * {@code <save>/speedrunigt/events.log}, appends cheat events such as
 * {@code common.enable_cheats <RTA> <IGT>} to the same file, and writes the formatted result into
 * {@code <save>/speedrunigt/logs/igt_timer.log}. This class deliberately reads only plain-text
 * files and never opens or modifies a world.</p>
 *
 * <p>A save counts as completed only when events.log contains {@code rsg.credits}. Cheats
 * enabled before the first {@code rsg.credits} event taint the run; cheats enabled after that
 * event (for example to inspect the world after finishing) do not. If several credits events
 * exist, only the first one is considered.</p>
 *
 * <p>An instance used for polling keeps per-file caches (size, modification time, read offset
 * and partially read line), so each poll only reads the bytes appended since the previous poll.
 * A transient read error keeps the previous cached result. One unreadable save never prevents
 * the other saves from being read.</p>
 */
public final class SavesScanner {
    private static final Pattern RESULT_LINE_PATTERN = Pattern.compile("^Result\\s*>\\s*(.*)$");
    private static final Pattern IGT_PATTERN = Pattern.compile(
            "\\bIGT:\\s*([0-9]+(?::[0-9]+)*(?:\\.[0-9]+)?)");
    private static final Pattern RTA_PATTERN = Pattern.compile(
            "\\bRTA:\\s*([0-9]+(?::[0-9]+)*(?:\\.[0-9]+)?)");
    private static final Pattern CREDITS_VALUES_PATTERN = Pattern.compile(
            "^rsg\\.credits\\s+([0-9]+)\\s+([0-9]+).*$");
    private static final Pattern RUN_DATE_PATTERN = Pattern.compile(
            "^Run Date\\s*:\\s*(\\d{2}\\.\\d{2}\\.\\d{2} \\d{2}:\\d{2}:\\d{2}).*$");
    private static final DateTimeFormatter RUN_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yy.MM.dd HH:mm:ss");
    private static final int MAX_PENDING_CHARS = 8192;

    private final Map<Path, SaveCache> caches = new HashMap<Path, SaveCache>();

    public static final class ScanResult {
        public final int totalSaves;
        public final List<RunRecord> runs;
        public final List<SaveEntry> saves;
        /**
         * {@code false} when the saves directory could not be listed completely. Callers that
         * publish statistics should keep their previous snapshot in that case.
         */
        public final boolean complete;

        ScanResult(int totalSaves, List<RunRecord> runs, List<SaveEntry> saves, boolean complete) {
            this.totalSaves = totalSaves;
            this.runs = runs;
            this.saves = saves;
            this.complete = complete;
        }
    }

    /**
     * One-shot scan without caching. Used by exports and tests.
     */
    public static ScanResult scan(Path savesDirectory) {
        return new SavesScanner().scanCached(savesDirectory);
    }

    /**
     * Scan using this instance's per-save cache. Intended for a single polling thread.
     */
    public ScanResult scanCached(Path savesDirectory) {
        List<RunRecord> runs = new ArrayList<RunRecord>();
        List<SaveEntry> saves = new ArrayList<SaveEntry>();
        if (savesDirectory == null || !Files.isDirectory(savesDirectory)) {
            this.caches.clear();
            return new ScanResult(0, runs, saves, true);
        }

        boolean complete = true;
        Set<Path> seen = new HashSet<Path>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(savesDirectory)) {
            Iterator<Path> iterator = stream.iterator();
            while (true) {
                Path save;
                try {
                    if (!iterator.hasNext()) {
                        break;
                    }
                    save = iterator.next();
                } catch (DirectoryIteratorException exception) {
                    complete = false;
                    break;
                }
                try {
                    if (!Files.isDirectory(save)) {
                        continue;
                    }
                    String saveName = save.getFileName().toString();
                    if (saveName.startsWith(".")) {
                        continue;
                    }
                    if (!looksLikeWorld(save)) {
                        continue;
                    }
                    seen.add(save);
                    SaveCache cache = this.caches.get(save);
                    if (cache == null) {
                        cache = new SaveCache();
                        this.caches.put(save, cache);
                    }

                    Path speedrunigt = save.resolve("speedrunigt");
                    Path logFile = speedrunigt.resolve("logs").resolve("igt_timer.log");
                    Path eventsFile = speedrunigt.resolve("events.log");
                    try {
                        updateLogCache(logFile, cache.log);
                        updateEventsCache(eventsFile, cache.events);
                    } catch (IOException | RuntimeException ignored) {
                        // The timer may be appending to the log or the save may be resetting.
                        // Keep the previous cached state; the next poll retries.
                    }

                    RunTimes times = null;
                    if (cache.events.creditsSeen) {
                        times = cache.log.firstResult;
                        if (times == null && cache.events.creditsTimesValid) {
                            times = new RunTimes(cache.events.creditsIgtMillis,
                                    cache.events.creditsRtaMillis);
                        }
                    }
                    if (times == null) {
                        saves.add(new SaveEntry(saveName, null, cache.events.cheatedBeforeCredits));
                        continue;
                    }

                    boolean cheated = cache.events.cheatedBeforeCredits;
                    long completedAt = cache.log.firstResultCompletedAtMillis;
                    if (completedAt <= 0L) {
                        completedAt = cache.log.lastModified;
                    }
                    if (completedAt <= 0L) {
                        completedAt = cache.events.lastModified;
                    }
                    RunRecord run = new RunRecord(saveName, times.igtMillis, times.rtaMillis, cheated,
                            completedAt);
                    saves.add(new SaveEntry(saveName, run));
                    runs.add(run);
                } catch (RuntimeException ignored) {
                    // A world directory can disappear or be unreadable while the player resets
                    // it. Skip only that save and keep the runs read so far.
                }
            }
        } catch (IOException | RuntimeException ignored) {
            complete = false;
        }

        if (complete) {
            for (Iterator<Path> cacheIterator = this.caches.keySet().iterator(); cacheIterator.hasNext(); ) {
                if (!seen.contains(cacheIterator.next())) {
                    cacheIterator.remove();
                }
            }
        }

        Collections.sort(saves, new Comparator<SaveEntry>() {
            @Override
            public int compare(SaveEntry first, SaveEntry second) {
                return first.getSaveName().compareToIgnoreCase(second.getSaveName());
            }
        });
        Collections.sort(runs, new Comparator<RunRecord>() {
            @Override
            public int compare(RunRecord first, RunRecord second) {
                return first.getSaveName().compareToIgnoreCase(second.getSaveName());
            }
        });
        return new ScanResult(saves.size(), runs, saves, complete);
    }

    private static boolean looksLikeWorld(Path save) {
        return Files.isRegularFile(save.resolve("level.dat"))
                || Files.isDirectory(save.resolve("speedrunigt"));
    }

    private static void updateLogCache(Path logFile, LogCache cache) throws IOException {
        if (!Files.isRegularFile(logFile)) {
            cache.clear();
            return;
        }
        long size = Files.size(logFile);
        long modified = Files.getLastModifiedTime(logFile).toMillis();

        LogCache next = cache.copy();
        if (!next.initialized || size < next.offset
                || (size == next.offset && modified != next.lastModified)) {
            // The log was truncated or replaced; start reading it from the beginning.
            next.clear();
            next.initialized = true;
        }
        if (size > next.offset) {
            byte[] appended = readFrom(logFile, next.offset, size - next.offset);
            appendLogText(next, new String(appended, StandardCharsets.UTF_8));
            next.offset = size;
        }
        next.lastModified = modified;
        cache.copyFrom(next);
    }

    private static void updateEventsCache(Path eventsFile, EventsCache cache) throws IOException {
        if (!Files.isRegularFile(eventsFile)) {
            cache.clear();
            return;
        }
        long size = Files.size(eventsFile);
        long modified = Files.getLastModifiedTime(eventsFile).toMillis();

        EventsCache next = cache.copy();
        if (!next.initialized || size < next.offset
                || (size == next.offset && modified != next.lastModified)) {
            next.clear();
            next.initialized = true;
        }
        if (size > next.offset) {
            byte[] appended = readFrom(eventsFile, next.offset, size - next.offset);
            appendEventsText(next, new String(appended, StandardCharsets.UTF_8));
            next.offset = size;
        }
        next.lastModified = modified;
        cache.copyFrom(next);
    }

    private static byte[] readFrom(Path file, long offset, long length) throws IOException {
        if (length <= 0L) {
            return new byte[0];
        }
        if (length > Integer.MAX_VALUE - 8) {
            throw new IOException("Log file is too large to read: " + file);
        }
        byte[] bytes = new byte[(int) length];
        try (RandomAccessFile randomAccessFile = new RandomAccessFile(file.toFile(), "r")) {
            randomAccessFile.seek(offset);
            randomAccessFile.readFully(bytes);
        }
        return bytes;
    }

    /**
     * Handles complete lines only. A trailing partial line is kept for the next poll so a
     * half-flushed result line is never parsed as a finished result. Only the first completed
     * result is kept, matching the "first rsg.credits" completion rule.
     */
    private static void appendLogText(LogCache cache, String text) {
        String combined = cache.pending + text;
        int start = 0;
        int newline;
        while ((newline = combined.indexOf('\n', start)) >= 0) {
            String line = combined.substring(start, newline);
            if (line.endsWith("\r")) {
                line = line.substring(0, line.length() - 1);
            }
            if (cache.firstResult == null) {
                RunTimes parsed = parseResultLine(line.trim());
                if (parsed != null) {
                    cache.firstResult = parsed;
                }
            } else if (cache.firstResultCompletedAtMillis <= 0L
                    && line.trim().startsWith("Run Date")) {
                long completedAt = parseRunDateMillis(line.trim());
                if (completedAt > 0L) {
                    cache.firstResultCompletedAtMillis = completedAt;
                }
            }
            start = newline + 1;
        }
        String remaining = combined.substring(start);
        if (remaining.length() > MAX_PENDING_CHARS) {
            remaining = remaining.substring(remaining.length() - MAX_PENDING_CHARS);
        }
        cache.pending = remaining;
    }

    private static void appendEventsText(EventsCache cache, String text) {
        String combined = cache.pending + text;
        int start = 0;
        int newline;
        while ((newline = combined.indexOf('\n', start)) >= 0) {
            String line = combined.substring(start, newline);
            if (line.endsWith("\r")) {
                line = line.substring(0, line.length() - 1);
            }
            parseEventLine(line.trim(), cache);
            start = newline + 1;
        }
        String remaining = combined.substring(start);
        if (remaining.length() > MAX_PENDING_CHARS) {
            remaining = remaining.substring(remaining.length() - MAX_PENDING_CHARS);
        }
        cache.pending = remaining;
    }

    private static void parseEventLine(String trimmed, EventsCache cache) {
        if (isEvent(trimmed, "common.enable_cheats")) {
            if (!cache.creditsSeen) {
                cache.cheatedBeforeCredits = true;
            }
            return;
        }
        if (isEvent(trimmed, "rsg.credits") && !cache.creditsSeen) {
            cache.creditsSeen = true;
            Matcher matcher = CREDITS_VALUES_PATTERN.matcher(trimmed);
            if (matcher.matches()) {
                try {
                    long rta = Long.parseLong(matcher.group(1));
                    long igt = Long.parseLong(matcher.group(2));
                    if (rta > 0L && igt > 0L) {
                        cache.creditsRtaMillis = rta;
                        cache.creditsIgtMillis = igt;
                        cache.creditsTimesValid = true;
                    }
                } catch (NumberFormatException ignored) {
                    // Fall back to the Result line when the event values are unusable.
                }
            }
        }
    }

    private static boolean isEvent(String line, String eventName) {
        return line.equals(eventName) || line.startsWith(eventName + " ");
    }

    private static long parseRunDateMillis(String line) {
        Matcher matcher = RUN_DATE_PATTERN.matcher(line);
        if (!matcher.matches()) {
            return 0L;
        }
        try {
            return LocalDateTime.parse(matcher.group(1), RUN_DATE_FORMAT)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (RuntimeException ignored) {
            return 0L;
        }
    }

    /**
     * Parses a Result line such as
     * {@code Result > IGT: 31:57.779, RTA: 33:38.810, ...}. The RTA value is optional and is
     * treated as IGT when missing. Non-positive or unparseable times are ignored.
     */
    private static RunTimes parseResultLine(String line) {
        Matcher resultMatcher = RESULT_LINE_PATTERN.matcher(line);
        if (!resultMatcher.matches()) {
            return null;
        }
        String payload = resultMatcher.group(1);
        Matcher igtMatcher = IGT_PATTERN.matcher(payload);
        Matcher rtaMatcher = RTA_PATTERN.matcher(payload);
        String igtText = igtMatcher.find() ? igtMatcher.group(1) : null;
        String rtaText = rtaMatcher.find() ? rtaMatcher.group(1) : null;
        if (igtText == null && rtaText == null) {
            return null;
        }
        try {
            long igtMillis = parseTimeMillis(igtText != null ? igtText : rtaText);
            long rtaMillis = parseTimeMillis(rtaText != null ? rtaText : igtText);
            if (igtMillis <= 0L || rtaMillis <= 0L) {
                return null;
            }
            return new RunTimes(igtMillis, rtaMillis);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    static long parseTimeMillis(String formatted) {
        String[] parts = formatted.split(":");
        int last = parts.length - 1;
        long millis = parseSecondsAndMillis(parts[last]);
        long multiplier = 60_000L;
        for (int i = last - 1; i >= 0; i--) {
            millis += Long.parseLong(parts[i]) * multiplier;
            multiplier *= 60L;
        }
        return millis;
    }

    private static long parseSecondsAndMillis(String secondsText) {
        int dot = secondsText.indexOf('.');
        if (dot < 0) {
            return Long.parseLong(secondsText) * 1000L;
        }
        long seconds = Long.parseLong(secondsText.substring(0, dot));
        String fraction = secondsText.substring(dot + 1);
        if (fraction.length() > 3) {
            fraction = fraction.substring(0, 3);
        }
        while (fraction.length() < 3) {
            fraction = fraction + "0";
        }
        return seconds * 1000L + Long.parseLong(fraction);
    }

    private static final class RunTimes {
        final long igtMillis;
        final long rtaMillis;

        RunTimes(long igtMillis, long rtaMillis) {
            this.igtMillis = igtMillis;
            this.rtaMillis = rtaMillis;
        }
    }

    private static final class SaveCache {
        final LogCache log = new LogCache();
        final EventsCache events = new EventsCache();
    }

    private static final class LogCache {
        boolean initialized;
        long offset;
        long lastModified;
        String pending = "";
        RunTimes firstResult;
        long firstResultCompletedAtMillis;

        LogCache copy() {
            LogCache copy = new LogCache();
            copy.initialized = this.initialized;
            copy.offset = this.offset;
            copy.lastModified = this.lastModified;
            copy.pending = this.pending;
            copy.firstResult = this.firstResult;
            copy.firstResultCompletedAtMillis = this.firstResultCompletedAtMillis;
            return copy;
        }

        void copyFrom(LogCache other) {
            this.initialized = other.initialized;
            this.offset = other.offset;
            this.lastModified = other.lastModified;
            this.pending = other.pending;
            this.firstResult = other.firstResult;
            this.firstResultCompletedAtMillis = other.firstResultCompletedAtMillis;
        }

        void clear() {
            this.initialized = false;
            this.offset = 0L;
            this.lastModified = 0L;
            this.pending = "";
            this.firstResult = null;
            this.firstResultCompletedAtMillis = 0L;
        }
    }

    private static final class EventsCache {
        boolean initialized;
        long offset;
        long lastModified;
        String pending = "";
        boolean creditsSeen;
        boolean cheatedBeforeCredits;
        boolean creditsTimesValid;
        long creditsRtaMillis;
        long creditsIgtMillis;

        EventsCache copy() {
            EventsCache copy = new EventsCache();
            copy.initialized = this.initialized;
            copy.offset = this.offset;
            copy.lastModified = this.lastModified;
            copy.pending = this.pending;
            copy.creditsSeen = this.creditsSeen;
            copy.cheatedBeforeCredits = this.cheatedBeforeCredits;
            copy.creditsTimesValid = this.creditsTimesValid;
            copy.creditsRtaMillis = this.creditsRtaMillis;
            copy.creditsIgtMillis = this.creditsIgtMillis;
            return copy;
        }

        void copyFrom(EventsCache other) {
            this.initialized = other.initialized;
            this.offset = other.offset;
            this.lastModified = other.lastModified;
            this.pending = other.pending;
            this.creditsSeen = other.creditsSeen;
            this.cheatedBeforeCredits = other.cheatedBeforeCredits;
            this.creditsTimesValid = other.creditsTimesValid;
            this.creditsRtaMillis = other.creditsRtaMillis;
            this.creditsIgtMillis = other.creditsIgtMillis;
        }

        void clear() {
            this.initialized = false;
            this.offset = 0L;
            this.lastModified = 0L;
            this.pending = "";
            this.creditsSeen = false;
            this.cheatedBeforeCredits = false;
            this.creditsTimesValid = false;
            this.creditsRtaMillis = 0L;
            this.creditsIgtMillis = 0L;
        }
    }
}
