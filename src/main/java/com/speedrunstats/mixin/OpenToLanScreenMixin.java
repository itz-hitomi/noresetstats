package com.speedrunstats.mixin;

import com.speedrunstats.ClientConfig;
import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.StatsManager;
import com.speedrunstats.core.Language;
import java.io.File;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_4185;
import net.minecraft.class_436;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Locks the Allow Cheats option on the LAN screen while the current world is an unfinished
 * non-cheated run. The option becomes available again once the run is completed.
 */
@Mixin(class_436.class)
public abstract class OpenToLanScreenMixin {
    @Shadow
    private boolean field_2546;

    @Shadow
    private class_4185 field_2547;

    @Inject(method = "method_2204", at = @At("TAIL"))
    private void noresetstats$lockCheatsButton(CallbackInfo callbackInfo) {
        if (this.field_2547 == null) {
            return;
        }
        if (isCheatsLocked()) {
            this.field_2546 = false;
            this.field_2547.field_22763 = false;
            this.field_2547.method_25355(
                    class_2561.method_30163(currentLanguage().lanCheatsLocked()));
        } else {
            this.field_2547.field_22763 = true;
        }
    }

    @Inject(method = "method_19848", at = @At("HEAD"), cancellable = true)
    private void noresetstats$blockCheatsToggle(class_4185 button, CallbackInfo callbackInfo) {
        if (isCheatsLocked()) {
            this.field_2546 = false;
            callbackInfo.cancel();
        }
    }

    @Inject(method = "method_19851", at = @At("HEAD"))
    private void noresetstats$forceCheatsOff(class_4185 button, CallbackInfo callbackInfo) {
        if (isCheatsLocked()) {
            this.field_2546 = false;
        }
    }

    private static boolean isCheatsLocked() {
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (manager == null) {
            return false;
        }
        class_310 client = class_310.method_1551();
        if (client == null) {
            return false;
        }
        MinecraftServer server = client.method_1576();
        if (server == null) {
            return false;
        }
        File iconFile = server.method_3725();
        if (iconFile == null || iconFile.getParentFile() == null) {
            return false;
        }
        return manager.isUnfinishedSave(iconFile.getParentFile().getName());
    }

    private static Language currentLanguage() {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        return config == null || config.language == null ? Language.ENGLISH : config.language;
    }
}
