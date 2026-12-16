package com.speedrunstats.mixin;

import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.StatsManager;
import com.speedrunstats.compat.AtumCompat;
import com.speedrunstats.compat.WorldCreationBypass;
import com.speedrunstats.ui.GuardWarningScreen;
import net.minecraft.class_310;
import net.minecraft.class_437;
import net.minecraft.class_525;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks creating a new world without cheats while the current instance still has an unfinished
 * save. Atum's automatic reset also reaches this method through AtumCreateWorldScreen.
 */
@Mixin(class_525.class)
public abstract class CreateWorldScreenMixin {
    @Shadow
    @Final
    private class_437 field_3187;

    @Shadow
    private boolean field_3192;

    @Inject(method = "method_2736", at = @At("HEAD"), cancellable = true)
    private void noresetstats$blockNewWorld(CallbackInfo callbackInfo) {
        if (WorldCreationBypass.consumeAllowNextCreate()) {
            return;
        }
        if (AtumCompat.isConfigurationScreen(this)) {
            return;
        }
        if (this.field_3192) {
            return;
        }
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (manager == null || !manager.hasUnfinishedSave()) {
            return;
        }
        callbackInfo.cancel();
        if (!AtumCompat.isAtumScreen(this)) {
            AtumCompat.stopIfRunning();
        }
        final class_310 client = class_310.method_1551();
        if (client == null) {
            return;
        }
        final class_437 parent = this.field_3187;
        final class_437 creationScreen = (class_437) (Object) this;
        client.execute(new Runnable() {
            @Override
            public void run() {
                client.method_1507(GuardWarningScreen.newWorldBlocked(parent, creationScreen));
            }
        });
    }
}
