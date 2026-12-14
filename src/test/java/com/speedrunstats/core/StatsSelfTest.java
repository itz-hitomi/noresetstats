package com.speedrunstats.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Dependency-free check against a deterministic 27-world fixture built from the real saves
 * directory. Extra worlds created later in the live instance do not affect the test.
 *
 * <p>Run after compiling the core package:
 * {@code java -cp build/test-classes com.speedrunstats.core.StatsSelfTest "D:\...\saves"}</p>
 */
public final class StatsSelfTest {
    private static final Path DEFAULT_SAVES = Paths.get(
            "D:\\mmc-develop-win32\\MultiMC\\instances\\nore\\.minecraft\\saves");

    private StatsSelfTest() {
    }

    public static void main(String[] args) throws Exception {
        Path sourceSaves = args.length == 0 ? DEFAULT_SAVES : Paths.get(args[0]);
        Path saves = Files.createTempDirectory("speedrunstats-saves-fixture");
        createFixture(sourceSaves, saves);
        SavesScanner.ScanResult scan = SavesScanner.scan(saves, false);
        StatsSnapshot stats = StatsCalculator.compute(scan.runs, scan.totalSaves, false);

        check(scan.totalSaves == 27, "expected 27 save folders, got " + scan.totalSaves);
        check(scan.saves.size() == 27, "expected 27 save entries, got " + scan.saves.size());
        int completedSaves = 0;
        boolean foundIncomplete = false;
        for (SaveEntry entry : scan.saves) {
            if (entry.isCompleted()) {
                completedSaves++;
            }
            if ("New World (10)".equals(entry.getSaveName())) {
                foundIncomplete = !entry.isCompleted();
            }
        }
        check(completedSaves == 26, "expected 26 completed entries, got " + completedSaves);
        check(foundIncomplete, "New World (10) should be listed as incomplete");
        check(stats.completedRuns == 26, "expected 26 completed runs, got " + stats.completedRuns);
        checkClose(stats.meanMillis, 2_138_860.384615D, 0.001D, "mean");
        checkClose(stats.medianMillis, 1_910_015.0D, 0.001D, "median");
        checkClose(stats.populationStdDevMillis, 690_833.614663D, 0.001D, "population stddev");
        checkClose(stats.populationVarianceMillisSquared, 477_251_083_148.16D, 0.01D, "population variance");
        check(stats.fastestMillis == 1_329_630L, "fastest should be 22:09.630, got " + stats.fastestMillis);
        check(stats.slowestMillis == 4_120_069L, "slowest should be 1:08:40.069, got " + stats.slowestMillis);
        check("Random Speedrun #5175".equals(stats.fastestSave), "wrong fastest save: " + stats.fastestSave);
        check("New World (2)".equals(stats.slowestSave), "wrong slowest save: " + stats.slowestSave);

        check(stats.compactRows.size() == 4, "compact rows");
        check(stats.detailedRows.size() == 6, "detailed rows");
        check("速通统计 (IGT)".equals(stats.header()), "header");
        check("26 / 27".equals(stats.compactRows.get(0).leftValue), "completed count row");
        check("35:38.860".equals(stats.compactRows.get(1).leftValue), "mean row");
        check("31:50.015".equals(stats.compactRows.get(1).rightValue), "median row");
        check("11:30.834".equals(stats.compactRows.get(2).leftValue), "stddev row");
        check("477251.08 s²".equals(stats.compactRows.get(2).rightValue), "variance row");
        check("22:09.630".equals(stats.compactRows.get(3).leftValue), "fastest row");
        check("1:08:40.069".equals(stats.compactRows.get(3).rightValue), "slowest row");
        check("Random Speedrun #5175".equals(stats.detailedRows.get(4).leftValue), "fastest name row");
        check("New World (2)".equals(stats.detailedRows.get(5).leftValue), "slowest name row");

        check(stats.hudRows.size() == 2, "hud rows");
        check("Avg".equals(stats.hudRows.get(0).cells.get(0).label), "hud mean label");
        check("35:38.860".equals(stats.hudRows.get(0).cells.get(0).value), "hud mean value");
        check("Mdn".equals(stats.hudRows.get(0).cells.get(1).label), "hud median label");
        check("31:50.015".equals(stats.hudRows.get(0).cells.get(1).value), "hud median value");
        check(stats.hudRows.get(0).cells.size() == 2, "hud row 0 has two cells");
        check("SD".equals(stats.hudRows.get(1).cells.get(0).label), "hud stddev label");
        check("11:30.834".equals(stats.hudRows.get(1).cells.get(0).value), "hud stddev value");
        check("PB".equals(stats.hudRows.get(1).cells.get(1).label), "hud PB label");
        check("22:09.630".equals(stats.hudRows.get(1).cells.get(1).value), "hud fastest value");
        check(stats.hudRows.get(1).cells.size() == 2, "hud row 1 has two cells");

        SavesScanner.ScanResult noCheats = SavesScanner.scan(saves, true);
        check(noCheats.totalSaves == 27, "cheat-filtered total");
        check(noCheats.runs.size() == 25, "expected 25 runs after excluding cheated saves, got " + noCheats.runs.size());
        boolean foundCheated = false;
        boolean foundPostGameCheats = false;
        for (RunRecord run : scan.runs) {
            if ("New World (9)".equals(run.getSaveName())) {
                foundCheated = run.isCheated();
            }
            if ("New World (18)".equals(run.getSaveName())) {
                foundPostGameCheats = run.isCheated();
            }
        }
        check(foundCheated, "New World (9) was cheated during the run");
        check(!foundPostGameCheats, "New World (18) only enabled cheats after completion");
        StatsSnapshot empty = StatsCalculator.compute(java.util.Collections.<RunRecord>emptyList(), 3, false);
        check(empty.completedRuns == 0, "empty count");
        check(empty.compactRows.get(0).leftValue.equals("0 / 3"), "empty count row");
        check(empty.compactRows.get(1).leftValue.equals("--:--.---"), "empty mean row");
        check(SavesScanner.parseTimeMillis("1:08:40.069") == 4_120_069L, "parse long time");
        check(SavesScanner.parseTimeMillis("1:50.896") == 110_896L, "parse short time");

        testExport(saves);
        deleteRecursively(saves);

        System.out.println("SELF TEST PASSED");
        System.out.println("saves=" + stats.totalSaves + " completed=" + stats.completedRuns);
        System.out.println("mean=" + DurationFormat.formatDuration(Math.round(stats.meanMillis))
                + " median=" + DurationFormat.formatDuration(Math.round(stats.medianMillis))
                + " stddev=" + DurationFormat.formatDuration(Math.round(stats.populationStdDevMillis)));
        System.out.println("variance=" + DurationFormat.formatVarianceSecondsSquared(stats.populationVarianceMillisSquared));
        System.out.println("fastest=" + DurationFormat.formatDuration(stats.fastestMillis) + " (" + stats.fastestSave + ")");
        System.out.println("slowest=" + DurationFormat.formatDuration(stats.slowestMillis) + " (" + stats.slowestSave + ")");
    }

    private static void createFixture(Path sourceSaves, Path fixtureSaves) throws IOException {
        List<String> names = new ArrayList<String>();
        names.add("New World");
        for (int i = 1; i <= 24; i++) {
            names.add("New World (" + i + ")");
        }
        names.add("Random Speedrun #5174");
        names.add("Random Speedrun #5175");

        for (String name : names) {
            Path destination = fixtureSaves.resolve(name);
            Path source = sourceSaves.resolve(name);
            Files.createDirectories(destination.resolve("speedrunigt").resolve("logs"));
            copyIfExists(source.resolve("speedrunigt").resolve("logs").resolve("igt_timer.log"),
                    destination.resolve("speedrunigt").resolve("logs").resolve("igt_timer.log"));
            copyIfExists(source.resolve("speedrunigt").resolve("events.log"),
                    destination.resolve("speedrunigt").resolve("events.log"));
        }
    }

    private static void copyIfExists(Path source, Path destination) throws IOException {
        if (Files.isRegularFile(source)) {
            Files.copy(source, destination);
        }
    }

    private static void testExport(Path saves) throws Exception {
        Path tempRoot = Files.createTempDirectory("speedrunstats-export-test");
        Path filteredRoot = Files.createTempDirectory("speedrunstats-export-filtered-test");
        try {
            StatsExporter.ExportResult exported = StatsExporter.export(tempRoot, saves, false, false);
            check(exported.directory.startsWith(tempRoot), "export directory should be under the root");
            check(exported.completedSaves == 26, "export completed saves: " + exported.completedSaves);
            check(exported.includedRuns == 26, "export included runs: " + exported.includedRuns);
            check(Files.isRegularFile(exported.summaryFile), "summary.txt missing");
            check(Files.isRegularFile(exported.csvFile), "saves.csv missing");
            check(Files.isRegularFile(exported.jsonFile), "data.json missing");
            check("summary.txt".equals(exported.summaryFile.getFileName().toString()), "summary file name");
            check("saves.csv".equals(exported.csvFile.getFileName().toString()), "csv file name");
            check("data.json".equals(exported.jsonFile.getFileName().toString()), "json file name");

            String summary = read(exported.summaryFile);
            check(summary.startsWith("\uFEFF"), "summary.txt should have UTF-8 BOM");
            check(summary.contains("存档总数: 27"), "summary total saves");
            check(summary.contains("已通关存档: 26"), "summary completed saves");
            check(summary.contains("纳入当前统计: 26"), "summary included runs");
            check(summary.contains("平均用时: 35:38.860"), "summary mean");
            check(summary.contains("中位用时: 31:50.015"), "summary median");
            check(summary.contains("标准差(总体): 11:30.834"), "summary stddev");
            check(summary.contains("方差(总体): 477251.08 s²"), "summary variance");
            check(summary.contains("最快单局: 22:09.630 (Random Speedrun #5175)"), "summary fastest");
            check(summary.contains("最慢单局: 1:08:40.069 (New World (2))"), "summary slowest");

            String csv = read(exported.csvFile);
            check(csv.startsWith("\uFEFF存档名,"), "csv should start with BOM and header");
            check(csv.contains("\r\n"), "csv should use CRLF");
            check(csv.contains("New World (10),否,,,,,,否\r\n"), "csv incomplete row");
            check(csv.contains("New World (9),是,38:24.852,2304852,48:02.111,2882111,是,是\r\n"),
                    "csv cheated row with default filter");
            check(csv.contains("Random Speedrun #5175,是,22:09.630,1329630,32:41.752,1961752,否,是\r\n"),
                    "csv fastest row");

            String json = read(exported.jsonFile);
            check(!json.startsWith("\uFEFF"), "json should not have BOM");
            check(json.contains("\"totalSaves\": 27"), "json total saves");
            check(json.contains("\"completedSaves\": 26"), "json completed saves");
            check(json.contains("\"includedRuns\": 26"), "json included runs");
            check(json.contains("\"mean\": \"35:38.860\""), "json mean");
            check(json.contains("\"fastestSave\": \"Random Speedrun #5175\""), "json fastest save");
            check(json.contains("\"slowestSave\": \"New World (2)\""), "json slowest save");
            check(json.trim().endsWith("}"), "json should be an object");
            check(!json.contains("NaN") && !json.contains("Infinity"), "json should not contain non-finite numbers");

            StatsExporter.ExportResult filtered = StatsExporter.export(filteredRoot, saves, false, true);
            check(filtered.completedSaves == 26, "filtered completed saves");
            check(filtered.includedRuns == 25, "filtered included runs");
            String filteredSummary = read(filtered.summaryFile);
            check(filteredSummary.contains("排除作弊局: 是"), "filtered summary setting");
            check(filteredSummary.contains("已通关存档: 26"), "filtered summary completed");
            check(filteredSummary.contains("纳入当前统计: 25"), "filtered summary included");
            String filteredCsv = read(filtered.csvFile);
            check(filteredCsv.contains("New World (9),是,38:24.852,2304852,48:02.111,2882111,是,否\r\n"),
                    "filtered csv should mark the cheated run as excluded");
            String filteredJson = read(filtered.jsonFile);
            check(filteredJson.contains("\"includedRuns\": 25"), "filtered json included runs");
            check(filteredJson.contains("\"excludeCheatedRuns\": true"), "filtered json setting");
            check(filteredJson.contains("\"completedSaves\": 26"), "filtered json completed saves");
        } finally {
            deleteRecursively(tempRoot);
            deleteRecursively(filteredRoot);
        }
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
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
