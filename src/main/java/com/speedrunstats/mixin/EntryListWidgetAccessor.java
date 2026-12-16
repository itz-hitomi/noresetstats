package com.speedrunstats.mixin;

import java.util.List;
import net.minecraft.class_350;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(class_350.class)
public interface EntryListWidgetAccessor {
    @Accessor("field_22739")
    List<Object> speedrunstats$getEntries();
}
