package com.speedrunstats;

import com.speedrunstats.core.DurationFormat;
import com.speedrunstats.core.Language;
import com.speedrunstats.core.RunRecord;
import com.speedrunstats.core.StatsSnapshot;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_1109;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_3417;
import net.minecraft.class_4587;

/**
 * Detects new personal bests and first-time average milestones and draws a compact top-centre
 * toast with an experience bottle icon. While the toast is visible the HUD is pushed down by
 * the same slide progress, so it returns to its original position after the toast disappears.
 */
public final class PopupManager extends class_332 {
    private static final PopupManager INSTANCE = new PopupManager();
    private static final int[] THRESHOLDS = {60, 45, 30, 20, 15};
    private static final long APPEAR_MILLIS = 1000L;
    private static final long HOLD_MILLIS = 4000L;
    private static final long DISAPPEAR_MILLIS = 1000L;
    private static final long DURATION_MILLIS = APPEAR_MILLIS + HOLD_MILLIS + DISAPPEAR_MILLIS;
    private static final int TOAST_TOP = 4;
    private static final int TOAST_HEIGHT = 28;
    private static final int TOAST_GAP = 4;
    private static final int TOAST_PADDING = 4;
    private static final int TOAST_ICON_SIZE = 16;
    private static final int TOAST_ICON_GAP = 4;
    private static final Deque<Popup> QUEUE = new ArrayDeque<Popup>();
    private static final Map<Boolean, Set<Integer>> ACHIEVED =
            new HashMap<Boolean, Set<Integer>>();
    private static StatsSnapshot lastSnapshot;
    private static Set<String> lastCompleted = new HashSet<String>();
    private static Popup current;

    private PopupManager() {
    }

    public static void update(StatsSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (lastSnapshot == null) {
            baseline(snapshot);
            advance(now);
            return;
        }
        if (snapshot.totalSaves == 0 && snapshot.completedRuns == 0
                && (lastSnapshot.totalSaves > 0 || lastSnapshot.completedRuns > 0)) {
            lastCompleted.clear();
            ACHIEVED.clear();
            QUEUE.clear();
            current = null;
            baseline(snapshot);
            advance(now);
            return;
        }
        Set<String> names = completedNames(snapshot);
        if (!names.equals(lastCompleted)) {
            Set<String> newNames = new HashSet<String>(names);
            newNames.removeAll(lastCompleted);
            if (!newNames.isEmpty()) {
                triggerForNewRuns(snapshot);
            }
            lastCompleted = names;
        }
        lastSnapshot = snapshot;
        advance(now);
    }

    private static void triggerForNewRuns(StatsSnapshot snapshot) {
        Language language = snapshot.language;
        if (lastSnapshot.completedRuns == 0 || snapshot.fastestMillis < lastSnapshot.fastestMillis) {
            String oldTime = lastSnapshot.completedRuns == 0
                    ? "--:--.---" : DurationFormat.formatDuration(lastSnapshot.fastestMillis);
            String newTime = DurationFormat.formatDuration(snapshot.fastestMillis);
            enqueue(language.pbPopupTitle(), oldTime + " → " + newTime);
        }
        Set<Integer> achieved = achievedFor(snapshot.usingRta);
        int chosen = -1;
        for (int threshold : THRESHOLDS) {
            if (!achieved.contains(Integer.valueOf(threshold))
                    && snapshot.meanMillis < threshold * 60000.0D) {
                chosen = threshold;
            }
        }
        if (chosen >= 0) {
            for (int threshold : THRESHOLDS) {
                if (threshold >= chosen) {
                    achieved.add(Integer.valueOf(threshold));
                }
            }
            enqueue(language.averageMilestoneTitle(chosen),
                    language.averageTime() + ": "
                            + DurationFormat.formatDuration(Math.round(snapshot.meanMillis)));
        }
    }

    private static void baseline(StatsSnapshot snapshot) {
        lastSnapshot = snapshot;
        lastCompleted = completedNames(snapshot);
        ACHIEVED.clear();
        for (int i = 0; i < 2; i++) {
            boolean useRta = i == 1;
            Set<Integer> set = new HashSet<Integer>();
            double mean = meanFor(snapshot, useRta);
            for (int threshold : THRESHOLDS) {
                if (mean < threshold * 60000.0D) {
                    set.add(Integer.valueOf(threshold));
                }
            }
            ACHIEVED.put(Boolean.valueOf(useRta), set);
        }
    }

    private static double meanFor(StatsSnapshot snapshot, boolean useRta) {
        if (snapshot.runs.isEmpty()) {
            return Double.POSITIVE_INFINITY;
        }
        long sum = 0L;
        for (RunRecord run : snapshot.runs) {
            sum += useRta ? run.getRtaMillis() : run.getIgtMillis();
        }
        return (double) sum / snapshot.runs.size();
    }

    private static Set<Integer> achievedFor(boolean useRta) {
        Set<Integer> set = ACHIEVED.get(Boolean.valueOf(useRta));
        if (set == null) {
            set = new HashSet<Integer>();
            ACHIEVED.put(Boolean.valueOf(useRta), set);
        }
        return set;
    }

    private static Set<String> completedNames(StatsSnapshot snapshot) {
        Set<String> names = new HashSet<String>();
        for (RunRecord run : snapshot.runs) {
            names.add(run.getSaveName());
        }
        return names;
    }

    private static void enqueue(String title, String subtitle) {
        QUEUE.add(new Popup(title, subtitle));
    }

    private static void advance(long now) {
        if (current != null && now - current.startMillis >= DURATION_MILLIS) {
            current = null;
        }
        if (current == null && !QUEUE.isEmpty()) {
            current = QUEUE.poll();
            current.startMillis = now;
            playSound();
        }
    }

    private static void playSound() {
        class_310 client = class_310.method_1551();
        if (client != null) {
            client.method_1483().method_4873(
                    class_1109.method_4758(class_3417.field_15195, 1.0F));
        }
    }

    public static boolean hasActivePopup() {
        return current != null;
    }

    public static int getHudShift() {
        if (current == null) {
            return 0;
        }
        long elapsed = System.currentTimeMillis() - current.startMillis;
        if (elapsed >= DURATION_MILLIS) {
            return 0;
        }
        return Math.round((TOAST_HEIGHT + TOAST_GAP) * slideProgress(elapsed));
    }

    public static void render(class_4587 matrices, class_327 font, int screenWidth, int screenHeight) {
        if (current != null) {
            INSTANCE.drawCurrent(matrices, font, screenWidth, screenHeight);
        }
    }

    /**
     * Handles local debug commands. Returns true for any message beginning with nrstest so the
     * debug command is never sent to the server.
     */
    public static boolean handleTestCommand(String message) {
        if (message == null) {
            return false;
        }
        String text = message.trim();
        if (text.startsWith("/")) {
            text = text.substring(1).trim();
        }
        if (!text.regionMatches(true, 0, "nrstest", 0, 7)) {
            return false;
        }
        String[] parts = text.split("\\s+");
        if (parts.length >= 2 && "pb".equalsIgnoreCase(parts[1])) {
            StatsManager manager = SpeedrunStatsClient.getStatsManager();
            StatsSnapshot snapshot = manager == null ? null : manager.getSnapshot();
            Language language = snapshot == null ? Language.ENGLISH : snapshot.language;
            String subtitle = "--:--.--- → --:--.---";
            if (snapshot != null && !snapshot.runs.isEmpty()) {
                long[] transition = lastPbTransition(snapshot.runs, snapshot.usingRta);
                if (transition[1] > 0L) {
                    subtitle = (transition[0] > 0L
                            ? DurationFormat.formatDuration(transition[0]) : "--:--.---")
                            + " → " + DurationFormat.formatDuration(transition[1]);
                }
            }
            enqueue(language.pbPopupTitle(), subtitle);
            advance(System.currentTimeMillis());
            return true;
        }
        if (parts.length >= 3 && "avg".equalsIgnoreCase(parts[1])) {
            int minutes;
            try {
                minutes = Integer.parseInt(parts[2]);
            } catch (NumberFormatException exception) {
                return true;
            }
            if (minutes != 15 && minutes != 20 && minutes != 30 && minutes != 45
                    && minutes != 60) {
                return true;
            }
            StatsManager manager = SpeedrunStatsClient.getStatsManager();
            StatsSnapshot snapshot = manager == null ? null : manager.getSnapshot();
            Language language = snapshot == null ? Language.ENGLISH : snapshot.language;
            long mean = snapshot != null && snapshot.completedRuns > 0
                    ? Math.round(snapshot.meanMillis)
                    : (long) minutes * 60000L;
            enqueue(language.averageMilestoneTitle(minutes),
                    language.averageTime() + ": " + DurationFormat.formatDuration(mean));
            advance(System.currentTimeMillis());
            return true;
        }
        return true;
    }

    /**
     * Returns the most recent real PB transition as {previous PB, new PB}. A missing previous
     * PB is reported as -1.
     */
    private static long[] lastPbTransition(List<RunRecord> runs, boolean useRta) {
        List<RunRecord> ordered = new ArrayList<RunRecord>(runs);
        Collections.sort(ordered, new Comparator<RunRecord>() {
            @Override
            public int compare(RunRecord left, RunRecord right) {
                return Long.compare(left.getCompletedAtMillis(), right.getCompletedAtMillis());
            }
        });
        long best = Long.MAX_VALUE;
        long previous = -1L;
        long current = -1L;
        for (RunRecord run : ordered) {
            long time = run.timeMillis(useRta);
            if (time <= 0L) {
                continue;
            }
            if (time < best) {
                previous = best == Long.MAX_VALUE ? -1L : best;
                current = time;
                best = time;
            }
        }
        return new long[] {previous, current};
    }

    private void drawCurrent(class_4587 matrices, class_327 font, int screenWidth, int screenHeight) {
        long elapsed = System.currentTimeMillis() - current.startMillis;
        if (elapsed < 0) {
            elapsed = 0;
        }
        if (elapsed >= DURATION_MILLIS) {
            return;
        }
        float progress = slideProgress(elapsed);
        int titleWidth = font.method_1727(current.title);
        int subtitleWidth = font.method_1727(current.subtitle);
        int textWidth = Math.max(titleWidth, subtitleWidth);
        int width = TOAST_PADDING * 2 + TOAST_ICON_SIZE + TOAST_ICON_GAP + textWidth;
        int x = (screenWidth - width) / 2;
        int y = TOAST_TOP - Math.round((TOAST_HEIGHT + TOAST_GAP) * (1.0F - progress));
        if (y + TOAST_HEIGHT <= 0) {
            return;
        }
        method_25294(matrices, x, y, x + width, y + TOAST_HEIGHT, 0xA0000000);
        class_310 client = class_310.method_1551();
        if (client != null) {
            client.method_1480().method_4010(new class_1799(class_1802.field_8287),
                    x + TOAST_PADDING, y + (TOAST_HEIGHT - TOAST_ICON_SIZE) / 2);
        }
        int textX = x + TOAST_PADDING + TOAST_ICON_SIZE + TOAST_ICON_GAP;
        method_25303(matrices, font, current.title, textX, y + 5, 0xFFFFD700);
        method_25303(matrices, font, current.subtitle, textX, y + 15, 0xFFFFFFFF);
    }

    private static float slideProgress(long elapsed) {
        if (elapsed < 0) {
            return 0.0F;
        }
        if (elapsed < APPEAR_MILLIS) {
            return easeOut((float) elapsed / (float) APPEAR_MILLIS);
        }
        if (elapsed < APPEAR_MILLIS + HOLD_MILLIS) {
            return 1.0F;
        }
        if (elapsed < DURATION_MILLIS) {
            return 1.0F - easeIn((float) (elapsed - APPEAR_MILLIS - HOLD_MILLIS)
                    / (float) DISAPPEAR_MILLIS);
        }
        return 0.0F;
    }

    private static float easeOut(float value) {
        float inverse = 1.0F - value;
        return 1.0F - inverse * inverse * inverse;
    }

    private static float easeIn(float value) {
        return value * value * value;
    }

    private static final class Popup {
        private final String title;
        private final String subtitle;
        private long startMillis;

        private Popup(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
        }
    }
}
