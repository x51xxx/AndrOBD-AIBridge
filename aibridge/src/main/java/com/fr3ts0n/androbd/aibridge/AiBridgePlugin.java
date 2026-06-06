package com.fr3ts0n.androbd.aibridge;

import android.content.Intent;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.util.Log;

import com.fr3ts0n.androbd.aibridge.core.AiBridgeConfig;
import com.fr3ts0n.androbd.aibridge.core.AiFrame;
import com.fr3ts0n.androbd.aibridge.core.AiFrameBuilder;
import com.fr3ts0n.androbd.aibridge.core.DataCollector;
import com.fr3ts0n.androbd.aibridge.core.SignalCatalog;
import com.fr3ts0n.androbd.aibridge.core.VehicleInfo;
import com.fr3ts0n.androbd.aibridge.sink.SinkManager;
import com.fr3ts0n.androbd.plugin.Plugin;
import com.fr3ts0n.androbd.plugin.PluginInfo;

import java.io.File;
import java.util.Locale;

/**
 * AndrOBD AIBridge plugin (spec 6).
 *
 * <p>Consumes the host's unfiltered live-data stream into a {@link DataCollector}
 * ring buffer, and on a manual {@code ACTION} (or a configurable interval)
 * builds a compact {@code androbd.ai_frame.v1} frame via {@link AiFrameBuilder}
 * and fans it out through the enabled {@link SinkManager} sinks.</p>
 *
 * <p>FEATURES are auto-derived by {@link PluginInfo} from the interfaces we
 * implement: {@code PLUGIN_CONFIG | MANUAL_ACTION | DATA_UPDATE} (spec 6.1).</p>
 */
public class AiBridgePlugin
        extends Plugin
        implements Plugin.ConfigurationHandler,
                   Plugin.ActionHandler,
                   Plugin.DataReceiver,
                   SharedPreferences.OnSharedPreferenceChangeListener
{
    private static final String TAG = "AiBridgePlugin";

    static final PluginInfo myInfo = new PluginInfo(
            "AndrOBD AIBridge",
            AiBridgePlugin.class,
            "Aggregates live OBD data into compact AI-ready JSON frames",
            "Copyright (C) 2026 AndrOBD-AIBridge contributors",
            "GPLV3+",
            "https://github.com/x51xxx/androbd-aibridge");

    /** Live instance, so the table-view activity can capture on demand. */
    private static volatile AiBridgePlugin instance;

    private SharedPreferences prefs;
    private volatile AiBridgeConfig config = new AiBridgeConfig();
    private DataCollector collector;
    private AiFrameBuilder frameBuilder;
    private final SinkManager sinks = new SinkManager();
    private final DtcScanner dtcScanner = new DtcScanner();
    private final VehicleInfo vehicle = new VehicleInfo();

    /** Cyclic capture thread (active only when capture_interval &gt; 0). */
    private volatile boolean running = true;
    private final Thread captureThread = new Thread("aibridge-capture")
    {
        @Override public void run()
        {
            while (running)
            {
                try
                {
                    int interval = config.captureIntervalSeconds;
                    if (interval > 0)
                    {
                        Thread.sleep(interval * 1000L);
                        if (running && config.captureIntervalSeconds > 0) performAction();
                    }
                    else
                    {
                        Thread.sleep(1000L); // idle until manual trigger / config change
                    }
                }
                catch (InterruptedException ignored)
                {
                    return;
                }
                catch (RuntimeException ex)
                {
                    Log.e(TAG, "capture loop error", ex);
                }
            }
        }
    };

    @Override
    public void onCreate()
    {
        super.onCreate();
        prefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        config = ConfigStore.load(prefs);
        // Load any custom OBDb / per-make signal definitions (spec S3/S5, AC11).
        loadCustomSignalDefinitions();
        collector = new DataCollector(config.effectiveWindowSeconds(),
                config.maxSamplesPerSignal);
        collector.setFuelModel(config.fuelAfr, config.fuelDensityGramPerL);
        frameBuilder = new AiFrameBuilder();
        prefs.registerOnSharedPreferenceChangeListener(this);
        instance = this;
        captureThread.start();
        Log.i(TAG, "created, profile=" + config.profile.id());
    }

    @Override
    public void onDestroy()
    {
        running = false;
        captureThread.interrupt();
        if (instance == this) instance = null;
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
        super.onDestroy();
    }

    /** Running plugin instance, or {@code null} if the service is not active. */
    static AiBridgePlugin peek() { return instance; }

    @Override
    public PluginInfo getPluginInfo()
    {
        return myInfo;
    }

    // --- DataReceiver --------------------------------------------------------

    @Override
    public void onDataListUpdate(String csvString)
    {
        if (collector != null) collector.onDataListUpdate(csvString);
    }

    @Override
    public void onDataUpdate(String key, String value)
    {
        // Capture session-stable vehicle context out of the stream.
        String up = key == null ? "" : key.toUpperCase(Locale.ROOT);
        if (up.contains("VIN")) { vehicle.vin = value; return; }
        if (up.contains("PROTOCOL")) { vehicle.protocol = value; return; }
        // Best-effort DTC detection (codes arrive as data items on AndrOBD).
        if (dtcScanner.offer(key, value)) return;
        if (collector != null) collector.onDataUpdate(key, value);
    }

    // --- ActionHandler -------------------------------------------------------

    @Override
    public void performAction()
    {
        AiFrame frame = buildFrame();
        if (frame == null) return;
        sinks.dispatch(getApplicationContext(), frame, config);
        Log.i(TAG, "frame built: " + frame.signalCount() + " signals, "
                + frame.notes.size() + " notes");
    }

    /** Build the current frame, store it for the UI, and return it. */
    AiFrame buildFrame()
    {
        if (collector == null) return null;
        AiFrame frame = frameBuilder.build(
                collector, config,
                vehicle.isEmpty() ? null : vehicle,
                dtcScanner.activeDtcs(),
                null,   // pending DTCs: not separable from the stream (best-effort)
                null);  // freeze-frame: not exposed via the plugin stream
        FrameStore.set(frame);
        return frame;
    }

    /** Active config (for UI rendering: rounding, prompt template). */
    AiBridgeConfig currentConfig() { return config; }

    // --- ConfigurationHandler ------------------------------------------------

    @Override
    public void performConfigure()
    {
        Intent cfg = new Intent(getApplicationContext(), SettingsActivity.class);
        cfg.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(cfg);
    }

    // --- preferences ---------------------------------------------------------

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key)
    {
        config = ConfigStore.load(sp);
        if (collector != null)
        {
            collector.setWindowSeconds(config.effectiveWindowSeconds());
            collector.setMaxSamplesPerSignal(config.maxSamplesPerSignal);
            collector.setFuelModel(config.fuelAfr, config.fuelDensityGramPerL);
        }
        Log.i(TAG, "config reloaded, profile=" + config.profile.id()
                + ", interval=" + config.captureIntervalSeconds + "s");
    }

    /**
     * Load custom signal definitions from {@code <app-files>/custom/aibridge_signals.txt}
     * (OBDb / per-make sets) into the catalog, so proprietary injection /
     * transmission PIDs resolve to a stable key, group and unit (spec S3/S5).
     * Format: {@code KEY|group|unit|alias1,alias2,...} per line; '#' = comment.
     */
    private void loadCustomSignalDefinitions()
    {
        try
        {
            File f = new File(new File(getExternalFilesDir(null), "custom"),
                    "aibridge_signals.txt");
            if (!f.exists()) return;
            byte[] buf = new byte[(int) f.length()];
            try (java.io.FileInputStream in = new java.io.FileInputStream(f))
            {
                int read = in.read(buf);
                if (read <= 0) return;
            }
            int n = SignalCatalog.loadDefinitions(new String(buf, "UTF-8"));
            Log.i(TAG, "loaded " + n + " custom signal definitions");
        }
        catch (Exception ex)
        {
            Log.w(TAG, "failed to load custom signal definitions", ex);
        }
    }
}
