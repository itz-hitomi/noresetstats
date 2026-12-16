package com.speedrunstats.core;

/**
 * One save folder. A save without a SpeedRunIGT result is still listed, with no run attached.
 */
public final class SaveEntry {
    private final String saveName;
    private final RunRecord run;
    private final boolean cheated;

    public SaveEntry(String saveName, RunRecord run) {
        this(saveName, run, run != null && run.isCheated());
    }

    public SaveEntry(String saveName, RunRecord run, boolean cheated) {
        this.saveName = saveName;
        this.run = run;
        this.cheated = cheated;
    }

    public String getSaveName() {
        return this.saveName;
    }

    public boolean isCompleted() {
        return this.run != null;
    }

    /**
     * @return the latest completed run, or {@code null} when the save has no result.
     */
    public RunRecord getRun() {
        return this.run;
    }

    /**
     * Whether cheats were enabled before the first credits event. This is known for unfinished
     * saves too, so a world created with cheats enabled can be discarded immediately.
     */
    public boolean isCheated() {
        return this.cheated;
    }
}
