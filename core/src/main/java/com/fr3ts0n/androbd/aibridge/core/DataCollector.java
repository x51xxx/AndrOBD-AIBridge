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
    /** canonical key -> last numeric value (inputs for derived signals) */
    private final Map<String, Double> lastValue = new LinkedHashMap<>();

    // Fuel model for the computed fuel-rate item (default: gasoline).
    private double stoichAfr = 14.7;        // stoichiometric air/fuel ratio
    private double fuelDensityGramPerL = 745.0; // g/L
    /** True once the host provides a real FUEL_RATE (then we don't derive it). */
    private boolean fuelRateFromHost = false;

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
     * Configure the fuel model used to compute {@code FUEL_RATE} from MAF when
     * the vehicle does not report fuel rate directly (spec S2). Defaults to
     * gasoline (AFR 14.7, density 745 g/L); diesel is ~14.5 / ~832 g/L.
     */
    public void setFuelModel(double stoichAfr, double fuelDensityGramPerL)
    {
        synchronized (lock)
        {
            if (stoichAfr > 0) this.stoichAfr = stoichAfr;
            if (fuelDensityGramPerL > 0) this.fuelDensityGramPerL = fuelDensityGramPerL;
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
                    if (key != null) recordSample(key, v, clock.nowMs());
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
                recordSample(key, v, clock.nowMs());
            }
        }
    }

    /** Add a sample, remember the latest value, and refresh derived signals. */
    private void recordSample(String key, double v, long now)
    {
        windows.get(key).add(now, v);
        lastValue.put(key, v);
        updateDerived(key, now);
    }

    private void register(String rawName, String description, String units)
    {
        SignalCatalog.CanonicalSignal sig = SignalCatalog.resolve(rawName, description);
        String key = (sig != null) ? sig.key : rawName;
        SignalGroup group = (sig != null) ? sig.group
                                          : SignalCatalog.groupFor(rawName, description);
        String unit = SignalCatalog.normalizeUnit(units);
        if (unit.isEmpty() && sig != null) unit = sig.unit;

        if (SignalCatalog.FUEL_RATE.equals(key)) fuelRateFromHost = true;

        descriptors.put(key, new SignalDescriptor(key, rawName, description, unit, group));
        rawToKey.put(normalizeName(rawName), key);
        if (!windows.containsKey(key))
        {
            windows.put(key, new SignalWindow(windowMs, maxSamplesPerSignal));
        }
    }

    // --- Derived signals (spec S2: fuel consumption) -------------------------

    /**
     * Recompute derived signals affected by a change to {@code key}:
     * {@code FUEL_RATE} from MAF (when the vehicle lacks the fuel-rate PID) and
     * {@code FUEL_ECONOMY} (L/100km) from fuel rate + speed.
     */
    private void updateDerived(String key, long now)
    {
        boolean fuelRateDerived = false;
        if (SignalCatalog.MAF.equals(key) && !fuelRateFromHost)
        {
            Double maf = lastValue.get(SignalCatalog.MAF); // g/s
            if (maf != null && maf >= 0)
            {
                // fuel mass flow = MAF / AFR (g/s) -> L/h via density
                double fuelRate = (maf / stoichAfr) * 3600.0 / fuelDensityGramPerL;
                addDerivedSample(SignalCatalog.FUEL_RATE, fuelRate, now);
                fuelRateDerived = true;
            }
        }
        if (fuelRateDerived
                || SignalCatalog.FUEL_RATE.equals(key)
                || SignalCatalog.SPEED.equals(key))
        {
            computeEconomy(now);
        }
    }

    private void computeEconomy(long now)
    {
        Double rate = lastValue.get(SignalCatalog.FUEL_RATE);  // L/h
        Double speed = lastValue.get(SignalCatalog.SPEED);     // km/h
        if (rate == null || speed == null || rate < 0) return;
        if (speed < 3.0) return; // economy undefined at standstill / idle
        double economy = rate / speed * 100.0; // L/100km
        addDerivedSample(SignalCatalog.FUEL_ECONOMY, economy, now);
    }

    private void addDerivedSample(String key, double value, long now)
    {
        if (!descriptors.containsKey(key))
        {
            SignalCatalog.CanonicalSignal def = SignalCatalog.byKey(key);
            SignalGroup group = def != null ? def.group : SignalGroup.OTHER;
            String unit = def != null ? def.unit : "";
            descriptors.put(key, new SignalDescriptor(key, key, "computed", unit, group));
            rawToKey.put(normalizeName(key), key);
            windows.put(key, new SignalWindow(windowMs, maxSamplesPerSignal));
        }
        windows.get(key).add(now, value);
        lastValue.put(key, value);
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
