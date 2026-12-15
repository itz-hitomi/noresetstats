package com.speedrunstats.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Self-contained checks for the core scanner, statistics and exporter.
 *
 * <p>The test builds a synthetic six-world fixture in a temporary directory, so it does not
 * depend on any real Minecraft saves or local machine paths.</p>
 */
public final class StatsSelfTest {
    private static final String[] WORLD_NAMES = {
            "Test World 1", "Test World 2", "Test World 3", "Test World 4", "Test World 5", "Test World 6"
    };
    private static final long[] IGT_MILLIS = {
            600_000L, 900_000L, 1_200_000L, 1_500_000L, 1_800_000L
    };
    private static final long[] RTA_MILLIS = {
            660_000L, 960_000L, 1_260_000L, 1_560_000L, 1_860_000L
    };

    private StatsSelfTest() {
    }

    public static void main(String[] args) throws Exception {
        Path saves = Files.createTempDirectory("noresetstats-saves-fixture");
        try {
            createFixture(saves);
            SavesScanner.ScanResult scan = SavesScanner.scan(saves);
            StatsSnapshot stats = StatsCalculator.compute(scan.runs, scan.totalSaves, false, Language.ENGLISH);
            StatsSnapshot chineseStats = StatsCalculator.compute(scan.runs, scan.totalSaves, false, Language.CHINESE);

            check(scan.totalSaves == 6, "expected 6 save folders, got " + scan.totalSaves);
            check(scan.saves.size() == 6, "expected 6 save entries, got " + scan.saves.size());
            int completedSaves = 0;
            boolean foundIncomplete = false;
            for (SaveEntry entry : scan.saves) {
                if (entry.isCompleted()) {
                    completedSaves++;
                }
                if ("Test World 6".equals(entry.getSaveName())) {
                    foundIncomplete = !entry.isCompleted();
                }
            }
            check(completedSaves == 5, "expected 5 completed entries, got " + completedSaves);
            check(foundIncomplete, "Test World 6 should be listed as incomplete");
            check(scan.runs.size() == 5, "expected 5 runs, got " + scan.runs.size());

            boolean firstWorldCheated = false;
            boolean secondWorldCheated = false;
            for (RunRecord run : scan.runs) {
                if ("Test World 1".equals(run.getSaveName())) {
                    firstWorldCheated = run.isCheated();
                }
                if ("Test World 2".equals(run.getSaveName())) {
                    secondWorldCheated = run.isCheated();
                }
            }
            check(!firstWorldCheated, "Test World 1 only enabled cheats after completion");
            check(secondWorldCheated, "Test World 2 enabled cheats before completion");

            // Cheated runs are always excluded from the statistics and the denominator.
            check(stats.completedRuns == 4, "expected 4 included runs, got " + stats.completedRuns);
            check(stats.completedSaves == 5, "expected 5 completed saves, got " + stats.completedSaves);
            check(stats.excludedRuns == 1, "expected 1 excluded run, got " + stats.excludedRuns);
            check("4 / 5".equals(stats.countText()), "count text: " + stats.countText());
            checkClose(stats.meanMillis, 1_275_000.0D, 0.001D, "mean");
            checkClose(stats.medianMillis, 1_350_000.0D, 0.001D, "median");
            checkClose(stats.populationVarianceMillisSquared, 196_875_000_000.0D, 0.01D,
                    "population variance");
            checkClose(stats.populationStdDevMillis, Math.sqrt(196_875_000_000.0D), 0.01D,
                    "population stddev");
            check(stats.fastestMillis == 600_000L, "fastest should be 10:00.000, got " + stats.fastestMillis);
            check(stats.slowestMillis == 1_800_000L, "slowest should be 30:00.000, got " + stats.slowestMillis);
            check("Test World 1".equals(stats.fastestSave), "wrong fastest save: " + stats.fastestSave);
            check("Test World 5".equals(stats.slowestSave), "wrong slowest save: " + stats.slowestSave);

            check(stats.compactRows.size() == 3, "compact rows");
            check(stats.detailedRows.size() == 5, "detailed rows");
            check("Stats (IGT)".equals(stats.header()), "English header");
            check("速通统计 (IGT)".equals(chineseStats.header()), "Chinese header");
            check("Completed".equals(Language.ENGLISH.cleared()), "English completed label");
            check("通关".equals(Language.CHINESE.cleared()), "Chinese completed label");
            check("21:15.000".equals(stats.compactRows.get(0).leftValue), "mean row");
            check("22:30.000".equals(stats.compactRows.get(0).rightValue), "median row");
            check("07:23.706".equals(stats.compactRows.get(1).leftValue), "stddev row");
            check("196875.00 s²".equals(stats.compactRows.get(1).rightValue), "variance row");
            check("10:00.000".equals(stats.compactRows.get(2).leftValue), "fastest row");
            check("30:00.000".equals(stats.compactRows.get(2).rightValue), "slowest row");
            check("Test World 1".equals(stats.detailedRows.get(3).leftValue), "fastest name row");
            check("Test World 5".equals(stats.detailedRows.get(4).leftValue), "slowest name row");
            check("Fastest Save".equals(stats.detailedRows.get(3).leftLabel), "English fastest save label");
            check("最快存档".equals(chineseStats.detailedRows.get(3).leftLabel), "Chinese fastest save label");

            check(stats.hudRows.size() == 2, "hud rows");
            check("Avg".equals(stats.hudRows.get(0).cells.get(0).label), "hud mean label");
            check("21:15.000".equals(stats.hudRows.get(0).cells.get(0).value), "hud mean value");
            check("Mdn".equals(stats.hudRows.get(0).cells.get(1).label), "hud median label");
            check("22:30.000".equals(stats.hudRows.get(0).cells.get(1).value), "hud median value");
            check(stats.hudRows.get(0).cells.size() == 2, "hud row 0 has two cells");
            check("SD".equals(stats.hudRows.get(1).cells.get(0).label), "hud stddev label");
            check("07:23.706".equals(stats.hudRows.get(1).cells.get(0).value), "hud stddev value");
            check("PB".equals(stats.hudRows.get(1).cells.get(1).label), "hud PB label");
            check("10:00.000".equals(stats.hudRows.get(1).cells.get(1).value), "hud fastest value");
            check(stats.hudRows.get(1).cells.size() == 2, "hud row 1 has two cells");
            check("平均".equals(chineseStats.hudRows.get(0).cells.get(0).label), "Chinese hud mean label");
            check("最快".equals(chineseStats.hudRows.get(1).cells.get(1).label), "Chinese hud PB label");

            StatsSnapshot empty = StatsCalculator.compute(Collections.<RunRecord>emptyList(), 3, false,
                    Language.ENGLISH);
            check(empty.completedRuns == 0, "empty count");
            check("0 / 3".equals(empty.countText()), "empty count text: " + empty.countText());
            check(empty.compactRows.get(0).leftValue.equals("--:--.---"), "empty mean row");
            check(SavesScanner.parseTimeMillis("1:08:40.069") == 4_120_069L, "parse long time");
            check(SavesScanner.parseTimeMillis("1:50.896") == 110_896L, "parse short time");

            testExport(saves);
            testIncrementalScan();
            testCsvFormulaInjection();
        } finally {
            deleteRecursively(saves);
        }

        System.out.println("SELF TEST PASSED");
    }

    private static void createFixture(Path saves) throws IOException {
        for (int i = 0; i < 5; i++) {
            Path world = saves.resolve(WORLD_NAMES[i]);
            Path speedrunigt = world.resolve("speedrunigt");
            Path log = speedrunigt.resolve("logs").resolve("igt_timer.log");
            Files.createDirectories(log.getParent());
            String resultLine = "Result > IGT: " + DurationFormat.formatDuration(IGT_MILLIS[i])
                    + ", RTA: " + DurationFormat.formatDuration(RTA_MILLIS[i]);
            Files.write(log, Collections.singletonList(resultLine), StandardCharsets.UTF_8);

            Path events = speedrunigt.resolve("events.log");
            String creditsLine = "rsg.credits " + RTA_MILLIS[i] + " " + IGT_MILLIS[i];
            if (i == 0) {
                // Cheats enabled after the credits event must not taint the run.
                Files.write(events, Arrays.asList(creditsLine, "common.enable_cheats 700000 700000"),
                        StandardCharsets.UTF_8);
            } else if (i == 1) {
                // Cheats enabled before the credits event taint the run.
                Files.write(events, Arrays.asList("common.enable_cheats 840000 780000", creditsLine),
                        StandardCharsets.UTF_8);
            } else {
                Files.write(events, Collections.singletonList(creditsLine), StandardCharsets.UTF_8);
            }
        }
        Files.createDirectories(saves.resolve(WORLD_NAMES[5]).resolve("speedrunigt"));
    }

    private static void testExport(Path saves) throws Exception {
        Path exportRoot = Files.createTempDirectory("noresetstats-export-test");
        Path rtaRoot = Files.createTempDirectory("noresetstats-export-rta-test");
        Path chineseRoot = Files.createTempDirectory("noresetstats-export-chinese-test");
        try {
            StatsExporter.ExportResult exported = StatsExporter.export(exportRoot, saves, false,
                    Language.ENGLISH);
            check(exported.directory.startsWith(exportRoot), "export directory should be under the root");
            check(exported.completedSaves == 5, "export completed saves: " + exported.completedSaves);
            check(exported.includedRuns == 4, "export included runs: " + exported.includedRuns);
            check(Files.isRegularFile(exported.summaryFile), "summary.txt missing");
            check(Files.isRegularFile(exported.csvFile), "saves.csv missing");
            check(Files.isRegularFile(exported.jsonFile), "data.json missing");

            String summary = read(exported.summaryFile);
            check(summary.startsWith("\uFEFF"), "summary.txt should have UTF-8 BOM");
            check(summary.contains("Total saves: 6"), "summary total saves");
            check(summary.contains("Completed saves: 5"), "summary completed saves");
            check(summary.contains("Included in current stats: 4"), "summary included runs");
            check(summary.contains("Exclude cheated runs: Yes"), "summary exclusion setting");
            check(summary.contains("Average time: 21:15.000"), "summary mean");
            check(summary.contains("Median time: 22:30.000"), "summary median");
            check(summary.contains("Standard deviation (population): 07:23.706"), "summary stddev");
            check(summary.contains("Variance (population): 196875.00 s²"), "summary variance");
            check(summary.contains("Fastest run: 10:00.000 (Test World 1)"), "summary fastest");
            check(summary.contains("Slowest run: 30:00.000 (Test World 5)"), "summary slowest");

            String csv = read(exported.csvFile);
            check(csv.startsWith("\uFEFFSave,Completed,IGT,IGT (ms),RTA,RTA (ms),Cheated Before Completion,"
                    + "Included in Current Stats\r\n"), "csv should start with BOM and English header");
            check(csv.contains("\r\n"), "csv should use CRLF");
            check(csv.contains("Test World 6,No,,,,,,No\r\n"), "csv incomplete row");
            check(csv.contains("Test World 2,Yes,15:00.000,900000,16:00.000,960000,Yes,No\r\n"),
                    "csv cheated row should be excluded");
            check(csv.contains("Test World 1,Yes,10:00.000,600000,11:00.000,660000,No,Yes\r\n"),
                    "csv post-completion cheats row");

            String json = read(exported.jsonFile);
            check(!json.startsWith("\uFEFF"), "json should not have BOM");
            check(json.contains("\"totalSaves\": 6"), "json total saves");
            check(json.contains("\"completedSaves\": 5"), "json completed saves");
            check(json.contains("\"includedRuns\": 4"), "json included runs");
            check(json.contains("\"mean\": \"21:15.000\""), "json mean");
            check(json.contains("\"fastestSave\": \"Test World 1\""), "json fastest save");
            check(json.contains("\"slowestSave\": \"Test World 5\""), "json slowest save");
            check(json.trim().endsWith("}"), "json should be an object");
            check(!json.contains("NaN") && !json.contains("Infinity"), "json should not contain non-finite numbers");

            StatsExporter.ExportResult rta = StatsExporter.export(rtaRoot, saves, true, Language.ENGLISH);
            check(rta.completedSaves == 5, "RTA export completed saves");
            check(rta.includedRuns == 4, "RTA export included runs");
            String rtaSummary = read(rta.summaryFile);
            check(rtaSummary.contains("Time mode: RTA"), "RTA summary mode");
            check(rtaSummary.contains("Average time: 22:15.000"), "RTA summary mean");
            String rtaJson = read(rta.jsonFile);
            check(rtaJson.contains("\"timeMode\": \"RTA\""), "RTA json mode");

            StatsExporter.ExportResult chinese = StatsExporter.export(chineseRoot, saves, false,
                    Language.CHINESE);
            String chineseSummary = read(chinese.summaryFile);
            check(chineseSummary.contains("存档总数: 6"), "Chinese summary total saves");
            check(chineseSummary.contains("平均用时: 21:15.000"), "Chinese summary mean");
            String chineseCsv = read(chinese.csvFile);
            check(chineseCsv.startsWith("\uFEFF存档名,"), "Chinese csv header");
            check(chineseCsv.contains("Test World 6,否,,,,,,否\r\n"), "Chinese csv incomplete row");
        } finally {
            deleteRecursively(exportRoot);
            deleteRecursively(rtaRoot);
            deleteRecursively(chineseRoot);
        }
    }

    private static void testIncrementalScan() throws Exception {
        Path saves = Files.createTempDirectory("noresetstats-incremental-fixture");
        try {
            Path speedrunigt = saves.resolve("Incremental World").resolve("speedrunigt");
            Path log = speedrunigt.resolve("logs").resolve("igt_timer.log");
            Path events = speedrunigt.resolve("events.log");
            Files.createDirectories(log.getParent());
            Files.write(events, Collections.singletonList("rsg.credits 710000 610000"),
                    StandardCharsets.UTF_8);
            Files.write(log, Collections.singletonList("Result > IGT: 10:00.000, RTA: 11:00.000"),
                    StandardCharsets.UTF_8);

            SavesScanner scanner = new SavesScanner();
            SavesScanner.ScanResult first = scanner.scanCached(saves);
            check(first.complete, "first cached scan should be complete");
            RunRecord run = findRun(first, "Incremental World");
            check(run != null, "completed world missing from scan");
            check(run.getIgtMillis() == 600_000L, "Result line should take precedence over credits fallback");
            check(run.getRtaMillis() == 660_000L, "first cached scan RTA");
            check(!run.isCheated(), "no cheat events yet");

            // A half-written line must not be parsed as a finished result.
            appendBytes(log, "Result > IGT: 20:00.000");
            SavesScanner.ScanResult partial = scanner.scanCached(saves);
            run = findRun(partial, "Incremental World");
            check(run.getIgtMillis() == 600_000L, "partial line ignored");

            // Once the first completed result exists, later results are ignored.
            appendBytes(log, ", RTA: 21:00.000\n");
            SavesScanner.ScanResult second = scanner.scanCached(saves);
            run = findRun(second, "Incremental World");
            check(run.getIgtMillis() == 600_000L, "first result must be kept");

            // Cheats enabled after the first credits event do not taint the run.
            appendBytes(events, "common.enable_cheats 720000 620000\n");
            SavesScanner.ScanResult afterCredits = scanner.scanCached(saves);
            run = findRun(afterCredits, "Incremental World");
            check(!run.isCheated(), "post-credits cheats must not taint the run");

            // Replacing the log with a smaller one restarts its cache.
            Files.write(log, Collections.singletonList("Result > IGT: 30:00.000, RTA: 31:00.000"),
                    StandardCharsets.UTF_8);
            SavesScanner.ScanResult rewritten = scanner.scanCached(saves);
            run = findRun(rewritten, "Incremental World");
            check(run.getIgtMillis() == 1_800_000L, "replaced log should be reread");
            check(run.getRtaMillis() == 1_860_000L, "replaced log RTA should be reread");

            // Cheats enabled at world creation: before credits, no Result line (credits fallback).
            Path cheatWorld = saves.resolve("Cheat World").resolve("speedrunigt");
            Files.createDirectories(cheatWorld.resolve("logs"));
            Files.write(cheatWorld.resolve("events.log"), Arrays.asList(
                    "common.enable_cheats 0 0",
                    "rsg.credits 72937 72809"), StandardCharsets.UTF_8);

            // A Result line without rsg.credits means the save is not completed.
            Path resultOnly = saves.resolve("Result Only").resolve("speedrunigt");
            Files.createDirectories(resultOnly.resolve("logs"));
            Files.write(resultOnly.resolve("logs").resolve("igt_timer.log"),
                    Collections.singletonList("Result > IGT: 12:00.000, RTA: 13:00.000"),
                    StandardCharsets.UTF_8);

            // With multiple credits events only the first one counts; cheats enabled after the
            // first credits are ignored.
            Path multi = saves.resolve("Multiple Credits").resolve("speedrunigt");
            Files.createDirectories(multi.resolve("logs"));
            Files.write(multi.resolve("events.log"), Arrays.asList(
                    "rsg.credits 1100000 1000000",
                    "common.enable_cheats 1200000 1050000",
                    "rsg.credits 1300000 1200000"), StandardCharsets.UTF_8);

            SavesScanner.ScanResult all = scanner.scanCached(saves);
            check(all.complete, "combined scan should be complete");
            check(all.totalSaves == 4, "combined total saves: " + all.totalSaves);
            check(all.runs.size() == 3, "combined completed runs: " + all.runs.size());
            check(findRun(all, "Result Only") == null, "Result without credits is not completed");

            RunRecord cheatRun = findRun(all, "Cheat World");
            check(cheatRun != null, "Cheat World missing");
            check(cheatRun.isCheated(), "enable_cheats before credits should taint the run");
            check(cheatRun.getIgtMillis() == 72_809L, "credits fallback IGT");
            check(cheatRun.getRtaMillis() == 72_937L, "credits fallback RTA");

            RunRecord multiRun = findRun(all, "Multiple Credits");
            check(multiRun != null, "Multiple Credits missing");
            check(multiRun.getIgtMillis() == 1_000_000L, "first credits event should be used");
            check(multiRun.getRtaMillis() == 1_100_000L, "first credits event RTA");
            check(!multiRun.isCheated(), "cheats after the first credits event must not taint the run");
        } finally {
            deleteRecursively(saves);
        }
    }

    private static void testCsvFormulaInjection() throws Exception {
        Path saves = Files.createTempDirectory("noresetstats-csv-fixture");
        Path exportRoot = Files.createTempDirectory("noresetstats-csv-export");
        try {
            Path speedrunigt = saves.resolve("=SUM(A1)").resolve("speedrunigt");
            Path log = speedrunigt.resolve("logs").resolve("igt_timer.log");
            Files.createDirectories(log.getParent());
            Files.write(log, Collections.singletonList("Result > IGT: 10:00.000, RTA: 10:00.000"),
                    StandardCharsets.UTF_8);
            Files.write(speedrunigt.resolve("events.log"),
                    Collections.singletonList("rsg.credits 600000 600000"), StandardCharsets.UTF_8);
            StatsExporter.ExportResult exported = StatsExporter.export(exportRoot, saves, false,
                    Language.ENGLISH);
            check(exported.completedSaves == 1, "CSV fixture completed count");
            check(exported.includedRuns == 1, "CSV fixture included count");
            String csv = read(exported.csvFile);
            check(csv.contains("'=SUM(A1),Yes,"), "CSV formula-leading save name should be neutralized");
        } finally {
            deleteRecursively(saves);
            deleteRecursively(exportRoot);
        }
    }

    private static RunRecord findRun(SavesScanner.ScanResult scan, String saveName) {
        for (RunRecord run : scan.runs) {
            if (saveName.equals(run.getSaveName())) {
                return run;
            }
        }
        return null;
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static void appendBytes(Path file, String text) throws IOException {
        Files.write(file, text.getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static void deleteRecursively(Path path) {
        if (path == null || !Files.exists(path)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(path)) {
            stream.sorted(Comparator.reverseOrder()).forEach(file -> {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void checkClose(double actual, double expected, double tolerance, String label) {
        if (Math.abs(actual - expected) > tolerance) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
