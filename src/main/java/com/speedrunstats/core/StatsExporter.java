package com.speedrunstats.core;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Writes a complete, timestamped export folder with:
 * <ul>
 *     <li>summary.txt - human-readable aggregate statistics</li>
 *     <li>saves.csv - one row per save (UTF-8 with BOM so Excel opens it correctly)</li>
 *     <li>data.json - the same data in a machine-readable structure</li>
 * </ul>
 */
public final class StatsExporter {
    private static final DateTimeFormatter FOLDER_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter EXPORT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX");
    private StatsExporter() {
    }

    public static final class ExportResult {
        public final Path directory;
        public final Path summaryFile;
        public final Path csvFile;
        public final Path jsonFile;
        public final StatsSnapshot stats;
        public final int completedSaves;
        public final int includedRuns;

        ExportResult(Path directory, Path summaryFile, Path csvFile, Path jsonFile,
                     StatsSnapshot stats, int completedSaves, int includedRuns) {
            this.directory = directory;
            this.summaryFile = summaryFile;
            this.csvFile = csvFile;
            this.jsonFile = jsonFile;
            this.stats = stats;
            this.completedSaves = completedSaves;
            this.includedRuns = includedRuns;
        }
    }

    /**
     * @param exportRoot directory in which a timestamped export folder is created
     * @param savesDirectory the instance saves directory
     * @param useRta whether the current statistics panel uses RTA instead of IGT
     */
    public static ExportResult export(Path exportRoot, Path savesDirectory, boolean useRta,
                                      Language language) throws IOException {
        Language textLanguage = language == null ? Language.ENGLISH : language;
        if (exportRoot == null) {
            throw new IOException("Export directory is not available");
        }
        Files.createDirectories(exportRoot);

        ZonedDateTime now = ZonedDateTime.now();
        String baseName = FOLDER_FORMAT.format(now);
        Path directory = exportRoot.resolve(baseName);
        int suffix = 2;
        while (true) {
            try {
                Files.createDirectory(directory);
                break;
            } catch (FileAlreadyExistsException exception) {
                directory = exportRoot.resolve(baseName + "-" + suffix);
                suffix++;
            }
        }

        // Always scan every completed save. The "included" flag in the files shows which runs
        // match the current panel settings.
        SavesScanner.ScanResult scan = SavesScanner.scan(savesDirectory);
        StatsSnapshot stats = StatsCalculator.compute(scan.runs, scan.totalSaves, useRta, textLanguage);

        String exportedAtText = EXPORT_TIME_FORMAT.format(now);
        String exportedAtIso = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(now);
        Path summaryFile = directory.resolve("summary.txt");
        Path csvFile = directory.resolve("saves.csv");
        Path jsonFile = directory.resolve("data.json");

        try {
            writeText(summaryFile, buildSummary(stats, exportRelativePath(exportRoot, directory),
                    exportedAtText, useRta, textLanguage), true, true);
            writeText(csvFile, buildCsv(scan, textLanguage), true, true);
            writeText(jsonFile, buildJson(stats, scan, exportedAtIso, useRta), false, false);
        } catch (IOException | RuntimeException exception) {
            // Do not leave a half-written export folder behind.
            deleteRecursively(directory);
            throw exception;
        }

        return new ExportResult(directory, summaryFile, csvFile, jsonFile, stats,
                stats.completedSaves, stats.completedRuns);
    }

    private static String exportRelativePath(Path exportRoot, Path directory) {
        Path parent = exportRoot.getParent();
        if (parent != null) {
            return parent.relativize(directory).toString().replace('\\', '/');
        }
        return directory.getFileName().toString();
    }

    private static String buildSummary(StatsSnapshot stats, String relativePath,
                                       String exportedAtText, boolean useRta, Language language) {
        int completed = stats.completedSaves;
        int included = stats.completedRuns;
        StringBuilder text = new StringBuilder();
        text.append(language.summaryTitle()).append('\n');
        text.append(language.exportedAt()).append(": ").append(exportedAtText).append('\n');
        text.append(language.exportDirectory()).append(": ").append(relativePath).append('\n');
        text.append(language.timeMode()).append(": ").append(useRta ? "RTA" : "IGT").append('\n');
        text.append(language.excludeCheatedRuns()).append(": ")
                .append(language.yes()).append('\n');
        text.append(language.totalSaves()).append(": ").append(stats.totalSaves).append('\n');
        text.append(language.completedSaves()).append(": ").append(completed).append('\n');
        text.append(language.includedInStats()).append(": ").append(included).append('\n');
        text.append(language.averageTime()).append(": ").append(timeOrDash(stats.meanMillis, included)).append('\n');
        text.append(language.medianTime()).append(": ").append(timeOrDash(stats.medianMillis, included)).append('\n');
        text.append(language.standardDeviationPopulation()).append(": ")
                .append(timeOrDash(stats.populationStdDevMillis, included)).append('\n');
        text.append(language.variancePopulation()).append(": ")
                .append(varianceOrDash(stats.populationVarianceMillisSquared, included)).append('\n');
        text.append(language.standardDeviationSample()).append(": ")
                .append(timeOrDash(stats.sampleStdDevMillis, included)).append('\n');
        text.append(language.varianceSample()).append(": ")
                .append(varianceOrDash(stats.sampleVarianceMillisSquared, included)).append('\n');
        text.append(language.fastestRun()).append(": ")
                .append(fastestSlowestOrDash(stats.fastestMillis, stats.fastestSave, included)).append('\n');
        text.append(language.slowestRun()).append(": ")
                .append(fastestSlowestOrDash(stats.slowestMillis, stats.slowestSave, included)).append('\n');
        text.append('\n');
        text.append(language.detailedData()).append(":\n");
        text.append("- summary.txt  ").append(language.summaryFileNote()).append('\n');
        text.append("- saves.csv    ").append(language.csvFileNote()).append('\n');
        text.append("- data.json    ").append(language.jsonFileNote()).append('\n');
        return text.toString();
    }

    private static String buildCsv(SavesScanner.ScanResult scan, Language language) {
        StringBuilder csv = new StringBuilder();
        appendCsvRow(csv,
                language.csvSave(), language.csvCompleted(), language.csvIgt(), language.csvIgtMillis(),
                language.csvRta(), language.csvRtaMillis(), language.csvCheatedBeforeCompletion(),
                language.csvIncluded());
        for (SaveEntry save : scan.saves) {
            RunRecord run = save.getRun();
            boolean included = run != null && !run.isCheated();
            if (run == null) {
                appendCsvRow(csv, save.getSaveName(), language.no(), "", "", "", "", "", language.no());
            } else {
                appendCsvRow(csv, save.getSaveName(), language.yes(),
                        DurationFormat.formatDuration(run.getIgtMillis()), Long.toString(run.getIgtMillis()),
                        DurationFormat.formatDuration(run.getRtaMillis()), Long.toString(run.getRtaMillis()),
                        run.isCheated() ? language.yes() : language.no(),
                        included ? language.yes() : language.no());
            }
        }
        return csv.toString();
    }

    private static String buildJson(StatsSnapshot stats, SavesScanner.ScanResult scan,
                                    String exportedAtIso, boolean useRta) {
        boolean hasRuns = stats.completedRuns > 0;
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"formatVersion\": 1,\n");
        json.append("  \"exportedAt\": ");
        appendJsonString(json, exportedAtIso);
        json.append(",\n");
        json.append("  \"timeMode\": ").append(jsonString(useRta ? "RTA" : "IGT")).append(",\n");
        json.append("  \"settings\": {\n");
        json.append("    \"excludeCheatedRuns\": true\n");
        json.append("  },\n");
        json.append("  \"summary\": {\n");
        json.append("    \"totalSaves\": ").append(stats.totalSaves).append(",\n");
        json.append("    \"completedSaves\": ").append(stats.completedSaves).append(",\n");
        json.append("    \"includedRuns\": ").append(stats.completedRuns).append(",\n");
        json.append("    \"mean\": ").append(jsonStringOrNull(hasRuns ? DurationFormat.formatDuration(Math.round(stats.meanMillis)) : null)).append(",\n");
        json.append("    \"meanMs\": ").append(hasRuns ? formatNumber(stats.meanMillis) : "null").append(",\n");
        json.append("    \"median\": ").append(jsonStringOrNull(hasRuns ? DurationFormat.formatDuration(Math.round(stats.medianMillis)) : null)).append(",\n");
        json.append("    \"medianMs\": ").append(hasRuns ? formatNumber(stats.medianMillis) : "null").append(",\n");
        json.append("    \"standardDeviationPopulation\": ").append(jsonStringOrNull(hasRuns ? DurationFormat.formatDuration(Math.round(stats.populationStdDevMillis)) : null)).append(",\n");
        json.append("    \"standardDeviationPopulationMs\": ").append(hasRuns ? formatNumber(stats.populationStdDevMillis) : "null").append(",\n");
        json.append("    \"variancePopulationSecondsSquared\": ").append(hasRuns ? formatNumber(stats.populationVarianceMillisSquared / 1_000_000.0D) : "null").append(",\n");
        json.append("    \"standardDeviationSample\": ").append(jsonStringOrNull(hasRuns ? DurationFormat.formatDuration(Math.round(stats.sampleStdDevMillis)) : null)).append(",\n");
        json.append("    \"standardDeviationSampleMs\": ").append(hasRuns ? formatNumber(stats.sampleStdDevMillis) : "null").append(",\n");
        json.append("    \"varianceSampleSecondsSquared\": ").append(hasRuns ? formatNumber(stats.sampleVarianceMillisSquared / 1_000_000.0D) : "null").append(",\n");
        json.append("    \"fastest\": ").append(jsonStringOrNull(hasRuns ? DurationFormat.formatDuration(stats.fastestMillis) : null)).append(",\n");
        json.append("    \"fastestMs\": ").append(hasRuns ? Long.toString(stats.fastestMillis) : "null").append(",\n");
        json.append("    \"fastestSave\": ").append(jsonStringOrNull(hasRuns ? stats.fastestSave : null)).append(",\n");
        json.append("    \"slowest\": ").append(jsonStringOrNull(hasRuns ? DurationFormat.formatDuration(stats.slowestMillis) : null)).append(",\n");
        json.append("    \"slowestMs\": ").append(hasRuns ? Long.toString(stats.slowestMillis) : "null").append(",\n");
        json.append("    \"slowestSave\": ").append(jsonStringOrNull(hasRuns ? stats.slowestSave : null)).append("\n");
        json.append("  },\n");
        json.append("  \"saves\": [\n");

        for (int i = 0; i < scan.saves.size(); i++) {
            SaveEntry save = scan.saves.get(i);
            RunRecord run = save.getRun();
            boolean included = run != null && !run.isCheated();
            json.append("    {\n");
            json.append("      \"save\": ").append(jsonString(save.getSaveName())).append(",\n");
            json.append("      \"completed\": ").append(run != null).append(",\n");
            if (run == null) {
                json.append("      \"igt\": null,\n");
                json.append("      \"igtMs\": null,\n");
                json.append("      \"rta\": null,\n");
                json.append("      \"rtaMs\": null,\n");
                json.append("      \"cheatedBeforeCompletion\": null,\n");
            } else {
                json.append("      \"igt\": ").append(jsonString(DurationFormat.formatDuration(run.getIgtMillis()))).append(",\n");
                json.append("      \"igtMs\": ").append(run.getIgtMillis()).append(",\n");
                json.append("      \"rta\": ").append(jsonString(DurationFormat.formatDuration(run.getRtaMillis()))).append(",\n");
                json.append("      \"rtaMs\": ").append(run.getRtaMillis()).append(",\n");
                json.append("      \"cheatedBeforeCompletion\": ").append(run.isCheated()).append(",\n");
            }
            json.append("      \"includedInCurrentStats\": ").append(included).append("\n");
            json.append("    }").append(i == scan.saves.size() - 1 ? "\n" : ",\n");
        }
        json.append("  ]\n");
        json.append("}\n");
        return json.toString();
    }

    private static String timeOrDash(double millis, int count) {
        return count == 0 ? "--:--.---" : DurationFormat.formatDuration(Math.round(millis));
    }

    private static String varianceOrDash(double varianceMillisSquared, int count) {
        return count == 0 ? "--" : DurationFormat.formatVarianceSecondsSquared(varianceMillisSquared);
    }

    private static String fastestSlowestOrDash(long millis, String saveName, int count) {
        if (count == 0) {
            return "--:--.---";
        }
        return DurationFormat.formatDuration(millis) + " (" + saveName + ")";
    }

    private static void appendCsvRow(StringBuilder csv, String... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append(csvEscape(cells[i]));
        }
        csv.append('\n');
    }

    private static String csvEscape(String value) {
        String safe = value;
        if (safe.length() > 0) {
            char first = safe.charAt(0);
            // Spreadsheet applications treat these leading characters as formulas. Save names
            // are user-controlled, so neutralize them before quoting the cell.
            if (first == '=' || first == '+' || first == '-' || first == '@'
                    || first == '\t' || first == '\r') {
                safe = "'" + safe;
            }
        }
        if (safe.indexOf(',') < 0 && safe.indexOf('"') < 0 && safe.indexOf('\n') < 0 && safe.indexOf('\r') < 0) {
            return safe;
        }
        return '"' + safe.replace("\"", "\"\"") + '"';
    }

    private static void appendJsonString(StringBuilder json, String value) {
        json.append(jsonString(value));
    }

    private static String jsonStringOrNull(String value) {
        return value == null ? "null" : jsonString(value);
    }

    private static String jsonString(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 2);
        escaped.append('"');
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '"':
                    escaped.append("\\\"");
                    break;
                case '\\':
                    escaped.append("\\\\");
                    break;
                case '\b':
                    escaped.append("\\b");
                    break;
                case '\f':
                    escaped.append("\\f");
                    break;
                case '\n':
                    escaped.append("\\n");
                    break;
                case '\r':
                    escaped.append("\\r");
                    break;
                case '\t':
                    escaped.append("\\t");
                    break;
                default:
                    if (character < 0x20) {
                        escaped.append(String.format(Locale.ROOT, "\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                    break;
            }
        }
        escaped.append('"');
        return escaped.toString();
    }

    private static String formatNumber(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        return BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    private static void writeText(Path file, String content, boolean withBom, boolean crlf) throws IOException {
        String text = crlf ? content.replace("\n", "\r\n") : content;
        String fullText = withBom ? "\uFEFF" + text : text;
        Files.write(file, fullText.getBytes(StandardCharsets.UTF_8));
    }

    private static void deleteRecursively(Path directory) {
        if (directory == null || !Files.exists(directory)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best effort cleanup of a failed export.
                }
            });
        } catch (IOException ignored) {
        }
    }

}
