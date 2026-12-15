package com.speedrunstats.core;

import java.util.Locale;

/**
 * UI and export language. English is the default for new installations.
 */
public enum Language {
    ENGLISH,
    CHINESE;

    public static Language fromConfig(String value) {
        if (value == null) {
            return ENGLISH;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if ("chinese".equals(normalized) || "zh".equals(normalized) || "zh_cn".equals(normalized)
                || "中文".equals(normalized)) {
            return CHINESE;
        }
        return ENGLISH;
    }

    public String configValue() {
        return this == CHINESE ? "chinese" : "english";
    }

    public String header(boolean useRta) {
        return this == CHINESE
                ? "速通统计 (" + (useRta ? "RTA" : "IGT") + ")"
                : "Stats (" + (useRta ? "RTA" : "IGT") + ")";
    }

    public String cleared() {
        return this == CHINESE ? "通关" : "Completed";
    }

    public String average() {
        return this == CHINESE ? "平均" : "Avg";
    }

    public String median() {
        return this == CHINESE ? "中位" : "Mdn";
    }

    public String standardDeviation() {
        return this == CHINESE ? "标准差" : "SD";
    }

    public String variance() {
        return this == CHINESE ? "方差" : "Var";
    }

    public String fastest() {
        return this == CHINESE ? "最快" : "PB";
    }

    public String slowest() {
        return this == CHINESE ? "最慢" : "Max";
    }

    public String fastestSave() {
        return this == CHINESE ? "最快存档" : "Fastest Save";
    }

    public String slowestSave() {
        return this == CHINESE ? "最慢存档" : "Slowest Save";
    }

    public String exportButton() {
        return this == CHINESE ? "导出速通数据" : "Export Speedrun Data";
    }

    public String exportedSuccess() {
        return this == CHINESE ? "已导出速通数据（3 个文件）" : "Exported speedrun data (3 files)";
    }

    public String exporting() {
        return this == CHINESE ? "正在导出速通数据…" : "Exporting speedrun data...";
    }

    public String exportFailed() {
        return this == CHINESE ? "导出失败" : "Export failed";
    }

    public String yes() {
        return this == CHINESE ? "是" : "Yes";
    }

    public String no() {
        return this == CHINESE ? "否" : "No";
    }

    public String summaryTitle() {
        return this == CHINESE ? "速通数据导出" : "Speedrun Data Export";
    }

    public String exportedAt() {
        return this == CHINESE ? "导出时间" : "Exported at";
    }

    public String exportDirectory() {
        return this == CHINESE ? "导出目录" : "Export directory";
    }

    public String timeMode() {
        return this == CHINESE ? "统计模式" : "Time mode";
    }

    public String excludeCheatedRuns() {
        return this == CHINESE ? "排除作弊局" : "Exclude cheated runs";
    }

    public String totalSaves() {
        return this == CHINESE ? "存档总数" : "Total saves";
    }

    public String completedSaves() {
        return this == CHINESE ? "已通关存档" : "Completed saves";
    }

    public String includedInStats() {
        return this == CHINESE ? "纳入当前统计" : "Included in current stats";
    }

    public String averageTime() {
        return this == CHINESE ? "平均用时" : "Average time";
    }

    public String medianTime() {
        return this == CHINESE ? "中位用时" : "Median time";
    }

    public String standardDeviationPopulation() {
        return this == CHINESE ? "标准差(总体)" : "Standard deviation (population)";
    }

    public String variancePopulation() {
        return this == CHINESE ? "方差(总体)" : "Variance (population)";
    }

    public String standardDeviationSample() {
        return this == CHINESE ? "样本标准差" : "Standard deviation (sample)";
    }

    public String varianceSample() {
        return this == CHINESE ? "样本方差" : "Variance (sample)";
    }

    public String fastestRun() {
        return this == CHINESE ? "最快单局" : "Fastest run";
    }

    public String slowestRun() {
        return this == CHINESE ? "最慢单局" : "Slowest run";
    }

    public String detailedData() {
        return this == CHINESE ? "详细数据" : "Detailed data";
    }

    public String summaryFileNote() {
        return this == CHINESE ? "本说明" : "This summary";
    }

    public String csvFileNote() {
        return this == CHINESE ? "所有存档逐行数据（UTF-8 BOM，可直接用 Excel 打开）"
                : "Per-save data (UTF-8 BOM, opens in Excel)";
    }

    public String jsonFileNote() {
        return this == CHINESE ? "汇总与逐局数据（UTF-8 JSON）" : "Summary and per-run data (UTF-8 JSON)";
    }

    public String csvSave() {
        return this == CHINESE ? "存档名" : "Save";
    }

    public String csvCompleted() {
        return this == CHINESE ? "是否通关" : "Completed";
    }

    public String csvIgt() {
        return "IGT";
    }

    public String csvIgtMillis() {
        return this == CHINESE ? "IGT(毫秒)" : "IGT (ms)";
    }

    public String csvRta() {
        return "RTA";
    }

    public String csvRtaMillis() {
        return this == CHINESE ? "RTA(毫秒)" : "RTA (ms)";
    }

    public String csvCheatedBeforeCompletion() {
        return this == CHINESE ? "通关前启用作弊" : "Cheated Before Completion";
    }

    public String csvIncluded() {
        return this == CHINESE ? "计入当前统计" : "Included in Current Stats";
    }
}
