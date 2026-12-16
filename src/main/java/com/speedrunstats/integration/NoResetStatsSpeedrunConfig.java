package com.speedrunstats.integration;

import com.google.gson.JsonObject;
import com.speedrunstats.ClientConfig;
import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.StatsManager;
import com.speedrunstats.core.Language;
import me.contaria.speedrunapi.config.SpeedrunConfigAPI;
import me.contaria.speedrunapi.config.SpeedrunConfigContainer;
import me.contaria.speedrunapi.config.api.SpeedrunConfig;
import me.contaria.speedrunapi.config.api.SpeedrunConfigParsedMetadata;
import me.contaria.speedrunapi.config.api.annotations.Config;
import net.minecraft.class_437;

/**
 * Optional SpeedRunAPI config screen entry. The properties file remains the source of truth;
 * this class exposes the display switches and the language option in SpeedRunAPI's Mod Configs
 * menu.
 */
@Config(init = Config.InitPoint.POSTLAUNCH)
public final class NoResetStatsSpeedrunConfig implements SpeedrunConfig {
    @Config.Access(getter = "getLanguage", setter = "setLanguage")
    private Language language = Language.ENGLISH;

    @Config.Access(getter = "isShowOnTitle", setter = "setShowOnTitle")
    private boolean showOnTitle = true;

    @Config.Access(getter = "isShowInHud", setter = "setShowInHud")
    private boolean showInHud = true;

    @Config.Access(getter = "isDebugMode", setter = "setDebugMode")
    private boolean debugMode = false;

    @Override
    public String modID() {
        return "noresetstats";
    }

    @Override
    public class_437 createConfigScreen(class_437 parent) {
        try {
            SpeedrunConfigContainer<?> container = SpeedrunConfigAPI.getConfigContainer("noresetstats");
            return new NoResetStatsConfigScreen(container, this.createInputListener(), parent);
        } catch (Exception exception) {
            SpeedrunStatsClient.LOGGER.warn("Could not create the custom NoResetStats config screen",
                    exception);
            return SpeedrunConfig.super.createConfigScreen(parent);
        }
    }

    public Language getLanguage() {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        return config == null || config.language == null ? Language.ENGLISH : config.language;
    }

    public void setLanguage(Language language) {
        Language selected = language == null ? Language.ENGLISH : language;
        ClientConfig config = SpeedrunStatsClient.getConfig();
        if (config == null || config.language == selected) {
            return;
        }
        config.language = selected;
        config.save();
        StatsManager manager = SpeedrunStatsClient.getStatsManager();
        if (manager != null) {
            manager.requestRefresh();
        }
    }

    public boolean isShowOnTitle() {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        return config == null || config.showOnTitle;
    }

    public void setShowOnTitle(boolean showOnTitle) {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        if (config == null || config.showOnTitle == showOnTitle) {
            return;
        }
        config.showOnTitle = showOnTitle;
        config.save();
    }

    public boolean isShowInHud() {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        return config == null || config.showInHud;
    }

    public void setShowInHud(boolean showInHud) {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        if (config == null || config.showInHud == showInHud) {
            return;
        }
        config.showInHud = showInHud;
        config.save();
    }

    public boolean isDebugMode() {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        return config != null && config.debugMode;
    }

    public void setDebugMode(boolean debugMode) {
        ClientConfig config = SpeedrunStatsClient.getConfig();
        if (config == null || config.debugMode == debugMode) {
            return;
        }
        config.debugMode = debugMode;
        config.save();
    }

    @Override
    public void onLoad(JsonObject jsonObject, SpeedrunConfigParsedMetadata metadata) {
        // Keep the properties file authoritative even if a stale SpeedRunAPI JSON file exists.
        ClientConfig config = SpeedrunStatsClient.getConfig();
        if (config != null) {
            Language current = config.language == null ? Language.ENGLISH : config.language;
            jsonObject.addProperty("language", current.name());
            jsonObject.addProperty("showOnTitle", config.showOnTitle);
            jsonObject.addProperty("showInHud", config.showInHud);
            jsonObject.addProperty("debugMode", config.debugMode);
        }
    }
}
