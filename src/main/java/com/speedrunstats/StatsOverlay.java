package com.speedrunstats;

import com.speedrunstats.core.HudCell;
import com.speedrunstats.core.HudRow;
import com.speedrunstats.core.PanelRow;
import com.speedrunstats.core.StatsSnapshot;
import com.speedrunstats.core.UiColors;
import java.util.List;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_4587;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;

/**
 * Draws the title-screen statistics panel and the compact, top-centre in-game strip.
 *
 * <p>The in-game strip has a fixed, unscaled size and a fixed top-centre position. It is
 * rendered before the vanilla HUD, so F3 debug text is always drawn on top of it. Turning the
 * camera therefore never changes its size.</p>
 */
public final class StatsOverlay extends class_332 {
    private static final Logger LOGGER = LogManager.getLogger("noresetstats");
    private static final StatsOverlay INSTANCE = new StatsOverlay();

    // Title panel geometry (unchanged; title_x/title_y are its top-left corner).
    private static final int PADDING = 4;
    private static final int LINE_HEIGHT = 10;
    private static final int CELL_GAP = 4;
    private static final int COLUMN_GAP = 10;
    private static final int SEPARATOR_OFFSET = PADDING + 11;
    private static final int ROWS_OFFSET = PADDING + 14;

    // Compact top-centre HUD strip geometry.
    private static final int HUD_PADDING = 3;
    private static final int HUD_LINE_HEIGHT = 10;
    private static final int HUD_CELL_GAP = 3;
    private static final int HUD_COLUMN_GAP = 6;
    private static final int HUD_HEADER_GAP = 8;
    private static final int HUD_ROWS_OFFSET = HUD_PADDING + HUD_LINE_HEIGHT;

    private static final int BACKGROUND_RGB = 0x0A0A0A;
    private static final int FEEDBACK_LINE_COUNT = 2;

    private static boolean f9WasDown;
    private static long lastErrorLogMillis;

    private StatsOverlay() {
    }

    public static void render(class_4587 matrices, boolean titleScreen) {
        try {
            renderInternal(matrices, titleScreen);
        } catch (RuntimeException exception) {
            long now = System.currentTimeMillis();
            if (now - lastErrorLogMillis > 30000L) {
                lastErrorLogMillis = now;
                LOGGER.error("Could not render the speedrun statistics overlay", exception);
            }
        }
    }

    private static void renderInternal(class_4587 matrices, boolean titleScreen) {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (config == null || manager == null) {
            return;
        }
        class_310 client = class_310.method_1551();
        if (client == null) {
            return;
        }

        if (!titleScreen) {
            if (!config.showInHud) {
                return;
            }
            if (!class_310.method_1498()) {
                return;
            }
        }

        class_327 font = client.field_1772;
        int screenWidth = client.method_22683().method_4486();
        int screenHeight = client.method_22683().method_4502();

        if (titleScreen) {
            updateToggleKey(client, config);
            int panelBottom = -1;
            if (config.showOnTitle) {
                StatsSnapshot snapshot = manager.getSnapshot();
                if (snapshot != null) {
                    List<PanelRow> rows = config.detailed ? snapshot.detailedRows : snapshot.compactRows;
                    Layout layout = measure(font, snapshot.header(), rows);
                    if (config.detailed && layout.width > screenWidth - 2 * Math.max(0, config.titleX)) {
                        rows = snapshot.compactRows;
                        layout = measure(font, snapshot.header(), rows);
                    }
                    int x = clamp(config.titleX, 0, Math.max(0, screenWidth - layout.width));
                    int y = clamp(config.titleY, 0, Math.max(0, screenHeight - layout.height));
                    INSTANCE.drawPanel(matrices, font, snapshot.header(), rows, layout, x, y,
                            config.backgroundAlpha);
                    panelBottom = y + layout.height;
                }
            }
            INSTANCE.drawExportFeedback(matrices, font, config, screenWidth, screenHeight, panelBottom);
            return;
        }

        StatsSnapshot snapshot = manager.getSnapshot();
        if (snapshot == null) {
            return;
        }

        INSTANCE.drawHudBanner(matrices, font, config, snapshot, screenWidth, screenHeight);
    }

    private static void updateToggleKey(class_310 client, ClientConfig config) {
        long windowHandle = client.method_22683().method_4490();
        boolean isDown = GLFW.glfwGetKey(windowHandle, GLFW.GLFW_KEY_F9) == GLFW.GLFW_PRESS;
        if (isDown && !f9WasDown) {
            config.detailed = !config.detailed;
            config.save();
        }
        f9WasDown = isDown;
    }

    private static Layout measure(class_327 font, String header, List<PanelRow> rows) {
        int labelLeftWidth = 0;
        int valueLeftWidth = 0;
        int labelRightWidth = 0;
        int valueRightWidth = 0;
        boolean hasRightColumn = false;
        for (PanelRow row : rows) {
            labelLeftWidth = Math.max(labelLeftWidth, font.method_1727(row.leftLabel));
            valueLeftWidth = Math.max(valueLeftWidth, font.method_1727(row.leftValue));
            if (row.rightLabel.length() > 0) {
                hasRightColumn = true;
                labelRightWidth = Math.max(labelRightWidth, font.method_1727(row.rightLabel));
                valueRightWidth = Math.max(valueRightWidth, font.method_1727(row.rightValue));
            }
        }
        int leftWidth = labelLeftWidth + CELL_GAP + valueLeftWidth;
        int rightWidth = labelRightWidth + CELL_GAP + valueRightWidth;
        int contentWidth = leftWidth + (hasRightColumn ? COLUMN_GAP + rightWidth : 0);
        int headerWidth = font.method_1727(header);
        Layout layout = new Layout();
        layout.width = Math.max(contentWidth, headerWidth) + PADDING * 2;
        layout.height = ROWS_OFFSET + rows.size() * LINE_HEIGHT + PADDING - 1;
        layout.labelLeftWidth = labelLeftWidth;
        layout.labelRightWidth = labelRightWidth;
        layout.leftWidth = leftWidth;
        layout.hasRightColumn = hasRightColumn;
        return layout;
    }

    private static HudLayout measureHud(class_327 font, String header, String countLabel,
                                        String countText, List<HudRow> rows) {
        int columns = 0;
        for (HudRow row : rows) {
            columns = Math.max(columns, row.cells.size());
        }
        int[] labelWidths = new int[columns];
        int[] valueWidths = new int[columns];
        for (HudRow row : rows) {
            for (int i = 0; i < row.cells.size(); i++) {
                HudCell cell = row.cells.get(i);
                labelWidths[i] = Math.max(labelWidths[i], font.method_1727(cell.label));
                valueWidths[i] = Math.max(valueWidths[i], font.method_1727(cell.value));
            }
        }

        int[] columnWidths = new int[columns];
        int tableWidth = 0;
        for (int i = 0; i < columns; i++) {
            columnWidths[i] = labelWidths[i] + HUD_CELL_GAP + valueWidths[i];
            tableWidth += columnWidths[i];
            if (i + 1 < columns) {
                tableWidth += HUD_COLUMN_GAP;
            }
        }

        int titleWidth = font.method_1727(header);
        int countLabelWidth = font.method_1727(countLabel);
        int headerWidth = titleWidth + HUD_HEADER_GAP + countLabelWidth + HUD_CELL_GAP
                + font.method_1727(countText);

        HudLayout layout = new HudLayout();
        layout.width = Math.max(tableWidth, headerWidth) + HUD_PADDING * 2;
        layout.height = HUD_ROWS_OFFSET + rows.size() * HUD_LINE_HEIGHT + HUD_PADDING - 1;
        layout.columns = columns;
        layout.labelWidths = labelWidths;
        layout.valueWidths = valueWidths;
        layout.columnWidths = columnWidths;
        layout.titleWidth = titleWidth;
        layout.countLabelWidth = countLabelWidth;
        return layout;
    }

    private void drawPanel(class_4587 matrices, class_327 font, String header, List<PanelRow> rows,
                           Layout layout, int x, int y, int backgroundAlpha) {
        if (backgroundAlpha > 0) {
            int backgroundColor = ((backgroundAlpha & 0xFF) << 24) | BACKGROUND_RGB;
            method_25294(matrices, x, y, x + layout.width, y + layout.height, backgroundColor);
        }
        method_25294(matrices, x, y, x + layout.width, y + 1, 0xFFFFD700);
        method_25294(matrices, x + PADDING, y + SEPARATOR_OFFSET, x + layout.width - PADDING,
                y + SEPARATOR_OFFSET + 1, 0x55AAAAAA);

        method_25303(matrices, font, header, x + PADDING, y + PADDING, UiColors.GOLD);

        int leftLabelX = x + PADDING;
        int leftValueX = leftLabelX + layout.labelLeftWidth + CELL_GAP;
        int rightColumnX = leftLabelX + layout.leftWidth + COLUMN_GAP;
        int rightLabelX = rightColumnX;
        int rightValueX = rightLabelX + layout.labelRightWidth + CELL_GAP;

        int rowY = y + ROWS_OFFSET;
        for (PanelRow row : rows) {
            if (row.leftLabel.length() > 0) {
                method_25303(matrices, font, row.leftLabel, leftLabelX, rowY, UiColors.LABEL);
            }
            method_25303(matrices, font, row.leftValue, leftValueX, rowY, row.leftColor);
            if (layout.hasRightColumn && row.rightLabel.length() > 0) {
                method_25303(matrices, font, row.rightLabel, rightLabelX, rowY, UiColors.LABEL);
                method_25303(matrices, font, row.rightValue, rightValueX, rowY, row.rightColor);
            }
            rowY += LINE_HEIGHT;
        }
    }

    private void drawHudBanner(class_4587 matrices, class_327 font, ClientConfig config,
                               StatsSnapshot snapshot, int screenWidth, int screenHeight) {
        String header = snapshot.header();
        String countLabel = "通关";
        String countText = snapshot.completedRuns + " / " + snapshot.totalSaves;
        List<HudRow> rows = snapshot.hudRows;
        HudLayout layout = measureHud(font, header, countLabel, countText, rows);

        int drawWidth = layout.width;
        int drawHeight = layout.height;

        int x = (screenWidth - drawWidth) / 2 + config.hudX;
        x = clamp(x, 0, Math.max(0, screenWidth - drawWidth));
        int y = Math.max(0, config.hudY);
        if (y + drawHeight > screenHeight) {
            y = Math.max(0, screenHeight - drawHeight);
        }

        matrices.method_22903();
        matrices.method_22904((double) x, (double) y, 0.0D);
        INSTANCE.drawHudPanel(matrices, font, header, countLabel, countText, rows, layout,
                config.backgroundAlpha);
        matrices.method_22909();
    }

    private void drawHudPanel(class_4587 matrices, class_327 font, String header, String countLabel,
                              String countText, List<HudRow> rows, HudLayout layout,
                              int backgroundAlpha) {
        if (backgroundAlpha > 0) {
            int backgroundColor = ((backgroundAlpha & 0xFF) << 24) | BACKGROUND_RGB;
            method_25294(matrices, 0, 0, layout.width, layout.height, backgroundColor);
        }
        method_25294(matrices, 0, 0, layout.width, 1, 0xFFFFD700);

        method_25303(matrices, font, header, HUD_PADDING, HUD_PADDING, UiColors.GOLD);
        int countLabelX = HUD_PADDING + layout.titleWidth + HUD_HEADER_GAP;
        method_25303(matrices, font, countLabel, countLabelX, HUD_PADDING, UiColors.LABEL);
        int countValueX = countLabelX + layout.countLabelWidth + HUD_CELL_GAP;
        method_25303(matrices, font, countText, countValueX, HUD_PADDING, UiColors.COUNT);

        int rowY = HUD_ROWS_OFFSET;
        for (HudRow row : rows) {
            int cellX = HUD_PADDING;
            for (int i = 0; i < layout.columns; i++) {
                if (i < row.cells.size()) {
                    HudCell cell = row.cells.get(i);
                    if (cell.label.length() > 0) {
                        method_25303(matrices, font, cell.label, cellX, rowY, UiColors.LABEL);
                    }
                    int valueX = cellX + layout.labelWidths[i] + HUD_CELL_GAP;
                    method_25303(matrices, font, cell.value, valueX, rowY, cell.valueColor);
                }
                cellX += layout.columnWidths[i];
                if (i + 1 < layout.columns) {
                    cellX += HUD_COLUMN_GAP;
                }
            }
            rowY += HUD_LINE_HEIGHT;
        }
    }

    private void drawExportFeedback(class_4587 matrices, class_327 font, ClientConfig config,
                                    int screenWidth, int screenHeight, int panelBottom) {
        SpeedrunStatsExporter.Feedback feedback = SpeedrunStatsExporter.getLastFeedback();
        if (feedback == null || System.currentTimeMillis() > feedback.expiresAtMillis) {
            return;
        }

        int configuredX = Math.max(0, config.titleX);
        int maxTextWidth = Math.max(40, screenWidth - 2 * configuredX - PADDING * 2 - 2);
        String line1 = trimToWidth(font, feedback.line1, maxTextWidth);
        String line2 = trimToWidth(font, feedback.line2, maxTextWidth);
        int boxWidth = Math.max(font.method_1727(line1), font.method_1727(line2)) + PADDING * 2;
        int boxHeight = PADDING * 2 + LINE_HEIGHT * FEEDBACK_LINE_COUNT - 1;
        int x = clamp(configuredX, 0, Math.max(0, screenWidth - boxWidth));
        int y = panelBottom >= 0 ? panelBottom + 4 : config.titleY;
        y = clamp(y, 0, Math.max(0, screenHeight - boxHeight));

        if (config.backgroundAlpha > 0) {
            int backgroundColor = ((config.backgroundAlpha & 0xFF) << 24) | BACKGROUND_RGB;
            method_25294(matrices, x, y, x + boxWidth, y + boxHeight, backgroundColor);
        }
        int accentColor = feedback.success ? UiColors.FASTEST : UiColors.SLOWEST;
        method_25294(matrices, x, y, x + boxWidth, y + 1, 0xFF000000 | accentColor);
        method_25303(matrices, font, line1, x + PADDING, y + PADDING, accentColor);
        method_25303(matrices, font, line2, x + PADDING, y + PADDING + LINE_HEIGHT, UiColors.NAME);
    }

    private static String trimToWidth(class_327 font, String text, int maxWidth) {
        if (text == null) {
            return "";
        }
        if (maxWidth <= 0) {
            return "";
        }
        if (font.method_1727(text) <= maxWidth) {
            return text;
        }
        String suffix = "...";
        int end = text.length();
        while (end > 0 && font.method_1727(text.substring(0, end) + suffix) > maxWidth) {
            end--;
        }
        return text.substring(0, end) + suffix;
    }

    private static int clamp(int value, int minimum, int maximum) {
        if (maximum < minimum) {
            return minimum;
        }
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static final class Layout {
        int width;
        int height;
        int labelLeftWidth;
        int labelRightWidth;
        int leftWidth;
        boolean hasRightColumn;
    }

    private static final class HudLayout {
        int width;
        int height;
        int columns;
        int[] labelWidths;
        int[] valueWidths;
        int[] columnWidths;
        int titleWidth;
        int countLabelWidth;
    }
}
