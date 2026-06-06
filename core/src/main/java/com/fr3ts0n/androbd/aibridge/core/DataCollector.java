package com.fr3ts0n.androbd.aibridge.core;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Collects the host's unfiltered data stream into per-signal sliding windows
 * (spec 6.2). The host pushes updates without filtering; all aggregation lives
 * here.
 *
 * <p>Thread-safe: {@link #onDataListUpdate} and {@link #onDataUpdate} are called
 * from the plugin Service thread while {@link #snapshot} may be called from the
 * action/timer thread. A single intrinsic lock guards the maps and windows.</p>
 */
public final class DataCollector
{
    private final Object lock = new Object();
    private final Clock clock;

    private long windowMs;
    private int maxSamplesPerSignal;

    /** canonical key -> descriptor */
    private final Map<String, SignalDescriptor> descriptors = new LinkedHashMap<>();
    /** canonical key -> sliding window */
    private final Map<String, SignalWindow> windows = new LinkedHashMap<>();
    /** normalized raw mnemonic -> canonical key (routing for DATA updates) */
    private final Map<String, String> rawToKey = new LinkedHashMap<>();
    /** canonical key -> last textual value (for non-numeric items, e.g. VIN) */
    private final Map<String, String> lastText = new LinkedHashMap<>();

    public DataCollector(long windowSeconds, int maxSamplesPerSignal)
    {
        this(windowSeconds, maxSamplesPerSignal, Clock.SYSTEM);
    }

    public DataCollector(long windowSeconds, int maxSamplesPerSignal, Clock clock)
    {
        this.windowMs = Math.max(1, windowSeconds) * 1000L;
        this.maxSamplesPerSignal = Math.max(1, maxSamplesPerSignal);
        this.clock = clock;
    }

    /** Reconfigure the sliding window length (seconds) at runtime. */
    public void setWindowSeconds(long windowSeconds)
    {
        synchronized (lock)
        {
            this.windowMs = Math.max(1, windowSeconds) * 1000L;
            for (SignalWindow w : windows.values()) w.setWindowMs(windowMs);
        }
    }

    public void setMaxSamplesPerSignal(int maxSamples)
    {
        synchronized (lock)
        {
            this.maxSamplesPerSignal = Math.max(1, maxSamples);
            for (SignalWindow w : windows.values()) w.setMaxSamples(this.maxSamplesPerSignal);
        }
    }

    /**
     * Handle a host {@code DATALIST}: CSV lines of
     * {@code mnemonic;description;value;units} (one item per line). Builds /
     * refreshes the signal registry.
     */
    public void onDataListUpdate(String csv)
    {
        if (csv == null) return;
        synchronized (lock)
        {
            for (String line : csv.split("\\r?\\n"))
            {
                if (line.trim().isEmpty()) continue;
                // -1 keeps trailing empty fields (e.g. missing units)
                String[] f = line.split(";", -1);
                String name = f.length > 0 ? f[0].trim() : "";
                if (name.isEmpty()) continue;
                String desc = f.length > 1 ? f[1].trim() : "";
                // The 3rd column is the current value; the last column is units.
                String value = f.length > 2 ? f[2].trim() : "";
                String units = f.length > 3 ? f[f.length - 1].trim() : "";
                register(name, desc, units);
                // Seed the window with the initial value if numeric.
                double v = Numbers.parseLeadingNumber(value);
                if (!Double.isNaN(v))
                {
                    String key = rawToKey.get(normalizeName(name));
                    if (key != null) windows.get(key).add(clock.nowMs(), v);
                }
            }
        }
    }

    /**
     * Handle a host {@code DATA} update ({@code key=value} already split by the
     * framework). Records a timestamped sample into the matching window.
     */
    public void onDataUpdate(String name, String value)
    {
        if (name == null) return;
        synchronized (lock)
        {
            String norm = normalizeName(name);
            String key = rawToKey.get(norm);
            if (key == null)
            {
                // Unknown item (no prior DATALIST) -> register lazily.
                register(name, "", "");
                key = rawToKey.get(norm);
            }
            lastText.put(key, value);
            double v = Numbers.parseLeadingNumber(value);
            if (!Double.isNaN(v))
            {
                windows.get(key).add(clock.nowMs(), v);
            }
        }
    }

    private void register(String rawName, String description, String units)
    {
        SignalCatalog.CanonicalSignal sig = SignalCatalog.resolve(rawName, description);
        String key = (sig != null) ? sig.key : rawName;
        SignalGroup group = (sig != null) ? sig.group : SignalGroup.OTHER;
        String unit = SignalCatalog.normalizeUnit(units);
        if (unit.isEmpty() && sig != null) unit = sig.unit;

        descriptors.put(key, new SignalDescriptor(key, rawName, description, unit, group));
        rawToKey.put(normalizeName(rawName), key);
        if (!windows.containsKey(key))
        {
            windows.put(key, new SignalWindow(windowMs, maxSamplesPerSignal));
        }
    }

    /** Latest textual value for a canonical key (e.g. VIN), or {@code null}. */
    public String latestText(String key)
    {
        synchronized (lock) { return lastText.get(key); }
    }

    /**
     * Aggregate snapshot of every signal that currently has samples, keyed by
     * canonical key. Each {@link SignalAggregate} is decorated with its key,
     * description, unit and group.
     */
    public Map<String, SignalAggregate> snapshot()
    {
        return snapshot(false);
    }

    /**
     * Aggregate snapshot of every signal that currently has samples.
     *
     * @param includeSamples when {@code true}, the raw window values are
     *        attached to each aggregate (needed for FULL-detail reports).
     */
    public Map<String, SignalAggregate> snapshot(boolean includeSamples)
    {
        long now = clock.nowMs();
        Map<String, SignalAggregate> out = new LinkedHashMap<>();
        synchronized (lock)
        {
            for (Map.Entry<String, SignalWindow> e : windows.entrySet())
            {
                SignalWindow w = e.getValue();
                SignalAggregate agg = w.aggregate(now);
                if (agg == null) continue;
                SignalDescriptor d = descriptors.get(e.getKey());
                agg.key = e.getKey();
                if (d != null)
                {
                    agg.description = d.description;
                    agg.unit = d.unit;
                    agg.group = d.group;
                }
                if (includeSamples) agg.samples = w.values();
                out.put(e.getKey(), agg);
            }
        }
        return out;
    }

    /** Number of registered signals (for diagnostics/UI). */
    public int signalCount()
    {
        synchronized (lock) { return descriptors.size(); }
    }

    private static String normalizeName(String n)
    {
        return n == null ? "" : n.trim().toUpperCase(Locale.ROOT);
    }
}
