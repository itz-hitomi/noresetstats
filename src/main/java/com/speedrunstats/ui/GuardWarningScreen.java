package com.speedrunstats.ui;

import com.speedrunstats.ClientConfig;
import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.StatsManager;
import com.speedrunstats.compat.AtumCompat;
import com.speedrunstats.compat.WorldCreationBypass;
import com.speedrunstats.core.Language;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_4185;
import net.minecraft.class_437;
import net.minecraft.class_442;
import net.minecraft.class_4587;

/**
 * Warning shown when a new non-cheated world is blocked or when the player tries to delete an
 * unfinished save.
 */
public final class GuardWarningScreen extends class_437 {
    private final String[] lines;
    private final String firstLabel;
    private final Runnable firstAction;
    private final String secondLabel;
    private final Runnable secondAction;

    private GuardWarningScreen(String title, String message, String firstLabel, Runnable firstAction,
            String secondLabel, Runnable secondAction) {
        super(class_2561.method_30163(title));
        this.lines = message.split("\n");
        this.firstLabel = firstLabel;
        this.firstAction = firstAction;
        this.secondLabel = secondLabel;
        this.secondAction = secondAction;
    }

    public static GuardWarningScreen newWorldBlocked(final class_437 parent,
            final class_437 creationScreen) {
        Language language = currentLanguage();
        final String label = parent == null ? language.backToTitle() : language.back();
        return new GuardWarningScreen(language.newWorldBlockedTitle(),
                language.newWorldBlockedMessage(), label, new Runnable() {
                    @Override
                    public void run() {
                        AtumCompat.stopIfRunning();
                        class_310 client = class_310.method_1551();
                        if (client != null) {
                            client.method_1507(parent != null ? parent : new class_442());
                        }
                    }
                }, language.createAnyway(), new Runnable() {
                    @Override
                    public void run() {
                        WorldCreationBypass.createFrom(creationScreen);
                    }
                });
    }

    public static GuardWarningScreen deleteUnfinished(final String saveName, final class_437 returnScreen) {
        Language language = currentLanguage();
        return new GuardWarningScreen(language.deleteUnfinishedTitle(),
                language.deleteUnfinishedMessage(saveName), language.cancel(), new Runnable() {
                    @Override
                    public void run() {
                        class_310 client = class_310.method_1551();
                        if (client != null) {
                            client.method_1507(returnScreen != null ? returnScreen : new class_442());
                        }
                    }
                }, language.deleteEverything(), new Runnable() {
                    @Override
                    public void run() {
                        AtumCompat.stopIfRunning();
                        StatsManager manager = SpeedrunStatsClient.getStatsManager();
                        class_310 client = class_310.method_1551();
                        if (manager != null) {
                            manager.wipeAllData();
                            if (client != null) {
                                client.method_1507(new WipeProgressScreen());
                            }
                        }
                    }
                });
    }

    private static Language currentLanguage() {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        return config == null || config.language == null ? Language.ENGLISH : config.language;
    }

    @Override
    protected void method_25426() {
        int buttonY = this.field_22790 / 6 + 96;
        if (this.secondLabel == null) {
            this.method_25411(new class_4185(this.field_22789 / 2 - 100, buttonY, 200, 20,
                    class_2561.method_30163(this.firstLabel), button -> this.firstAction.run()));
        } else {
            this.method_25411(new class_4185(this.field_22789 / 2 - 155, buttonY, 150, 20,
                    class_2561.method_30163(this.firstLabel), button -> this.firstAction.run()));
            this.method_25411(new class_4185(this.field_22789 / 2 + 5, buttonY, 150, 20,
                    class_2561.method_30163(this.secondLabel), button -> this.secondAction.run()));
        }
    }

    @Override
    public void method_25394(class_4587 matrices, int mouseX, int mouseY, float delta) {
        this.method_25420(matrices);
        int centerX = this.field_22789 / 2;
        this.method_25300(matrices, this.field_22793, this.field_22785.getString(), centerX, 70,
                16777215);
        int lineY = 90;
        for (String line : this.lines) {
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
