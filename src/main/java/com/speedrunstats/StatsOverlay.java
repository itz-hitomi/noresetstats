package com.speedrunstats;

import com.speedrunstats.core.HudCell;
import com.speedrunstats.core.HudRow;
import com.speedrunstats.core.PanelRow;
import com.speedrunstats.core.StatsSnapshot;
import com.speedrunstats.core.UiColors;
import com.speedrunstats.mixin.BossBarHudAccessor;
import java.util.List;
import java.util.Map;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_337;
import net.minecraft.class_4587;
import net.minecraft.class_2588;
import net.minecraft.class_424;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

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
    private static final int HEADER_GAP = 8;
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
    private static final int BOSS_BAR_TOP = 12;
    private static final int BOSS_BAR_STEP = 19;
    private static final int BOSS_BAR_HEIGHT = 5;
    private static final int BOSS_BAR_MARGIN = 4;

    private static long lastErrorLogMillis;
    private static ClickRegion fastestClickRegion;
    private static ClickRegion slowestClickRegion;

    private StatsOverlay() {
    }

    public static void render(class_4587 matrices, boolean titleScreen) {
        render(matrices, titleScreen, Integer.MIN_VALUE, Integer.MIN_VALUE);
    }

    public static void render(class_4587 matrices, boolean titleScreen, int mouseX, int mouseY) {
        try {
            renderInternal(matrices, titleScreen, mouseX, mouseY);
        } catch (RuntimeException exception) {
            long now = System.currentTimeMillis();
            if (now - lastErrorLogMillis > 30000L) {
                lastErrorLogMillis = now;
                LOGGER.error("Could not render the speedrun statistics overlay", exception);
            }
        }
    }

    private static void renderInternal(class_4587 matrices, boolean titleScreen, int mouseX, int mouseY) {
        fastestClickRegion = null;
        slowestClickRegion = null;
        ClientConfig config = SpeedrunStatsClient.getConfig();
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (config == null || manager == null) {
            return;
        }
        class_310 client = class_310.method_1551();
        if (client == null) {
            return;
        }

        class_327 font = client.field_1772;
        int screenWidth = client.method_22683().method_4486();
        int screenHeight = client.method_22683().method_4502();
        StatsSnapshot snapshot = manager.getSnapshot();
        if (snapshot != null) {
            PopupManager.update(snapshot);
        }
        boolean popupActive = PopupManager.hasActivePopup();

        if (!titleScreen) {
            if (!config.showInHud && !popupActive) {
                return;
            }
            if (!class_310.method_1498()) {
                return;
            }
        }

        if (titleScreen) {
            int panelBottom = -1;
            String clickHint = null;
            if (config.showOnTitle) {
                if (snapshot != null) {
                    String countLabel = snapshot.language.cleared();
                    String countText = snapshot.countText();
                    List<PanelRow> rows = snapshot.detailedRows;
                    Layout layout = measure(font, snapshot.header(), countLabel, countText, rows);
                    int x = clamp(config.titleX, 0, Math.max(0, screenWidth - layout.width));
                    int y = clamp(config.titleY, 0, Math.max(0, screenHeight - layout.height));
                    INSTANCE.drawPanel(matrices, font, snapshot.header(), countLabel, countText, rows,
                            layout, x, y, config.backgroundAlpha);
                    INSTANCE.updateClickRegions(client, font, snapshot, layout, rows, x, y);
                    ClickRegion hovered = findHoveredRegion(mouseX, mouseY);
                    if (hovered != null) {
                        INSTANCE.drawUnderline(matrices, hovered);
                        clickHint = snapshot.language.titlePanelClickHint();
                    }
                    panelBottom = y + layout.height;
                }
            }
            INSTANCE.drawExportFeedback(matrices, font, config, screenWidth, screenHeight, panelBottom);
            PopupManager.render(matrices, font, screenWidth, screenHeight);
            if (clickHint != null) {
                INSTANCE.drawClickTooltip(matrices, font, clickHint, mouseX, mouseY, screenWidth,
                        screenHeight);
            }
            return;
        }

        if (snapshot == null) {
            return;
        }

        if (config.showInHud) {
            int visibleBossBars = visibleBossBarCount(client, screenHeight);
            INSTANCE.drawHudBanner(matrices, font, config, snapshot, screenWidth, screenHeight, visibleBossBars);
        }
        PopupManager.render(matrices, font, screenWidth, screenHeight);
    }

    private static Layout measure(class_327 font, String header, String countLabel, String countText,
                                  List<PanelRow> rows) {
        int labelLeftWidth = 0;
        int valueLeftWidth = 0;
        int labelRightWidth = 0;
        int valueRightWidth = 0;
        int infoLabelWidth = 0;
        int infoValueWidth = 0;
        boolean hasRightColumn = false;
        boolean hasInfoRow = false;
        for (PanelRow row : rows) {
            if (row.rightLabel.length() > 0) {
                hasRightColumn = true;
                labelLeftWidth = Math.max(labelLeftWidth, font.method_1727(row.leftLabel));
                valueLeftWidth = Math.max(valueLeftWidth, font.method_1727(row.leftValue));
                labelRightWidth = Math.max(labelRightWidth, font.method_1727(row.rightLabel));
                valueRightWidth = Math.max(valueRightWidth, font.method_1727(row.rightValue));
            } else {
                hasInfoRow = true;
                infoLabelWidth = Math.max(infoLabelWidth, font.method_1727(row.leftLabel));
                infoValueWidth = Math.max(infoValueWidth, font.method_1727(row.leftValue));
            }
        }

        int leftCellWidth = labelLeftWidth + CELL_GAP + valueLeftWidth;
        int rightCellWidth = labelRightWidth + CELL_GAP + valueRightWidth;
        int metricWidth = leftCellWidth + (hasRightColumn ? COLUMN_GAP + rightCellWidth : 0);
        int infoRowWidth = hasInfoRow ? infoLabelWidth + CELL_GAP + infoValueWidth : 0;

        int titleWidth = font.method_1727(header);
        int countLabelWidth = font.method_1727(countLabel);
        int countValueWidth = font.method_1727(countText);
        int headerWidth = titleWidth + HEADER_GAP + countLabelWidth + CELL_GAP + countValueWidth;

        // The header (title on the left, completed count on the right) and the metric table share
        // one content width. Extra space goes between the two metric columns so labels and values
        // stay close together while both columns and the header line end at the same right edge.
        int targetWidth = Math.max(metricWidth, headerWidth);
        int extra = targetWidth - metricWidth;
        int columnGap = COLUMN_GAP;
        if (hasRightColumn) {
            columnGap += extra;
        } else {
            leftCellWidth += extra;
        }
        int contentWidth = Math.max(Math.max(headerWidth, targetWidth), infoRowWidth);

        Layout layout = new Layout();
        layout.width = contentWidth + PADDING * 2;
        layout.height = ROWS_OFFSET + rows.size() * LINE_HEIGHT + PADDING - 1;
        layout.leftCellWidth = leftCellWidth;
        layout.rightCellWidth = rightCellWidth;
        layout.columnGap = columnGap;
        layout.infoLabelWidth = infoLabelWidth;
        layout.countLabelWidth = countLabelWidth;
        layout.countValueWidth = countValueWidth;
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
        int countValueWidth = font.method_1727(countText);
        int headerWidth = titleWidth + HUD_HEADER_GAP + countLabelWidth + HUD_CELL_GAP
                + countValueWidth;
        int contentWidth = Math.max(tableWidth, headerWidth);
        int extra = contentWidth - tableWidth;

        HudLayout layout = new HudLayout();
        layout.width = contentWidth + HUD_PADDING * 2;
        layout.height = HUD_ROWS_OFFSET + rows.size() * HUD_LINE_HEIGHT + HUD_PADDING - 1;
        layout.columns = columns;
        layout.columnWidths = columnWidths;
        layout.countLabelWidth = countLabelWidth;
        layout.countValueWidth = countValueWidth;
        int gapCount = Math.max(0, columns - 1);
        int[] columnGaps = new int[gapCount];
        if (gapCount > 0) {
            int baseExtra = extra / gapCount;
            int remainder = extra % gapCount;
            for (int i = 0; i < gapCount; i++) {
                columnGaps[i] = HUD_COLUMN_GAP + baseExtra + (i < remainder ? 1 : 0);
            }
        } else if (columns > 0) {
            columnWidths[0] += extra;
        }
        layout.columnGaps = columnGaps;
        return layout;
    }

    private void drawPanel(class_4587 matrices, class_327 font, String header, String countLabel,
                           String countText, List<PanelRow> rows, Layout layout, int x, int y,
                           int backgroundAlpha) {
        if (backgroundAlpha > 0) {
            int backgroundColor = ((backgroundAlpha & 0xFF) << 24) | BACKGROUND_RGB;
            method_25294(matrices, x, y, x + layout.width, y + layout.height, backgroundColor);
        }
        method_25294(matrices, x, y, x + layout.width, y + 1, 0xFFFFD700);
        method_25294(matrices, x + PADDING, y + SEPARATOR_OFFSET, x + layout.width - PADDING,
                y + SEPARATOR_OFFSET + 1, 0x55AAAAAA);

        method_25303(matrices, font, header, x + PADDING, y + PADDING, UiColors.GOLD);
        int countValueX = x + layout.width - PADDING - layout.countValueWidth;
        int countLabelX = countValueX - CELL_GAP - layout.countLabelWidth;
        method_25303(matrices, font, countLabel, countLabelX, y + PADDING, UiColors.LABEL);
        method_25303(matrices, font, countText, countValueX, y + PADDING, UiColors.COUNT);

        int leftCellX = x + PADDING;
        int rightCellX = leftCellX + layout.leftCellWidth + layout.columnGap;
        int infoValueX = leftCellX + layout.infoLabelWidth + CELL_GAP;

        int rowY = y + ROWS_OFFSET;
        for (PanelRow row : rows) {
            if (row.rightLabel.length() > 0) {
                if (row.leftLabel.length() > 0) {
                    method_25303(matrices, font, row.leftLabel, leftCellX, rowY, UiColors.LABEL);
                }
                int leftValueX = leftCellX + layout.leftCellWidth - font.method_1727(row.leftValue);
                method_25303(matrices, font, row.leftValue, leftValueX, rowY, row.leftColor);
                if (layout.hasRightColumn) {
                    method_25303(matrices, font, row.rightLabel, rightCellX, rowY, UiColors.LABEL);
                    int rightValueX = rightCellX + layout.rightCellWidth
                            - font.method_1727(row.rightValue);
                    method_25303(matrices, font, row.rightValue, rightValueX, rowY, row.rightColor);
                }
            } else {
                if (row.leftLabel.length() > 0) {
                    method_25303(matrices, font, row.leftLabel, leftCellX, rowY, UiColors.LABEL);
                }
                method_25303(matrices, font, row.leftValue, infoValueX, rowY, row.leftColor);
            }
            rowY += LINE_HEIGHT;
        }
    }

    private void updateClickRegions(class_310 client, class_327 font, StatsSnapshot snapshot,
                                    Layout layout, List<PanelRow> rows, int x, int y) {
        int leftX = x + PADDING;
        int infoValueX = leftX + layout.infoLabelWidth + CELL_GAP;
        int rowY = y + ROWS_OFFSET;
        for (PanelRow row : rows) {
            if (row.rightLabel.length() == 0 && row.leftValue.length() > 0
                    && client.method_1586().method_230(row.leftValue)) {
                int rightX = infoValueX + font.method_1727(row.leftValue);
                if (row.leftLabel.equals(snapshot.language.fastestSave())) {
                    fastestClickRegion = new ClickRegion(leftX - 1, rowY - 1, rightX + 1,
                            rowY + LINE_HEIGHT - 1, row.leftValue);
                } else if (row.leftLabel.equals(snapshot.language.slowestSave())) {
                    slowestClickRegion = new ClickRegion(leftX - 1, rowY - 1, rightX + 1,
                            rowY + LINE_HEIGHT - 1, row.leftValue);
                }
            }
            rowY += LINE_HEIGHT;
        }
    }

    public static boolean handleTitleClick(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        ClickRegion target = findHoveredRegion(mouseX, mouseY);
        if (target == null) {
            return false;
        }
        loadWorld(target.saveName);
        return true;
    }

    private static ClickRegion findHoveredRegion(double mouseX, double mouseY) {
        if (fastestClickRegion != null && fastestClickRegion.contains(mouseX, mouseY)) {
            return fastestClickRegion;
        }
        if (slowestClickRegion != null && slowestClickRegion.contains(mouseX, mouseY)) {
            return slowestClickRegion;
        }
        return null;
    }

    private void drawUnderline(class_4587 matrices, ClickRegion region) {
        method_25294(matrices, region.x1 + 1, region.y2, region.x2 - 1, region.y2 + 1,
                0xFFFFFFFF);
    }

    private void drawClickTooltip(class_4587 matrices, class_327 font, String hint, int mouseX,
                                  int mouseY, int screenWidth, int screenHeight) {
        int boxWidth = font.method_1727(hint) + 8;
        int boxHeight = 13;
        int x = mouseX + 10;
        int y = mouseY - 14;
        if (x + boxWidth > screenWidth - 2) {
            x = screenWidth - 2 - boxWidth;
        }
        if (y < 2) {
            y = mouseY + 14;
        }
        if (y + boxHeight > screenHeight - 2) {
            y = screenHeight - 2 - boxHeight;
        }
        x = Math.max(2, x);
        y = Math.max(2, y);
        method_25294(matrices, x, y, x + boxWidth, y + boxHeight, 0xF0100010);
        method_25294(matrices, x, y, x + boxWidth, y + 1, 0xFF5000FF);
        method_25294(matrices, x, y + boxHeight - 1, x + boxWidth, y + boxHeight, 0xFF5000FF);
        method_25294(matrices, x, y, x + 1, y + boxHeight, 0xFF5000FF);
        method_25294(matrices, x + boxWidth - 1, y, x + boxWidth, y + boxHeight, 0xFF5000FF);
        method_25303(matrices, font, hint, x + 4, y + 2, 0xFFFFFF);
    }

    private static void loadWorld(String saveName) {
        class_310 client = class_310.method_1551();
        if (client == null) {
            return;
        }
        try {
            if (!client.method_1586().method_230(saveName)) {
                LOGGER.warn("Cannot load {}: the save folder is no longer present", saveName);
                return;
            }
            client.method_1507(new class_424(new class_2588("selectWorld.data_read")));
            client.method_29606(saveName);
        } catch (RuntimeException exception) {
            LOGGER.error("Could not load world {} from the title panel", saveName, exception);
        }
    }

    private static final class ClickRegion {
        private final int x1;
        private final int y1;
        private final int x2;
        private final int y2;
        private final String saveName;

        private ClickRegion(int x1, int y1, int x2, int y2, String saveName) {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.saveName = saveName;
        }

        private boolean contains(double mouseX, double mouseY) {
            return mouseX >= this.x1 && mouseX < this.x2 && mouseY >= this.y1 && mouseY < this.y2;
        }
    }

    private void drawHudBanner(class_4587 matrices, class_327 font, ClientConfig config,
                               StatsSnapshot snapshot, int screenWidth, int screenHeight,
                               int visibleBossBars) {
        String header = snapshot.header();
        String countLabel = snapshot.language.cleared();
        String countText = snapshot.countText();
        List<HudRow> rows = snapshot.hudRows;
        HudLayout layout = measureHud(font, header, countLabel, countText, rows);

        int drawWidth = layout.width;
        int drawHeight = layout.height;

        int x = (screenWidth - drawWidth) / 2 + config.hudX;
        x = clamp(x, 0, Math.max(0, screenWidth - drawWidth));
        int y = Math.max(0, config.hudY);
        if (visibleBossBars > 0) {
            int lastBarBottom = BOSS_BAR_TOP + BOSS_BAR_STEP * (visibleBossBars - 1) + BOSS_BAR_HEIGHT;
            y = Math.max(y, lastBarBottom + BOSS_BAR_MARGIN);
        }
        y += PopupManager.getHudShift();
        if (y + drawHeight > screenHeight) {
            y = Math.max(0, screenHeight - drawHeight);
        }

        matrices.method_22903();
        matrices.method_22904((double) x, (double) y, 0.0D);
        INSTANCE.drawHudPanel(matrices, font, header, countLabel, countText, rows, layout,
                config.backgroundAlpha);
        matrices.method_22909();
    }

    private static int visibleBossBarCount(class_310 client, int screenHeight) {
        try {
            class_337 bossBarHud = client.field_1705.method_1740();
            if (bossBarHud == null) {
                return 0;
            }
            Map<?, ?> bossBars = ((BossBarHudAccessor) (Object) bossBarHud).noresetstats$getBossBars();
            if (bossBars == null || bossBars.isEmpty()) {
                return 0;
            }
            // BossBarHud stops rendering once the next bar would pass one third of the screen.
            int maxVisible = Math.max(1, (int) Math.ceil((screenHeight / 3.0D - BOSS_BAR_TOP) / BOSS_BAR_STEP));
            return Math.min(bossBars.size(), maxVisible);
        } catch (RuntimeException ignored) {
            return 0;
        }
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
        int countValueX = layout.width - HUD_PADDING - layout.countValueWidth;
        int countLabelX = countValueX - HUD_CELL_GAP - layout.countLabelWidth;
        method_25303(matrices, font, countLabel, countLabelX, HUD_PADDING, UiColors.LABEL);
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
                    int valueX = cellX + layout.columnWidths[i] - font.method_1727(cell.value);
                    method_25303(matrices, font, cell.value, valueX, rowY, cell.valueColor);
                }
                cellX += layout.columnWidths[i];
                if (i + 1 < layout.columns) {
                    cellX += layout.columnGaps[i];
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
        int accentColor;
        if (feedback.state == SpeedrunStatsExporter.Feedback.State.SUCCESS) {
            accentColor = UiColors.FASTEST;
        } else if (feedback.state == SpeedrunStatsExporter.Feedback.State.WORKING) {
            accentColor = UiColors.GOLD;
        } else {
            accentColor = UiColors.SLOWEST;
        }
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
        int leftCellWidth;
        int rightCellWidth;
        int columnGap;
        int infoLabelWidth;
        int countLabelWidth;
        int countValueWidth;
        boolean hasRightColumn;
    }

    private static final class HudLayout {
        int width;
        int height;
        int columns;
        int[] columnWidths;
        int[] columnGaps;
        int countLabelWidth;
        int countValueWidth;
    }
}
