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

    /**
     * @param runs all completed runs; runs with cheats enabled before completion are always
     *             left out of the statistics
     */
    public static StatsSnapshot compute(List<RunRecord> runs, int totalSaves, boolean useRta,
                                        Language language) {
        Language textLanguage = language == null ? Language.ENGLISH : language;
        List<RunRecord> safeRuns = runs == null ? Collections.<RunRecord>emptyList() : runs;

        List<RunRecord> included = new ArrayList<RunRecord>(safeRuns.size());
        for (RunRecord run : safeRuns) {
            if (run != null && !run.isCheated()) {
                included.add(run);
            }
        }
        int completedSaves = safeRuns.size();
        int count = included.size();
        int excludedRuns = completedSaves - count;

        double[] values = new double[count];
        long sum = 0L;
        long fastest = Long.MAX_VALUE;
        long slowest = Long.MIN_VALUE;
        String fastestSave = "";
        String slowestSave = "";
        for (int i = 0; i < count; i++) {
            RunRecord run = included.get(i);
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

        List<PanelRow> compact = new ArrayList<PanelRow>(3);
        compact.add(new PanelRow(
                textLanguage.average(), meanText, UiColors.VALUE,
                textLanguage.median(), medianText, UiColors.VALUE));
        compact.add(new PanelRow(
                textLanguage.standardDeviation(), stdDevText, UiColors.VALUE,
                textLanguage.variance(), varianceText, UiColors.VALUE));
        compact.add(new PanelRow(
                textLanguage.fastest(), fastestText,
                count == 0 ? UiColors.DIM : UiColors.FASTEST,
                textLanguage.slowest(), slowestText,
                count == 0 ? UiColors.DIM : UiColors.SLOWEST));

        List<PanelRow> detailed = new ArrayList<PanelRow>(compact);
        if (count > 0) {
            detailed.add(PanelRow.leftOnly(textLanguage.fastestSave(), fastestSave, UiColors.NAME));
            detailed.add(PanelRow.leftOnly(textLanguage.slowestSave(), slowestSave, UiColors.NAME));
        }

        List<HudRow> hudRows = new ArrayList<HudRow>(2);
        hudRows.add(new HudRow(
                new HudCell(textLanguage.average(), meanText, UiColors.VALUE),
                new HudCell(textLanguage.median(), medianText, UiColors.VALUE)));
        hudRows.add(new HudRow(
                new HudCell(textLanguage.standardDeviation(), stdDevText, UiColors.VALUE),
                new HudCell(textLanguage.fastest(), fastestText, count == 0 ? UiColors.DIM : UiColors.FASTEST)));

        return new StatsSnapshot(
                totalSaves, completedSaves, count, excludedRuns,
                mean, median, populationStdDev, populationVariance,
                sampleStdDev, sampleVariance, fastest, slowest, fastestSave, slowestSave, useRta,
                textLanguage, Collections.unmodifiableList(runs),
                Collections.unmodifiableList(compact),
                Collections.unmodifiableList(detailed), Collections.unmodifiableList(hudRows));
    }

    private static String formatStat(double millis, int count) {
        return count == 0 ? "--:--.---" : DurationFormat.formatDuration(Math.round(millis));
    }
}
