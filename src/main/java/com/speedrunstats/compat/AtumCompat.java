package com.speedrunstats.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Optional Atum integration. When NoResetStats blocks a world creation that Atum started
 * automatically, Atum's running reset loop must be cancelled or it would immediately try again
 * when the title screen returns.
 */
public final class AtumCompat {
    private static final Logger LOGGER = LogManager.getLogger("noresetstats");

    private AtumCompat() {
    }

    public static void stopIfRunning() {
        if (!FabricLoader.getInstance().isModLoaded("atum")) {
            return;
        }
        try {
            Class<?> atumClass = Class.forName("me.voidxwalker.autoreset.Atum");
            Object running = atumClass.getMethod("isRunning").invoke(null);
            if (Boolean.TRUE.equals(running)) {
                atumClass.getMethod("stopRunning").invoke(null);
                LOGGER.info("Stopped Atum's scheduled reset because a new world was blocked");
            }
        } catch (ReflectiveOperationException | LinkageError exception) {
            LOGGER.warn("Could not stop Atum's scheduled reset", exception);
        }
    }

    /**
     * Atum's configuration screen also extends CreateWorldScreen and calls createLevel when its
     * Done button is pressed; Atum itself then saves the config and cancels that call. Do not
     * treat that as a world creation attempt.
     */
    public static boolean isAtumScreen(Object screen) {
        return screen != null
                && "me.voidxwalker.autoreset.AtumCreateWorldScreen".equals(screen.getClass().getName());
    }

    public static boolean isConfigurationScreen(Object screen) {
        if (!isAtumScreen(screen)) {
            return false;
        }
        try {
            Object job = screen.getClass().getMethod("getJob").invoke(screen);
            return job instanceof Enum && "CONFIGURATION".equals(((Enum<?>) job).name());
        } catch (ReflectiveOperationException | LinkageError exception) {
            LOGGER.warn("Could not inspect Atum's create-world screen", exception);
            return false;
        }
    }
}
