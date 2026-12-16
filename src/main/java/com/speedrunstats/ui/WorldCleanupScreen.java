package com.speedrunstats.ui;

import com.speedrunstats.ClientConfig;
import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.StatsManager;
import com.speedrunstats.core.Language;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_4185;
import net.minecraft.class_437;
import net.minecraft.class_442;
import net.minecraft.class_4587;

/**
 * Confirmation and progress screen for deleting old world folders while keeping the archive.
 */
public final class WorldCleanupScreen extends class_437 {
    private final class_437 parent;
    private final Language language;
    private class_4185 leftButton;
    private class_4185 rightButton;
    private boolean started;

    public WorldCleanupScreen(class_437 parent) {
        super(class_2561.method_30163(currentLanguage().worldCleanupTitle()));
        this.parent = parent;
        this.language = currentLanguage();
    }

    private static Language currentLanguage() {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        return config == null || config.language == null ? Language.ENGLISH : config.language;
    }

    @Override
    protected void method_25426() {
        int y = this.field_22790 / 6 + 96;
        this.leftButton = new class_4185(this.field_22789 / 2 - 155, y, 150, 20,
                class_2561.method_30163(this.language.cancel()), button -> this.onLeft());
        this.rightButton = new class_4185(this.field_22789 / 2 + 5, y, 150, 20,
                class_2561.method_30163(this.language.worldCleanupConfirm()),
                button -> this.startCleanup());
        this.method_25411(this.leftButton);
        this.method_25411(this.rightButton);
    }

    private void onLeft() {
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (this.started && manager != null && !manager.isCleanupComplete()) {
            return;
        }
        class_310 client = class_310.method_1551();
        if (client != null) {
            client.method_1507(this.parent != null ? this.parent : new class_442());
        }
    }

    private void startCleanup() {
        if (this.started) {
            return;
        }
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (manager == null) {
            return;
        }
        this.started = true;
        manager.cleanupWorlds();
    }

    @Override
    public void method_25394(class_4587 matrices, int mouseX, int mouseY, float delta) {
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        boolean done = this.started && manager != null && manager.isCleanupComplete();
        boolean running = this.started && !done;
        if (this.leftButton != null) {
            this.leftButton.field_22763 = !running;
            this.leftButton.method_25355(class_2561.method_30163(
                    done ? this.language.back() : this.language.cancel()));
        }
        if (this.rightButton != null) {
            this.rightButton.field_22763 = !this.started;
            this.rightButton.field_22764 = !this.started;
        }
        this.method_25420(matrices);
        int centerX = this.field_22789 / 2;
        this.method_25300(matrices, this.field_22793, this.field_22785.getString(), centerX, 70,
                16777215);
        String message;
        if (!this.started) {
            message = this.language.worldCleanupMessage();
        } else if (running) {
            message = this.language.worldCleanupProgress();
        } else if (manager == null || manager.getCleanupError() != null) {
            message = this.language.worldCleanupFailed();
        } else {
            message = this.language.worldCleanupDone(manager.getCleanupDeleted(),
                    manager.getCleanupKept());
        }
        int lineY = 90;
        for (String line : message.split("\n")) {
            this.method_25300(matrices, this.field_22793, line, centerX, lineY, 16777215);
            lineY += 12;
        }
        super.method_25394(matrices, mouseX, mouseY, delta);
    }

    @Override
    public boolean method_25422() {
        return false;
    }
}
