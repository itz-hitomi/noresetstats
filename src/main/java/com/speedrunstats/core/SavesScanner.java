package com.speedrunstats.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads completed runs from the instance's saves directory.
 *
 * <p>SpeedRunIGT writes a "Result &gt; IGT: ..., RTA: ..." line into
 * {@code <save>/speedrunigt/logs/igt_timer.log} when a run completes. This class deliberately
 * reads only plain-text files and never opens or modifies a world.</p>
 */
public final class SavesScanner {
    private static final Pattern RESULT_PATTERN = Pattern.compile(
            "^Result > IGT:\\s*([0-9]+(?::[0-9]+)*(?:\\.[0-9]+)?),\\s*RTA:\\s*([0-9]+(?::[0-9]+)*(?:\\.[0-9]+)?).*$");
    private static final Pattern CHEATS_EVENT_PATTERN = Pattern.compile(
            "^common\\.enable_cheats\\s+([0-9]+)\\s+([0-9]+).*$");

    private SavesScanner() {
    }

    public static final class ScanResult {
        public final int totalSaves;
        public final List<RunRecord> runs;
        public final List<SaveEntry> saves;

        ScanResult(int totalSaves, List<RunRecord> runs, List<SaveEntry> saves) {
            this.totalSaves = totalSaves;
            this.runs = runs;
            this.saves = saves;
        }
    }

    public static ScanResult scan(Path savesDirectory, boolean excludeCheatedRuns) {
        List<RunRecord> runs = new ArrayList<RunRecord>();
        List<SaveEntry> saves = new ArrayList<SaveEntry>();
        if (savesDirectory == null || !Files.isDirectory(savesDirectory)) {
            return new ScanResult(0, runs, saves);
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(savesDirectory)) {
            for (Path save : stream) {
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
                Path logFile = save.resolve("speedrunigt").resolve("logs").resolve("igt_timer.log");
                RunTimes times = readLatestResult(logFile);
                if (times == null) {
                    saves.add(new SaveEntry(saveName, null));
                    continue;
                }

                boolean cheated = wasCheatedBeforeCompletion(
                        save.resolve("speedrunigt").resolve("events.log"), times);
                RunRecord run = new RunRecord(saveName, times.igtMillis, times.rtaMillis, cheated);
                saves.add(new SaveEntry(saveName, run));
                if (excludeCheatedRuns && cheated) {
                    continue;
                }
                runs.add(run);
            }
        } catch (IOException | RuntimeException ignored) {
            // A world directory can disappear while the player resets it. Keep the runs read so far.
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
        return new ScanResult(saves.size(), runs, saves);
    }

    private static boolean looksLikeWorld(Path save) {
        return Files.isRegularFile(save.resolve("level.dat"))
                || Files.isDirectory(save.resolve("speedrunigt"));
    }

    private static RunTimes readLatestResult(Path logFile) {
        if (!Files.isRegularFile(logFile)) {
            return null;
        }
        RunTimes latest = null;
        try {
            for (String line : Files.readAllLines(logFile, StandardCharsets.UTF_8)) {
                Matcher matcher = RESULT_PATTERN.matcher(line.trim());
                if (matcher.matches()) {
                    latest = new RunTimes(parseTimeMillis(matcher.group(1)), parseTimeMillis(matcher.group(2)));
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // The timer may be appending to the log; the next poll retries.
            return null;
        }
        return latest;
    }

    /**
     * A save can have cheats enabled after the dragon dies (for example while exploring the
     * post-game). Only an enable_cheats event that happened before the recorded completion
     * taints the run. Event lines store RTA first and IGT second.
     */
    private static boolean wasCheatedBeforeCompletion(Path eventsFile, RunTimes times) {
        if (!Files.isRegularFile(eventsFile)) {
            return false;
        }
        try {
            for (String line : Files.readAllLines(eventsFile, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (!trimmed.startsWith("common.enable_cheats")) {
                    continue;
                }
                Matcher matcher = CHEATS_EVENT_PATTERN.matcher(trimmed);
                if (!matcher.matches()) {
                    // Unknown legacy format: be conservative.
                    return true;
                }
                long eventRta = Long.parseLong(matcher.group(1));
                long eventIgt = Long.parseLong(matcher.group(2));
                if (eventRta < times.rtaMillis || eventIgt < times.igtMillis) {
                    return true;
                }
            }
        } catch (IOException | RuntimeException ignored) {
            return false;
        }
        return false;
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
}
