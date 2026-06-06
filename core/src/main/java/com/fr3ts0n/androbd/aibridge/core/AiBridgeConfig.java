package com.fr3ts0n.androbd.aibridge.core;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Runtime configuration for the AIBridge plugin (spec 6.6).
 *
 * <p>Holds the collection knobs (window, capture interval, buffer cap), the
 * active {@link ReportProfile} that governs what/how the frame is built, the
 * enabled output sinks and their parameters, and an optional prompt template.
 * The Android layer maps SharedPreferences onto this object; {@code :core}
 * stays free of Android types.</p>
 */
public final class AiBridgeConfig
{
    // Collection
    public long windowSeconds = 60;          // sliding window length
    public int maxSamplesPerSignal = 1200;   // memory cap (drop-oldest)
    public int captureIntervalSeconds = 0;   // 0 = manual trigger only

    // Fuel model for the computed fuel-rate item (spec S2). Default: gasoline.
    public double fuelAfr = 14.7;
    public double fuelDensityGramPerL = 745.0;

    // What/how to report
    public ReportProfile profile = ReportProfiles.defaultProfile();

    // Output sinks (ids interpreted by the Android layer): "clipboard",
    // "file", "http", "mqtt". At least one must be enabled.
    public final Set<String> enabledSinks = new LinkedHashSet<>();
    public final Map<String, String> sinkParams = new LinkedHashMap<>();

    // Optional prompt template wrapped around the JSON frame for LLM sinks.
    public String promptTemplate = "";

    public AiBridgeConfig()
    {
        enabledSinks.add("clipboard"); // minimal MVP sink
    }

    /** Effective sliding-window length, honoring a profile override. */
    public long effectiveWindowSeconds()
    {
        long o = profile != null ? profile.windowSecondsOverride() : 0;
        return o > 0 ? o : windowSeconds;
    }

    public boolean isSinkEnabled(String id) { return enabledSinks.contains(id); }

    public String sinkParam(String key, String fallback)
    {
        String v = sinkParams.get(key);
        return v != null ? v : fallback;
    }
}
