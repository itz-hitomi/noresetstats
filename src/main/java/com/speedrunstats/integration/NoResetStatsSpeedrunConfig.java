package com.speedrunstats.integration;

import com.google.gson.JsonObject;
import com.speedrunstats.ClientConfig;
import com.speedrunstats.SpeedrunStatsClient;
import com.speedrunstats.StatsManager;
import com.speedrunstats.core.Language;
import me.contaria.speedrunapi.config.api.SpeedrunConfig;
import me.contaria.speedrunapi.config.api.SpeedrunConfigParsedMetadata;
import me.contaria.speedrunapi.config.api.annotations.Config;

/**
 * Optional SpeedRunAPI config screen entry. The properties file remains the source of truth;
 * this class exposes the language option in SpeedRunAPI's Mod Configs menu.
 */
@Config(init = Config.InitPoint.POSTLAUNCH)
public final class NoResetStatsSpeedrunConfig implements SpeedrunConfig {
    @Config.Access(getter = "getLanguage", setter = "setLanguage")
    private Language language = Language.ENGLISH;

    @Override
    public String modID() {
        return "noresetstats";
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

    @Override
    public void onLoad(JsonObject jsonObject, SpeedrunConfigParsedMetadata metadata) {
        // Keep the properties file authoritative even if a stale SpeedRunAPI JSON file exists.
        ClientConfig config = SpeedrunStatsClient.getConfig();
        if (config != null) {
            Language current = config.language == null ? Language.ENGLISH : config.language;
            jsonObject.addProperty("language", current.name());
        }
    }
}
