package com.speedrunstats.mixin;

import com.speedrunstats.StatsOverlay;
import net.minecraft.class_329;
import net.minecraft.class_4587;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the compact statistics strip before the vanilla HUD draws. This keeps the strip at the
 * top centre, while F3 debug text is drawn later and always stays readable on top of it.
 */
@Mixin(class_329.class)
public abstract class InGameHudMixin {
    @Inject(method = "method_1753", at = @At("HEAD"))
    private void speedrunstats$renderStats(class_4587 matrices, float tickDelta, CallbackInfo callbackInfo) {
        StatsOverlay.render(matrices, false);
    }
}
