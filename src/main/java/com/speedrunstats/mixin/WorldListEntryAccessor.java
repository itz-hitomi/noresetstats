package com.speedrunstats.mixin;

import net.minecraft.class_34;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.class_528$class_4272")
public interface WorldListEntryAccessor {
    @Accessor("field_19138")
    class_34 speedrunstats$getLevel();
}
