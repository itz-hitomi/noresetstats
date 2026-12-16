package com.speedrunstats.mixin;

import com.speedrunstats.LocalCommands;
import net.minecraft.class_2641;
import net.minecraft.class_634;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Re-adds the local test commands after the server command tree arrives so the chat tab bar can
 * complete them. They are only visible while debug mode is enabled.
 */
@Mixin(class_634.class)
public abstract class ClientCommandTreeMixin {
    @Inject(method = "method_11145", at = @At("TAIL"))
    private void noresetstats$addLocalCommands(class_2641 packet, CallbackInfo callbackInfo) {
        LocalCommands.register(
                ((CommandDispatcherAccessor) (Object) this).noresetstats$getCommandDispatcher());
    }
}
