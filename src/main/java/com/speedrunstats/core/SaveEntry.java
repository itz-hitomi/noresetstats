package com.speedrunstats.core;

/**
 * One save folder. A save without a SpeedRunIGT result is still listed, with no run attached.
 */
public final class SaveEntry {
    private final String saveName;
    private final RunRecord run;

    public SaveEntry(String saveName, RunRecord run) {
        this.saveName = saveName;
        this.run = run;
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
}
