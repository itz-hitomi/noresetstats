package com.speedrunstats.mixin;

import com.speedrunstats.ClientConfig;
import com.speedrunstats.StatsOverlay;
import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.SpeedrunStatsExporter;
import com.speedrunstats.core.Language;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_4185;
import net.minecraft.class_442;
import net.minecraft.class_4587;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the statistics panel after the vanilla title screen has drawn and an export button
 * below the vanilla title-screen buttons.
 */
@Mixin(class_442.class)
public abstract class TitleScreenMixin {
    @Unique
    private class_4185 noresetstats$exportButton;

    @Inject(method = "method_25394", at = @At("HEAD"))
    private void noresetstats$refreshExportButton(class_4587 matrices, int mouseX, int mouseY,
                                                  float delta, CallbackInfo callbackInfo) {
        if (this.noresetstats$exportButton == null) {
            return;
        }
        ClientConfig config = SpeedrunStatsClient.getConfig();
        Language language = config == null || config.language == null ? Language.ENGLISH : config.language;
        this.noresetstats$exportButton.method_25355(class_2561.method_30163(language.exportButton()));
    }

    @Inject(method = "method_25394", at = @At("TAIL"))
    private void speedrunstats$renderStats(class_4587 matrices, int mouseX, int mouseY, float delta,
                                           CallbackInfo callbackInfo) {
        StatsOverlay.render(matrices, true);
    }

    @Inject(method = "method_25426", at = @At("TAIL"))
    private void speedrunstats$addExportButton(CallbackInfo callbackInfo) {
        class_310 client = class_310.method_1551();
        if (client == null) {
            return;
        }
        int screenWidth = client.method_22683().method_4486();
        int screenHeight = client.method_22683().method_4502();
        int x = screenWidth / 2 - 100;
        // Vanilla places the Options/Quit row at height / 4 + 48 + 84, with 20 px height.
        int y = screenHeight / 4 + 48 + 108;
        ClientConfig config = SpeedrunStatsClient.getConfig();
        Language language = config == null || config.language == null ? Language.ENGLISH : config.language;
        class_4185 exportButton = new class_4185(x, y, 200, 20,
                class_2561.method_30163(language.exportButton()),
                button -> SpeedrunStatsExporter.exportFromTitleScreen());
        ((ScreenAddButtonInvoker) (Object) this).speedrunstats$addButton(exportButton);
        this.noresetstats$exportButton = exportButton;
    }
}
