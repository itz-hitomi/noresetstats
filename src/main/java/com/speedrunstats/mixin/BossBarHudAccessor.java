package com.speedrunstats.mixin;

import java.util.Map;
import java.util.UUID;
import net.minecraft.class_337;
import net.minecraft.class_345;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Gives the HUD renderer access to the currently displayed boss bars so that the statistics
 * strip can move below them instead of covering the Ender Dragon bar.
 */
@Mixin(class_337.class)
public interface BossBarHudAccessor {
    @Accessor("field_2060")
    Map<UUID, class_345> noresetstats$getBossBars();
}
