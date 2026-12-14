package com.speedrunstats.mixin;

import net.minecraft.class_339;
import net.minecraft.class_437;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes Screen.addButton(ButtonWidget), which is protected in 1.16.1.
 */
@Mixin(class_437.class)
public interface ScreenAddButtonInvoker {
    @Invoker("method_25411")
    class_339 speedrunstats$addButton(class_339 button);
}
