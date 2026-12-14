package com.speedrunstats.core;

/**
 * One label/value cell of the compact in-game HUD strip.
 */
public final class HudCell {
    public final String label;
    public final String value;
    public final int valueColor;

    public HudCell(String label, String value, int valueColor) {
        this.label = label;
        this.value = value;
        this.valueColor = valueColor;
    }
}
