package com.speedrunstats.mixin;

import net.minecraft.class_339;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the protected height field of clickable widgets so the title screen can place the
 * export button below every visible button without hard-coding their coordinates.
 */
@Mixin(class_339.class)
public interface ClickableWidgetAccessor {
    @Accessor("field_22759")
    int speedrunstats$getHeight();
}
