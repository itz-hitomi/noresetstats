package com.speedrunstats.mixin;

import com.speedrunstats.ClientConfig;
import com.speedrunstats.PopupManager;
import com.speedrunstats.SpeedrunStatsClient;
import net.minecraft.class_437;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets debug mode consume local chat test commands before they are sent to the server.
 */
@Mixin(class_437.class)
public abstract class ScreenChatMixin {
    @Inject(method = "method_25425", at = @At("HEAD"), cancellable = true)
    private void noresetstats$interceptTestCommand(String message, boolean addToChat,
                                                    CallbackInfo callbackInfo) {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        if (config == null || !config.debugMode) {
            return;
        }
        if (PopupManager.handleTestCommand(message)) {
            callbackInfo.cancel();
        }
    }
}
