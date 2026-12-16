package com.speedrunstats.core;

import java.util.List;

/**
 * Immutable statistics for one completed scan. Rendering reads only this object.
 */
public final class StatsSnapshot {
    public final int totalSaves;
    /** All saves that have a SpeedRunIGT result, regardless of the cheats filter. */
    public final int completedSaves;
    /** Completed runs included in the statistics after applying the cheats filter. */
    public final int completedRuns;
    /** Completed runs left out by the cheats filter. */
    public final int excludedRuns;
    public final double meanMillis;
    public final double medianMillis;
    public final double populationStdDevMillis;
    public final double populationVarianceMillisSquared;
    public final double sampleStdDevMillis;
    public final double sampleVarianceMillisSquared;
    public final long fastestMillis;
    public final long slowestMillis;
    public final String fastestSave;
    public final String slowestSave;
    public final boolean usingRta;
    public final Language language;
    public final List<RunRecord> runs;
    public final List<PanelRow> compactRows;
    public final List<PanelRow> detailedRows;
    public final List<HudRow> hudRows;
    public final long generatedAtMillis;

    StatsSnapshot(int totalSaves, int completedSaves, int completedRuns, int excludedRuns,
                  double meanMillis, double medianMillis,
                  double populationStdDevMillis, double populationVarianceMillisSquared,
                  double sampleStdDevMillis, double sampleVarianceMillisSquared,
                  long fastestMillis, long slowestMillis, String fastestSave, String slowestSave,
                  boolean usingRta, Language language, List<RunRecord> runs,
                  List<PanelRow> compactRows,
                  List<PanelRow> detailedRows,
                  List<HudRow> hudRows) {
        this.totalSaves = totalSaves;
        this.completedSaves = completedSaves;
        this.completedRuns = completedRuns;
        this.excludedRuns = excludedRuns;
        this.meanMillis = meanMillis;
        this.medianMillis = medianMillis;
        this.populationStdDevMillis = populationStdDevMillis;
        this.populationVarianceMillisSquared = populationVarianceMillisSquared;
        this.sampleStdDevMillis = sampleStdDevMillis;
        this.sampleVarianceMillisSquared = sampleVarianceMillisSquared;
        this.fastestMillis = fastestMillis;
        this.slowestMillis = slowestMillis;
        this.fastestSave = fastestSave;
        this.slowestSave = slowestSave;
        this.usingRta = usingRta;
        this.language = language == null ? Language.ENGLISH : language;
        this.runs = runs;
        this.compactRows = compactRows;
        this.detailedRows = detailedRows;
        this.hudRows = hudRows;
        this.generatedAtMillis = System.currentTimeMillis();
    }

    public String header() {
        return this.language.header(this.usingRta);
    }

    /**
     * Text shown next to the "Completed" label: included completed runs out of the saves that
     * are not excluded as cheated. Unfinished saves still count toward the total.
     */
    public String countText() {
        return this.completedRuns + " / " + (this.totalSaves - this.excludedRuns);
    }
}
