package com.speedrunstats.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
            SavesScanner.ScanResult scan = SavesScanner.scan(saves, false);
            StatsSnapshot stats = StatsCalculator.compute(scan.runs, scan.totalSaves, false);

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
            check(stats.completedRuns == 5, "expected 5 completed runs, got " + stats.completedRuns);
            checkClose(stats.meanMillis, 1_200_000.0D, 0.001D, "mean");
            checkClose(stats.medianMillis, 1_200_000.0D, 0.001D, "median");
            checkClose(stats.populationStdDevMillis, 424_264.0687119285D, 0.001D, "population stddev");
            checkClose(stats.populationVarianceMillisSquared, 180_000_000_000.0D, 0.01D, "population variance");
            check(stats.fastestMillis == 600_000L, "fastest should be 10:00.000, got " + stats.fastestMillis);
            check(stats.slowestMillis == 1_800_000L, "slowest should be 30:00.000, got " + stats.slowestMillis);
            check("Test World 1".equals(stats.fastestSave), "wrong fastest save: " + stats.fastestSave);
            check("Test World 5".equals(stats.slowestSave), "wrong slowest save: " + stats.slowestSave);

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

            check(stats.compactRows.size() == 4, "compact rows");
            check(stats.detailedRows.size() == 6, "detailed rows");
            check("速通统计 (IGT)".equals(stats.header()), "header");
            check("5 / 6".equals(stats.compactRows.get(0).leftValue), "completed count row");
            check("20:00.000".equals(stats.compactRows.get(1).leftValue), "mean row");
            check("20:00.000".equals(stats.compactRows.get(1).rightValue), "median row");
            check("07:04.264".equals(stats.compactRows.get(2).leftValue), "stddev row");
            check("180000.00 s²".equals(stats.compactRows.get(2).rightValue), "variance row");
            check("10:00.000".equals(stats.compactRows.get(3).leftValue), "fastest row");
            check("30:00.000".equals(stats.compactRows.get(3).rightValue), "slowest row");
            check("Test World 1".equals(stats.detailedRows.get(4).leftValue), "fastest name row");
            check("Test World 5".equals(stats.detailedRows.get(5).leftValue), "slowest name row");

            check(stats.hudRows.size() == 2, "hud rows");
            check("Avg".equals(stats.hudRows.get(0).cells.get(0).label), "hud mean label");
            check("20:00.000".equals(stats.hudRows.get(0).cells.get(0).value), "hud mean value");
            check("Mdn".equals(stats.hudRows.get(0).cells.get(1).label), "hud median label");
            check("20:00.000".equals(stats.hudRows.get(0).cells.get(1).value), "hud median value");
            check(stats.hudRows.get(0).cells.size() == 2, "hud row 0 has two cells");
            check("SD".equals(stats.hudRows.get(1).cells.get(0).label), "hud stddev label");
            check("07:04.264".equals(stats.hudRows.get(1).cells.get(0).value), "hud stddev value");
            check("PB".equals(stats.hudRows.get(1).cells.get(1).label), "hud PB label");
            check("10:00.000".equals(stats.hudRows.get(1).cells.get(1).value), "hud fastest value");
            check(stats.hudRows.get(1).cells.size() == 2, "hud row 1 has two cells");

            SavesScanner.ScanResult filteredScan = SavesScanner.scan(saves, true);
            check(filteredScan.totalSaves == 6, "cheat-filtered total");
            check(filteredScan.runs.size() == 4, "expected 4 runs after excluding cheated saves, got " + filteredScan.runs.size());
            StatsSnapshot filteredStats = StatsCalculator.compute(filteredScan.runs, filteredScan.totalSaves, false);
            check(filteredStats.completedRuns == 4, "filtered completed runs");
            checkClose(filteredStats.meanMillis, 1_275_000.0D, 0.001D, "filtered mean");

            StatsSnapshot empty = StatsCalculator.compute(Collections.<RunRecord>emptyList(), 3, false);
            check(empty.completedRuns == 0, "empty count");
            check(empty.compactRows.get(0).leftValue.equals("0 / 3"), "empty count row");
            check(empty.compactRows.get(1).leftValue.equals("--:--.---"), "empty mean row");
            check(SavesScanner.parseTimeMillis("1:08:40.069") == 4_120_069L, "parse long time");
            check(SavesScanner.parseTimeMillis("1:50.896") == 110_896L, "parse short time");

            testExport(saves);
        } finally {
            deleteRecursively(saves);
        }

        System.out.println("SELF TEST PASSED");
    }

    private static void createFixture(Path saves) throws IOException {
        for (int i = 0; i < 5; i++) {
            Path world = saves.resolve(WORLD_NAMES[i]);
            Path log = world.resolve("speedrunigt").resolve("logs").resolve("igt_timer.log");
            Files.createDirectories(log.getParent());
            String resultLine = "Result > IGT: " + DurationFormat.formatDuration(IGT_MILLIS[i])
                    + ", RTA: " + DurationFormat.formatDuration(RTA_MILLIS[i]);
            if (i == 0) {
                Files.write(log, Arrays.asList(
                        "Result > IGT: 09:00.000, RTA: 10:00.000",
                        resultLine), StandardCharsets.UTF_8);
            } else {
                Files.write(log, Collections.singletonList(resultLine), StandardCharsets.UTF_8);
            }
        }
        Files.createDirectories(saves.resolve(WORLD_NAMES[5]).resolve("speedrunigt"));

        writeEvent(saves, 0, "common.enable_cheats 700000 700000");
        writeEvent(saves, 1, "common.enable_cheats 840000 780000");
    }

    private static void writeEvent(Path saves, int worldIndex, String line) throws IOException {
        Path events = saves.resolve(WORLD_NAMES[worldIndex]).resolve("speedrunigt").resolve("events.log");
        Files.write(events, Collections.singletonList(line), StandardCharsets.UTF_8);
    }

    private static void testExport(Path saves) throws Exception {
        Path exportRoot = Files.createTempDirectory("noresetstats-export-test");
        Path filteredRoot = Files.createTempDirectory("noresetstats-export-filtered-test");
        Path rtaRoot = Files.createTempDirectory("noresetstats-export-rta-test");
        try {
            StatsExporter.ExportResult exported = StatsExporter.export(exportRoot, saves, false, false);
            check(exported.directory.startsWith(exportRoot), "export directory should be under the root");
            check(exported.completedSaves == 5, "export completed saves: " + exported.completedSaves);
            check(exported.includedRuns == 5, "export included runs: " + exported.includedRuns);
            check(Files.isRegularFile(exported.summaryFile), "summary.txt missing");
            check(Files.isRegularFile(exported.csvFile), "saves.csv missing");
            check(Files.isRegularFile(exported.jsonFile), "data.json missing");
            check("summary.txt".equals(exported.summaryFile.getFileName().toString()), "summary file name");
            check("saves.csv".equals(exported.csvFile.getFileName().toString()), "csv file name");
            check("data.json".equals(exported.jsonFile.getFileName().toString()), "json file name");

            String summary = read(exported.summaryFile);
            check(summary.startsWith("\uFEFF"), "summary.txt should have UTF-8 BOM");
            check(summary.contains("存档总数: 6"), "summary total saves");
            check(summary.contains("已通关存档: 5"), "summary completed saves");
            check(summary.contains("纳入当前统计: 5"), "summary included runs");
            check(summary.contains("平均用时: 20:00.000"), "summary mean");
            check(summary.contains("中位用时: 20:00.000"), "summary median");
            check(summary.contains("标准差(总体): 07:04.264"), "summary stddev");
            check(summary.contains("方差(总体): 180000.00 s²"), "summary variance");
            check(summary.contains("最快单局: 10:00.000 (Test World 1)"), "summary fastest");
            check(summary.contains("最慢单局: 30:00.000 (Test World 5)"), "summary slowest");

            String csv = read(exported.csvFile);
            check(csv.startsWith("\uFEFF存档名,"), "csv should start with BOM and header");
            check(csv.contains("\r\n"), "csv should use CRLF");
            check(csv.contains("Test World 6,否,,,,,,否\r\n"), "csv incomplete row");
            check(csv.contains("Test World 2,是,15:00.000,900000,16:00.000,960000,是,是\r\n"),
                    "csv cheated row with default filter");
            check(csv.contains("Test World 1,是,10:00.000,600000,11:00.000,660000,否,是\r\n"),
                    "csv post-completion cheats row");

            String json = read(exported.jsonFile);
            check(!json.startsWith("\uFEFF"), "json should not have BOM");
            check(json.contains("\"totalSaves\": 6"), "json total saves");
            check(json.contains("\"completedSaves\": 5"), "json completed saves");
            check(json.contains("\"includedRuns\": 5"), "json included runs");
            check(json.contains("\"mean\": \"20:00.000\""), "json mean");
            check(json.contains("\"fastestSave\": \"Test World 1\""), "json fastest save");
            check(json.contains("\"slowestSave\": \"Test World 5\""), "json slowest save");
            check(json.trim().endsWith("}"), "json should be an object");
            check(!json.contains("NaN") && !json.contains("Infinity"), "json should not contain non-finite numbers");

            StatsExporter.ExportResult filtered = StatsExporter.export(filteredRoot, saves, false, true);
            check(filtered.completedSaves == 5, "filtered completed saves");
            check(filtered.includedRuns == 4, "filtered included runs");
            String filteredSummary = read(filtered.summaryFile);
            check(filteredSummary.contains("排除作弊局: 是"), "filtered summary setting");
            check(filteredSummary.contains("已通关存档: 5"), "filtered summary completed");
            check(filteredSummary.contains("纳入当前统计: 4"), "filtered summary included");
            check(filteredSummary.contains("平均用时: 21:15.000"), "filtered summary mean");
            String filteredCsv = read(filtered.csvFile);
            check(filteredCsv.contains("Test World 2,是,15:00.000,900000,16:00.000,960000,是,否\r\n"),
                    "filtered csv should mark the cheated run as excluded");
            String filteredJson = read(filtered.jsonFile);
            check(filteredJson.contains("\"includedRuns\": 4"), "filtered json included runs");
            check(filteredJson.contains("\"excludeCheatedRuns\": true"), "filtered json setting");
            check(filteredJson.contains("\"completedSaves\": 5"), "filtered json completed saves");

            StatsExporter.ExportResult rta = StatsExporter.export(rtaRoot, saves, true, false);
            check(rta.completedSaves == 5, "RTA export completed saves");
            String rtaSummary = read(rta.summaryFile);
            check(rtaSummary.contains("统计模式: RTA"), "RTA summary mode");
            check(rtaSummary.contains("平均用时: 21:00.000"), "RTA summary mean");
            String rtaJson = read(rta.jsonFile);
            check(rtaJson.contains("\"timeMode\": \"RTA\""), "RTA json mode");
        } finally {
            deleteRecursively(exportRoot);
            deleteRecursively(filteredRoot);
            deleteRecursively(rtaRoot);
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
