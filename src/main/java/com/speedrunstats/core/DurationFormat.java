package com.speedrunstats.core;

import java.util.Locale;

/**
 * Formats run times for display.
 */
public final class DurationFormat {
    private DurationFormat() {
    }

    /**
     * 22:09.630 for runs under one hour, 1:08:40.069 for longer runs.
     */
    public static String formatDuration(long millis) {
        if (millis < 0L) {
            return "--:--.---";
        }
        long totalSeconds = millis / 1000L;
        int displayMillis = (int) (millis % 1000L);
        long seconds = totalSeconds % 60L;
        long totalMinutes = totalSeconds / 60L;
        long minutes = totalMinutes % 60L;
        long hours = totalMinutes / 60L;
        if (hours > 0L) {
            return String.format(Locale.ROOT, "%d:%02d:%02d.%03d", hours, minutes, seconds, displayMillis);
        }
        return String.format(Locale.ROOT, "%02d:%02d.%03d", totalMinutes, seconds, displayMillis);
    }

    /**
     * Variance is expressed in seconds squared.
     */
    public static String formatVarianceSecondsSquared(double varianceMillisSquared) {
        return String.format(Locale.ROOT, "%.2f s\u00B2", varianceMillisSquared / 1_000_000.0D);
    }

}
