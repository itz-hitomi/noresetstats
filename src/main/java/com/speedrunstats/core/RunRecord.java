package com.speedrunstats.core;

/**
 * One completed run, read from a save's SpeedRunIGT folder.
 */
public final class RunRecord {
    private final String saveName;
    private final long igtMillis;
    private final long rtaMillis;
    private final boolean cheated;

    public RunRecord(String saveName, long igtMillis, long rtaMillis, boolean cheated) {
        this.saveName = saveName;
        this.igtMillis = igtMillis;
        this.rtaMillis = rtaMillis;
        this.cheated = cheated;
    }

    public String getSaveName() {
        return this.saveName;
    }

    public long getIgtMillis() {
        return this.igtMillis;
    }

    public long getRtaMillis() {
        return this.rtaMillis;
    }

    public boolean isCheated() {
        return this.cheated;
    }

    public long timeMillis(boolean useRta) {
        return useRta ? this.rtaMillis : this.igtMillis;
    }
}
