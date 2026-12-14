package com.speedrunstats.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * One row of the compact in-game HUD strip. Rows are aligned as columns by the renderer.
 */
public final class HudRow {
    public final List<HudCell> cells;

    public HudRow(HudCell... cells) {
        this.cells = Collections.unmodifiableList(Arrays.asList(cells));
    }
}
