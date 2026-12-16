package com.speedrunstats.compat;

import com.speedrunstats.mixin.CreateWorldScreenInvoker;
import net.minecraft.class_437;

/**
 * Allows the warning screen's "Create anyway" button to continue the original world creation
 * after the guard cancelled it.
 */
public final class WorldCreationBypass {
    private static boolean allowNextCreate;

    private WorldCreationBypass() {
    }

    public static boolean consumeAllowNextCreate() {
        boolean allowed = allowNextCreate;
        allowNextCreate = false;
        return allowed;
    }

    public static void createFrom(class_437 creationScreen) {
        if (creationScreen == null) {
            return;
        }
        allowNextCreate = true;
        try {
            ((CreateWorldScreenInvoker) creationScreen).noresetstats$createLevel();
        } finally {
            allowNextCreate = false;
        }
    }
}
