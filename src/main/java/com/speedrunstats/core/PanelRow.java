package com.speedrunstats.core;

/**
 * One row of the on-screen statistics panel. A row has one or two cells.
 */
public final class PanelRow {
    public final String leftLabel;
    public final String leftValue;
    public final int leftColor;
    public final String rightLabel;
    public final String rightValue;
    public final int rightColor;

    public PanelRow(String leftLabel, String leftValue, int leftColor,
                    String rightLabel, String rightValue, int rightColor) {
        this.leftLabel = leftLabel;
        this.leftValue = leftValue;
        this.leftColor = leftColor;
        this.rightLabel = rightLabel;
        this.rightValue = rightValue;
        this.rightColor = rightColor;
    }

    public static PanelRow leftOnly(String label, String value, int color) {
        return new PanelRow(label, value, color, "", "", color);
    }
}
