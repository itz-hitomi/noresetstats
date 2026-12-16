package com.speedrunstats.mixin;

import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.StatsManager;
import com.speedrunstats.ui.GuardWarningScreen;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_34;
import net.minecraft.class_4587;
import net.minecraft.class_526;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Protects the unfinished save in the singleplayer world list: it gets a red outline and trying
 * to delete it shows a warning before the destructive "start from zero" confirmation.
 */
@Mixin(targets = "net.minecraft.class_528$class_4272")
public abstract class WorldListEntryMixin {
    @Shadow
    @Final
    private class_310 field_19136;

    @Shadow
    @Final
    private class_526 field_19137;

    @Shadow
    @Final
    private class_34 field_19138;

    @Inject(method = "method_20169", at = @At("HEAD"), cancellable = true)
    private void noresetstats$guardDelete(CallbackInfo callbackInfo) {
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (manager == null || !manager.isUnfinishedSave(this.field_19138.method_248())) {
            return;
        }
        callbackInfo.cancel();
        String displayName = this.field_19138.method_252();
        this.field_19136.method_1507(
                GuardWarningScreen.deleteUnfinished(displayName, this.field_19137));
    }

    @Inject(method = "method_25343", at = @At("TAIL"))
    private void noresetstats$outlineUnfinished(class_4587 matrices, int index, int y, int x,
                                                int width, int height, int mouseX, int mouseY,
                                                boolean hovered, float delta, CallbackInfo callbackInfo) {
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (manager == null || !manager.isUnfinishedSave(this.field_19138.method_248())) {
            return;
        }
        int color = 0xFFFF5555;
        class_332.method_25294(matrices, x - 1, y - 1, x + width + 1, y, color);
        class_332.method_25294(matrices, x - 1, y + height, x + width + 1, y + height + 1, color);
        class_332.method_25294(matrices, x - 1, y, x, y + height, color);
        class_332.method_25294(matrices, x + width, y, x + width + 1, y + height, color);
    }
}
