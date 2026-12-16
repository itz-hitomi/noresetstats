package com.speedrunstats.mixin;

import net.minecraft.class_525;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(class_525.class)
public interface CreateWorldScreenInvoker {
    @Invoker("method_2736")
    void noresetstats$createLevel();
}
