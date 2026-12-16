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
 * Progress screen for the destructive "start from zero" wipe. The actual deletion runs on the
 * statistics thread so a large saves directory does not freeze the game.
 */
public final class WipeProgressScreen extends class_437 {
    private final Language language;
    private class_4185 backButton;

    public WipeProgressScreen() {
        super(class_2561.method_30163(currentLanguage().wipeTitle()));
        this.language = currentLanguage();
    }

    private static Language currentLanguage() {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        return config == null || config.language == null ? Language.ENGLISH : config.language;
    }

    @Override
    protected void method_25426() {
        this.backButton = new class_4185(this.field_22789 / 2 - 100, this.field_22790 / 6 + 96,
                200, 20, class_2561.method_30163(this.language.backToTitle()), button -> {
                    class_310 client = class_310.method_1551();
                    if (client != null) {
                        client.method_1507(new class_442());
                    }
                });
        this.backButton.field_22763 = false;
        this.method_25411(this.backButton);
    }

    @Override
    public void method_25394(class_4587 matrices, int mouseX, int mouseY, float delta) {
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        boolean complete = manager == null || manager.isWipeComplete();
        boolean failed = manager == null || manager.getWipeError() != null;
        if (this.backButton != null) {
            this.backButton.field_22763 = complete;
        }
        this.method_25420(matrices);
        int centerX = this.field_22789 / 2;
        this.method_25300(matrices, this.field_22793, this.field_22785.getString(), centerX, 70,
                16777215);
        String message;
        if (failed) {
            message = this.language.wipeFailed();
        } else if (complete) {
            message = this.language.wipeDone();
        } else {
            message = this.language.wipeProgress();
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
