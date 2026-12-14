package com.speedrunstats.mixin;

import com.speedrunstats.StatsOverlay;
import com.speedrunstats.SpeedrunStatsExporter;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_4185;
import net.minecraft.class_442;
import net.minecraft.class_4587;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the statistics panel after the vanilla title screen has drawn and an export button
 * below the vanilla title-screen buttons.
 */
@Mixin(class_442.class)
public abstract class TitleScreenMixin {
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
        class_4185 exportButton = new class_4185(x, y, 200, 20,
                class_2561.method_30163("导出速通数据"),
                button -> SpeedrunStatsExporter.exportFromTitleScreen());
        ((ScreenAddButtonInvoker) (Object) this).speedrunstats$addButton(exportButton);
    }
}
