package com.speedrunstats.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Calculates the aggregate statistics shown by the mod.
 *
 * <p>Variance is the population variance (divide by N) because the saves form the complete
 * data set being described. The sample variance (divide by N-1) is also retained for callers
 * that need it, but is not shown in the compact overlay.</p>
 */
public final class StatsCalculator {
    private StatsCalculator() {
    }

    public static StatsSnapshot compute(List<RunRecord> runs, int totalSaves, boolean useRta) {
        List<RunRecord> safeRuns = runs == null ? Collections.<RunRecord>emptyList() : runs;
        int count = safeRuns.size();

        double[] values = new double[count];
        long sum = 0L;
        long fastest = Long.MAX_VALUE;
        long slowest = Long.MIN_VALUE;
        String fastestSave = "";
        String slowestSave = "";
        for (int i = 0; i < count; i++) {
            RunRecord run = safeRuns.get(i);
            long value = run.timeMillis(useRta);
            values[i] = value;
            sum += value;
            if (value < fastest) {
                fastest = value;
                fastestSave = run.getSaveName();
            }
            if (value > slowest) {
                slowest = value;
                slowestSave = run.getSaveName();
            }
        }
        if (count == 0) {
            fastest = -1L;
            slowest = -1L;
        }

        double mean = count == 0 ? 0.0D : (double) sum / (double) count;
        double sumSquaredDifferences = 0.0D;
        for (int i = 0; i < count; i++) {
            double difference = values[i] - mean;
            sumSquaredDifferences += difference * difference;
        }
        double populationVariance = count == 0 ? 0.0D : sumSquaredDifferences / (double) count;
        double sampleVariance = count <= 1 ? 0.0D : sumSquaredDifferences / (double) (count - 1);
        double populationStdDev = Math.sqrt(populationVariance);
        double sampleStdDev = Math.sqrt(sampleVariance);

        Arrays.sort(values);
        double median = 0.0D;
        if (count > 0) {
            if ((count & 1) == 1) {
                median = values[count / 2];
            } else {
                median = (values[count / 2 - 1] + values[count / 2]) / 2.0D;
            }
        }

        String meanText = formatStat(mean, count);
        String medianText = formatStat(median, count);
        String stdDevText = count == 0 ? "--:--.---" : DurationFormat.formatDuration(Math.round(populationStdDev));
        String varianceText = count == 0 ? "--" : DurationFormat.formatVarianceSecondsSquared(populationVariance);
        String fastestText = count == 0 ? "--:--.---" : DurationFormat.formatDuration(fastest);
        String slowestText = count == 0 ? "--:--.---" : DurationFormat.formatDuration(slowest);

        List<PanelRow> compact = new ArrayList<PanelRow>(4);
        compact.add(PanelRow.leftOnly("已通关", count + " / " + totalSaves, UiColors.COUNT));
        compact.add(new PanelRow(
                "平均", meanText, UiColors.VALUE,
                "中位", medianText, UiColors.VALUE));
        compact.add(new PanelRow(
                "标准差", stdDevText, UiColors.VALUE,
                "方差", varianceText, UiColors.VALUE));
        compact.add(new PanelRow(
                "最快", fastestText,
                count == 0 ? UiColors.DIM : UiColors.FASTEST,
                "最慢", slowestText,
                count == 0 ? UiColors.DIM : UiColors.SLOWEST));

        List<PanelRow> detailed = new ArrayList<PanelRow>(compact);
        if (count > 0) {
            detailed.add(PanelRow.leftOnly("最快存档", fastestSave, UiColors.NAME));
            detailed.add(PanelRow.leftOnly("最慢存档", slowestSave, UiColors.NAME));
        }

        List<HudRow> hudRows = new ArrayList<HudRow>(2);
        hudRows.add(new HudRow(
                new HudCell("Avg", meanText, UiColors.VALUE),
                new HudCell("Mdn", medianText, UiColors.VALUE)));
        hudRows.add(new HudRow(
                new HudCell("SD", stdDevText, UiColors.VALUE),
                new HudCell("PB", fastestText, count == 0 ? UiColors.DIM : UiColors.FASTEST)));

        return new StatsSnapshot(
                totalSaves, count, mean, median, populationStdDev, populationVariance,
                sampleStdDev, sampleVariance, fastest, slowest, fastestSave, slowestSave, useRta,
                Collections.unmodifiableList(compact), Collections.unmodifiableList(detailed),
                Collections.unmodifiableList(hudRows));
    }

    private static String formatStat(double millis, int count) {
        return count == 0 ? "--:--.---" : DurationFormat.formatDuration(Math.round(millis));
    }
}
