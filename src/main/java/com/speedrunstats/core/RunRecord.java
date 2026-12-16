package com.speedrunstats.core;

/**
 * One completed run, read from a save's SpeedRunIGT folder.
 */
public final class RunRecord {
    private final String saveName;
    private final long igtMillis;
    private final long rtaMillis;
    private final boolean cheated;
    private final long completedAtMillis;

    public RunRecord(String saveName, long igtMillis, long rtaMillis, boolean cheated,
                     long completedAtMillis) {
        this.saveName = saveName;
        this.igtMillis = igtMillis;
        this.rtaMillis = rtaMillis;
        this.cheated = cheated;
        this.completedAtMillis = completedAtMillis;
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

    /**
     * Completion timestamp in epoch milliseconds, or {@code 0} when it is unknown. Older logs
     * without a Run Date line fall back to the result log's modification time.
     */
    public long getCompletedAtMillis() {
        return this.completedAtMillis;
    }

    public long timeMillis(boolean useRta) {
        return useRta ? this.rtaMillis : this.igtMillis;
    }
}
