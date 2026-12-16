package com.speedrunstats.mixin;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.class_634;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(class_634.class)
public interface CommandDispatcherAccessor {
    @Accessor("field_3696")
    CommandDispatcher noresetstats$getCommandDispatcher();
}
