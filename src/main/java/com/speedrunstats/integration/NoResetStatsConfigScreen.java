package com.speedrunstats.integration;

import com.speedrunstats.ClientConfig;
import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.core.Language;
import com.speedrunstats.ui.WorldCleanupScreen;
import java.util.function.Predicate;
import me.contaria.speedrunapi.config.SpeedrunConfigContainer;
import me.contaria.speedrunapi.config.screen.SpeedrunConfigScreen;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_4185;
import net.minecraft.class_437;

/**
 * The normal SpeedRunAPI config screen with an extra "Clean" button for old world folders.
 */
public final class NoResetStatsConfigScreen extends SpeedrunConfigScreen {
    @SuppressWarnings({"rawtypes", "unchecked"})
    public NoResetStatsConfigScreen(SpeedrunConfigContainer<?> config, Predicate inputListener,
            class_437 parent) {
        super(config, inputListener, parent);
    }

    @Override
    protected void method_25426() {
        super.method_25426();
        int buttonWidth = Math.max(40, Math.min(110, this.field_22789 / 2 - 106));
        int x = this.field_22789 - buttonWidth - 4;
        int y = this.field_22790 - 27;
        this.method_25411(new class_4185(x, y, buttonWidth, 20,
                class_2561.method_30163(currentLanguage().cleanupWorldsButton()),
                button -> {
                    class_310 client = class_310.method_1551();
                    if (client != null) {
                        client.method_1507(new WorldCleanupScreen(this));
                    }
                }));
    }

    private static Language currentLanguage() {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        return config == null || config.language == null ? Language.ENGLISH : config.language;
    }
}
