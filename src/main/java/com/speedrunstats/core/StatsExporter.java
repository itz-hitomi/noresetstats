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
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Writes a complete, timestamped export folder with:
 * <ul>
 *     <li>summary.txt - human-readable aggregate statistics</li>
 *     <li>saves.csv - one row per save (UTF-8 with BOM so Excel opens it correctly)</li>
 *     <li>data.json - the same data in a machine-readable structure</li>
 *     <li>report.html - a browser-viewable report with the same data</li>
 * </ul>
 */
public final class StatsExporter {
    private static final DateTimeFormatter FOLDER_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter EXPORT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX");
    private static final String HTML_STYLE =
            ":root{color-scheme:light;--bg:#f5f7fb;--card:#fff;--text:#1f2937;--muted:#64748b;"
            + "--border:#e2e8f0;--accent:#2563eb;--red:#b91c1c}"
            + "*{box-sizing:border-box}"
            + "body{margin:0;background:var(--bg);color:var(--text);"
            + "font-family:system-ui,-apple-system,'Segoe UI',sans-serif;line-height:1.5}"
            + ".page{max-width:1100px;margin:0 auto;padding:32px 20px 48px}"
            + "header h1{margin:0;font-size:28px;letter-spacing:-.02em}"
            + ".subtitle{color:var(--muted);margin:4px 0 0}"
            + ".meta{display:flex;flex-wrap:wrap;gap:12px 24px;margin:24px 0;padding:16px 20px;"
            + "background:var(--card);border:1px solid var(--border);border-radius:12px}"
            + ".meta div{display:flex;flex-direction:column;gap:2px}"
            + ".meta span{font-size:12px;text-transform:uppercase;letter-spacing:.06em;color:var(--muted)}"
            + ".meta strong{font-size:14px;font-weight:600;word-break:break-all}"
            + ".cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:12px;margin-bottom:28px}"
            + ".card{background:var(--card);border:1px solid var(--border);border-radius:12px;"
            + "padding:14px 16px;min-height:84px;display:flex;flex-direction:column;justify-content:space-between}"
            + ".card span{font-size:12px;color:var(--muted)}"
            + ".card strong{font-size:19px;font-variant-numeric:tabular-nums;margin-top:8px;word-break:break-word}"
            + ".card.best strong{color:var(--accent)}"
            + ".card.worst strong{color:var(--red)}"
            + "h2{font-size:20px;margin:0 0 4px}"
            + ".hint{color:var(--muted);margin:0 0 16px;font-size:13px}"
            + ".table-wrap{overflow-x:auto;background:var(--card);border:1px solid var(--border);border-radius:12px}"
            + "table{width:100%;border-collapse:collapse;font-size:15px}"
            + "th,td{padding:10px 14px;text-align:left;border-bottom:1px solid var(--border);white-space:nowrap}"
            + "th{font-size:12px;text-transform:uppercase;letter-spacing:.04em;color:var(--muted);background:#f8fafc}"
            + "tbody tr:last-child td{border-bottom:0}"
            + "td:first-child{font-weight:600;white-space:normal;min-width:180px}"
            + ".num{font-variant-numeric:tabular-nums}"
            + ".status-yes{color:#047857;font-weight:600}"
            + ".status-no{color:var(--muted)}"
            + ".footer{margin-top:24px;color:var(--muted);font-size:12px}"
            + "@media print{body{background:#fff}.page{padding:0}.table-wrap,.meta,.card{break-inside:avoid}}";
    private StatsExporter() {
    }

    public static final class ExportResult {
        public final Path directory;
        public final Path summaryFile;
        public final Path csvFile;
        public final Path jsonFile;
        public final Path htmlFile;
        public final StatsSnapshot stats;
        public final int completedSaves;
        public final int includedRuns;

        ExportResult(Path directory, Path summaryFile, Path csvFile, Path jsonFile, Path htmlFile,
                     StatsSnapshot stats, int completedSaves, int includedRuns) {
            this.directory = directory;
            this.summaryFile = summaryFile;
            this.csvFile = csvFile;
            this.jsonFile = jsonFile;
            this.htmlFile = htmlFile;
            this.stats = stats;
            this.completedSaves = completedSaves;
            this.includedRuns = includedRuns;
        }
    }

    /**
     * @param exportRoot directory in which a timestamped export folder is created
     * @param history archived save history to export
     * @param useRta whether the current statistics panel uses RTA instead of IGT
     */
    public static ExportResult export(Path exportRoot, RunArchive.Snapshot history, boolean useRta,
                                      Language language) throws IOException {
        Language textLanguage = language == null ? Language.ENGLISH : language;
        if (exportRoot == null) {
            throw new IOException("Export directory is not available");
        }
        if (history == null) {
            throw new IOException("Run archive is not available");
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

        // Export the archive view: deleted saves stay part of the history and completed
        // results are the immutable snapshots recorded by the mod.
        StatsSnapshot stats = StatsCalculator.compute(history.runs, history.totalSaves, useRta,
                textLanguage);

        String exportedAtText = EXPORT_TIME_FORMAT.format(now);
        String exportedAtIso = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(now);
        Path summaryFile = directory.resolve("summary.txt");
        Path csvFile = directory.resolve("saves.csv");
        Path jsonFile = directory.resolve("data.json");
        Path htmlFile = directory.resolve("report.html");
        String relativePath = exportRelativePath(exportRoot, directory);

        try {
            writeText(summaryFile, buildSummary(stats, relativePath,
                    exportedAtText, useRta, textLanguage), true, true);
            writeText(csvFile, buildCsv(history.saves, textLanguage), true, true);
            writeText(jsonFile, buildJson(stats, history.saves, exportedAtIso, useRta), false, false);
            writeText(htmlFile, buildHtml(stats, history.saves, relativePath, exportedAtText,
                    useRta, textLanguage), false, false);
        } catch (IOException | RuntimeException exception) {
            // Do not leave a half-written export folder behind.
            deleteRecursively(directory);
            throw exception;
        }

        return new ExportResult(directory, summaryFile, csvFile, jsonFile, htmlFile, stats,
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
        text.append("- report.html  ").append(language.htmlFileNote()).append('\n');
        return text.toString();
    }

    private static String buildHtml(StatsSnapshot stats, List<SaveEntry> saves, String relativePath,
                                    String exportedAtText, boolean useRta, Language language) {
        int included = stats.completedRuns;
        StringBuilder html = new StringBuilder(16384);
        html.append("<!DOCTYPE html>\n<html lang=\"")
                .append(language == Language.CHINESE ? "zh-CN" : "en").append("\">\n<head>\n");
        html.append("<meta charset=\"utf-8\">\n");
        html.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n");
        html.append("<title>").append(htmlEscape(language.summaryTitle())).append("</title>\n");
        html.append("<style>\n").append(HTML_STYLE).append("\n</style>\n");
        html.append("</head>\n<body>\n<main class=\"page\">\n");
        html.append("<header><h1>NoResetStats</h1><p class=\"subtitle\">")
                .append(htmlEscape(language.summaryTitle())).append("</p></header>\n");
        html.append("<section class=\"meta\">\n");
        html.append("<div><span>").append(htmlEscape(language.exportedAt())).append("</span><strong>")
                .append(htmlEscape(exportedAtText)).append("</strong></div>\n");
        html.append("<div><span>").append(htmlEscape(language.timeMode())).append("</span><strong>")
                .append(useRta ? "RTA" : "IGT").append("</strong></div>\n");
        html.append("<div><span>").append(htmlEscape(language.exportDirectory())).append("</span><strong>")
                .append(htmlEscape(relativePath)).append("</strong></div>\n");
        html.append("</section>\n<section class=\"cards\">\n");
        appendHtmlCard(html, language.totalSaves(), Integer.toString(stats.totalSaves), "");
        appendHtmlCard(html, language.completedSaves(), Integer.toString(stats.completedSaves), "");
        appendHtmlCard(html, language.includedInStats(), Integer.toString(included), "");
        appendHtmlCard(html, language.averageTime(), timeOrDash(stats.meanMillis, included), "");
        appendHtmlCard(html, language.medianTime(), timeOrDash(stats.medianMillis, included), "");
        appendHtmlCard(html, language.standardDeviationPopulation(),
                timeOrDash(stats.populationStdDevMillis, included), "");
        appendHtmlCard(html, language.variancePopulation(),
                varianceOrDash(stats.populationVarianceMillisSquared, included), "");
        appendHtmlCard(html, language.standardDeviationSample(),
                timeOrDash(stats.sampleStdDevMillis, included), "");
        appendHtmlCard(html, language.varianceSample(),
                varianceOrDash(stats.sampleVarianceMillisSquared, included), "");
        appendHtmlCard(html, language.fastestRun(),
                fastestSlowestOrDash(stats.fastestMillis, stats.fastestSave, included), "best");
        appendHtmlCard(html, language.slowestRun(),
                fastestSlowestOrDash(stats.slowestMillis, stats.slowestSave, included), "worst");
        html.append("</section>\n");
        html.append("<h2>").append(htmlEscape(language.detailedData())).append("</h2>\n");
        html.append("<p class=\"hint\">").append(htmlEscape(language.excludeCheatedRuns()))
                .append(": ").append(htmlEscape(language.yes())).append("</p>\n");
        html.append("<div class=\"table-wrap\"><table>\n<thead><tr>");
        appendHtmlHeader(html, language.csvSave());
        appendHtmlHeader(html, language.csvCompleted());
        appendHtmlHeader(html, language.csvIgt());
        appendHtmlHeader(html, language.csvRta());
        appendHtmlHeader(html, language.csvCheatedBeforeCompletion());
        appendHtmlHeader(html, language.csvIncluded());
        html.append("</tr></thead>\n<tbody>\n");
        for (SaveEntry save : saves) {
            RunRecord run = save.getRun();
            boolean includedRun = run != null && !run.isCheated();
            html.append("<tr>\n<td>").append(htmlEscape(save.getSaveName())).append("</td>\n");
            if (run == null) {
                appendHtmlCell(html, language.no(), "status-no");
                appendHtmlCell(html, "-", "num");
                appendHtmlCell(html, "-", "num");
                appendHtmlCell(html, language.no(), "status-no");
                appendHtmlCell(html, language.no(), "status-no");
            } else {
                appendHtmlCell(html, language.yes(), "status-yes");
                appendHtmlCell(html, DurationFormat.formatDuration(run.getIgtMillis()), "num");
                appendHtmlCell(html, DurationFormat.formatDuration(run.getRtaMillis()), "num");
                appendHtmlCell(html, run.isCheated() ? language.yes() : language.no(),
                        run.isCheated() ? "status-yes" : "status-no");
                appendHtmlCell(html, includedRun ? language.yes() : language.no(),
                        includedRun ? "status-yes" : "status-no");
            }
            html.append("</tr>\n");
        }
        html.append("</tbody>\n</table></div>\n");
        html.append("<p class=\"footer\">NoResetStats</p>\n</main>\n</body>\n</html>\n");
        return html.toString();
    }

    private static void appendHtmlCard(StringBuilder html, String label, String value, String cssClass) {
        html.append("<article class=\"card");
        if (cssClass != null && !cssClass.isEmpty()) {
            html.append(' ').append(cssClass);
        }
        html.append("\"><span>").append(htmlEscape(label)).append("</span><strong>")
                .append(htmlEscape(value)).append("</strong></article>\n");
    }

    private static void appendHtmlHeader(StringBuilder html, String text) {
        html.append("<th>").append(htmlEscape(text)).append("</th>");
    }

    private static void appendHtmlCell(StringBuilder html, String text, String cssClass) {
        html.append("<td class=\"").append(cssClass).append("\">").append(htmlEscape(text))
                .append("</td>");
    }

    private static String htmlEscape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder escaped = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '&':
                    escaped.append("&amp;");
                    break;
                case '<':
                    escaped.append("&lt;");
                    break;
                case '>':
                    escaped.append("&gt;");
                    break;
                case '"':
                    escaped.append("&quot;");
                    break;
                case '\'':
                    escaped.append("&#39;");
                    break;
                default:
                    escaped.append(character);
                    break;
            }
        }
        return escaped.toString();
    }

    private static String buildCsv(List<SaveEntry> saves, Language language) {
        StringBuilder csv = new StringBuilder();
        appendCsvRow(csv,
                language.csvSave(), language.csvCompleted(), language.csvIgt(), language.csvIgtMillis(),
                language.csvRta(), language.csvRtaMillis(), language.csvCheatedBeforeCompletion(),
                language.csvIncluded());
        for (SaveEntry save : saves) {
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

    private static String buildJson(StatsSnapshot stats, List<SaveEntry> saves,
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

        for (int i = 0; i < saves.size(); i++) {
            SaveEntry save = saves.get(i);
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
            json.append("    }").append(i == saves.size() - 1 ? "\n" : ",\n");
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
