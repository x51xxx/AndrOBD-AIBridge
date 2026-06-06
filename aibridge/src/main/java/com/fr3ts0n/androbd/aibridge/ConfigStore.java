package com.fr3ts0n.androbd.aibridge;

import android.content.SharedPreferences;
import android.util.Log;

import com.fr3ts0n.androbd.aibridge.core.AiBridgeConfig;
import com.fr3ts0n.androbd.aibridge.core.DetailLevel;
import com.fr3ts0n.androbd.aibridge.core.ReportProfile;
import com.fr3ts0n.androbd.aibridge.core.ReportProfiles;

/**
 * Maps the plugin's SharedPreferences onto a core {@link AiBridgeConfig}
 * (spec 6.6). Keeps Android types out of {@code :core}.
 */
final class ConfigStore
{
    // Collection
    static final String WINDOW_SECONDS    = "pref_window_seconds";
    static final String CAPTURE_INTERVAL  = "pref_capture_interval";
    static final String MAX_SAMPLES       = "pref_max_samples";
    static final String FUEL_TYPE         = "pref_fuel_type"; // gasoline/diesel/lpg
    // Report
    static final String PROFILE           = "pref_profile";
    static final String DETAIL_OVERRIDE   = "pref_detail";      // "profile" = keep
    static final String MAX_SIGNALS       = "pref_max_signals"; // 0 = keep profile
    static final String PROMPT_TEMPLATE   = "pref_prompt_template";
    // Sinks
    static final String SINK_CLIPBOARD    = "pref_sink_clipboard";
    static final String SINK_FILE         = "pref_sink_file";
    static final String SINK_HTTP         = "pref_sink_http";
    static final String SINK_MQTT         = "pref_sink_mqtt";
    static final String HTTP_URL          = "pref_http_url";
    static final String HTTP_HEADERS      = "pref_http_headers";
    static final String MQTT_URL          = "pref_mqtt_url";
    static final String MQTT_TOPIC        = "pref_mqtt_topic";
    static final String MQTT_USERNAME     = "pref_mqtt_username";
    static final String MQTT_PASSWORD     = "pref_mqtt_password";

    private ConfigStore() {}

    static AiBridgeConfig load(SharedPreferences p)
    {
        AiBridgeConfig c = new AiBridgeConfig();
        c.windowSeconds = parseInt(p, WINDOW_SECONDS, 60);
        c.captureIntervalSeconds = parseInt(p, CAPTURE_INTERVAL, 0);
        c.maxSamplesPerSignal = parseInt(p, MAX_SAMPLES, 1200);
        applyFuelModel(c, p.getString(FUEL_TYPE, "gasoline"));

        ReportProfile profile = ReportProfiles.byId(p.getString(PROFILE, ReportProfiles.defaultProfile().id()));
        profile = applyOverrides(p, profile);
        c.profile = profile;

        c.promptTemplate = p.getString(PROMPT_TEMPLATE, "");

        c.enabledSinks.clear();
        if (p.getBoolean(SINK_CLIPBOARD, true)) c.enabledSinks.add("clipboard");
        if (p.getBoolean(SINK_FILE, false))     c.enabledSinks.add("file");
        if (p.getBoolean(SINK_HTTP, false))     c.enabledSinks.add("http");
        if (p.getBoolean(SINK_MQTT, false))     c.enabledSinks.add("mqtt");
        if (c.enabledSinks.isEmpty()) c.enabledSinks.add("clipboard"); // always >=1

        put(c, "http_url", p.getString(HTTP_URL, ""));
        put(c, "http_headers", p.getString(HTTP_HEADERS, ""));
        put(c, "mqtt_url", p.getString(MQTT_URL, ""));
        put(c, "mqtt_topic", p.getString(MQTT_TOPIC, "AndrOBD/ai_frame"));
        put(c, "mqtt_username", p.getString(MQTT_USERNAME, ""));
        put(c, "mqtt_password", p.getString(MQTT_PASSWORD, ""));
        return c;
    }

    /** Apply optional detail / max-signals overrides on top of a base profile. */
    private static ReportProfile applyOverrides(SharedPreferences p, ReportProfile base)
    {
        String detail = p.getString(DETAIL_OVERRIDE, "profile");
        int maxSignals = parseInt(p, MAX_SIGNALS, 0);
        boolean changeDetail = detail != null && !"profile".equalsIgnoreCase(detail);
        if (!changeDetail && maxSignals <= 0) return base;

        ReportProfile.Builder b = base.toBuilder();
        if (changeDetail) b.detail(DetailLevel.fromId(detail, base.detail()));
        if (maxSignals > 0) b.maxSignals(maxSignals);
        return b.build();
    }

    /** Approximate stoichiometric AFR and fuel density per fuel type (spec S2). */
    private static void applyFuelModel(AiBridgeConfig c, String fuelType)
    {
        String t = fuelType == null ? "gasoline" : fuelType.trim().toLowerCase();
        switch (t)
        {
            case "diesel": c.fuelAfr = 14.5; c.fuelDensityGramPerL = 832.0; break;
            case "lpg":    c.fuelAfr = 15.5; c.fuelDensityGramPerL = 535.0; break;
            default:       c.fuelAfr = 14.7; c.fuelDensityGramPerL = 745.0; break; // gasoline
        }
    }

    private static void put(AiBridgeConfig c, String k, String v)
    {
        if (v != null) c.sinkParams.put(k, v);
    }

    private static int parseInt(SharedPreferences p, String key, int def)
    {
        try
        {
            return Integer.parseInt(p.getString(key, String.valueOf(def)).trim());
        }
        catch (Exception ex)
        {
            Log.w("AiBridge.Cfg", "bad int for " + key);
            return def;
        }
    }
}
