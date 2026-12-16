package com.speedrunstats.mixin;

import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.StatsManager;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.class_34;
import net.minecraft.class_528;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pins the unfinished non-cheated save to the top of the singleplayer world list after its
 * normal date sorting.
 */
@Mixin(class_528.class)
public abstract class WorldListWidgetMixin {
    @Inject(method = "method_2750", at = @At("RETURN"))
    private void noresetstats$pinUnfinished(Supplier<String> searchFilter, boolean load,
                                            CallbackInfo callbackInfo) {
        final StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (manager == null) {
            return;
        }
        List<Object> entries = ((EntryListWidgetAccessor) (Object) this)
                .speedrunstats$getEntries();
        if (entries == null || entries.size() < 2) {
            return;
        }
        Collections.sort(entries, new Comparator<Object>() {
            @Override
            public int compare(Object left, Object right) {
                boolean leftUnfinished = isUnfinished(left, manager);
                boolean rightUnfinished = isUnfinished(right, manager);
                if (leftUnfinished == rightUnfinished) {
                    return 0;
                }
                return leftUnfinished ? -1 : 1;
            }
        });
    }

    private static boolean isUnfinished(Object entry, StatsManager manager) {
        if (!(entry instanceof WorldListEntryAccessor)) {
            return false;
        }
        class_34 level = ((WorldListEntryAccessor) entry).speedrunstats$getLevel();
        return level != null && manager.isUnfinishedSave(level.method_248());
    }
}
