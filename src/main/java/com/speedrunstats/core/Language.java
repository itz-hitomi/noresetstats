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
        return this == CHINESE ? "已导出速通数据（4 个文件）" : "Exported speedrun data (4 files)";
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

    public String htmlFileNote() {
        return this == CHINESE ? "HTML 报告（可在浏览器打开）" : "HTML report (opens in a browser)";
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

    public String newWorldBlockedTitle() {
        return this == CHINESE ? "存在未通关存档" : "Unfinished save found";
    }

    public String newWorldBlockedMessage() {
        return this == CHINESE
                ? "当前仍有未通关的存档。\n按 NoReset 规则应先通关它；\n如果仍然创建新的非作弊世界，\n未通关记录会保留在统计中。"
                : "An unfinished save still exists.\nUnder NoReset rules, complete it first.\nIf you create a new world anyway,\nthe unfinished record stays in the statistics.";
    }

    public String deleteUnfinishedTitle() {
        return this == CHINESE ? "删除未通关存档？" : "Delete unfinished save?";
    }

    public String deleteUnfinishedMessage(String saveName) {
        return this == CHINESE
                ? "存档「" + saveName + "」尚未通关。\n继续将破坏 NoReset 规则：\n所有存档和统计都会清空，从 0 开始。"
                : "Save \"" + saveName + "\" is unfinished.\nContinuing breaks the NoReset rules:\nall saves and statistics will be wiped;\nyou restart from zero.";
    }

    public String cancel() {
        return this == CHINESE ? "取消" : "Cancel";
    }

    public String deleteEverything() {
        return this == CHINESE ? "清空全部数据" : "Delete everything";
    }

    public String createAnyway() {
        return this == CHINESE ? "仍然创建" : "Create anyway";
    }

    public String lanCheatsLocked() {
        return this == CHINESE ? "允许作弊：锁定" : "Allow Cheats: locked";
    }

    public String titlePanelClickHint() {
        return this == CHINESE ? "左键进入存档" : "Left-click to enter save";
    }

    public String cleanupWorldsButton() {
        return this == CHINESE ? "清理" : "Clean";
    }

    public String worldCleanupTitle() {
        return this == CHINESE ? "清理世界" : "Clean up worlds";
    }

    public String worldCleanupMessage() {
        return this == CHINESE
                ? "将保留：未通关存档、PB、最差存档和最近 10 个已通关存档。\n其他世界文件夹会被删除。\n统计归档和 evidence 会保留。"
                : "Keeps: unfinished saves, PB, slowest save,\nand the latest 10 completed saves.\nOther world folders are deleted.\nThe archive and evidence are kept.";
    }

    public String worldCleanupConfirm() {
        return this == CHINESE ? "清理世界" : "Clean worlds";
    }

    public String worldCleanupProgress() {
        return this == CHINESE ? "正在清理世界…" : "Cleaning up worlds...";
    }

    public String worldCleanupDone(int deleted, int kept) {
        return this == CHINESE
                ? "已删除 " + deleted + " 个世界，保留 " + kept + " 个。"
                : "Deleted " + deleted + " worlds; kept " + kept + ".";
    }

    public String worldCleanupFailed() {
        return this == CHINESE ? "清理失败，请查看日志。" : "Cleanup failed; see the log.";
    }

    public String pbPopupTitle() {
        return this == CHINESE ? "个人最佳纪录！" : "New personal best!";
    }

    public String averageMilestoneTitle(int minutes) {
        if (minutes == 60) {
            return this == CHINESE ? "平均时间首次低于 1 小时！" : "Average first under 1 hour!";
        }
        return this == CHINESE
                ? "平均时间首次低于 " + minutes + " 分钟！"
                : "Average first under " + minutes + " min!";
    }

    public String back() {
        return this == CHINESE ? "返回" : "Back";
    }

    public String backToTitle() {
        return this == CHINESE ? "返回标题画面" : "Back to title screen";
    }

    public String wipeTitle() {
        return this == CHINESE ? "正在清空全部数据" : "Wiping all data";
    }

    public String wipeProgress() {
        return this == CHINESE ? "正在删除所有存档和统计数据…" : "Deleting all saves and statistics...";
    }

    public String wipeDone() {
        return this == CHINESE ? "所有存档和统计数据已清空。" : "All saves and statistics were deleted.";
    }

    public String wipeFailed() {
        return this == CHINESE
                ? "无法清空所有数据。\n请关闭占用文件的程序后重试。"
                : "Could not delete all data.\nClose programs that may be using the files and try again.";
    }
}
