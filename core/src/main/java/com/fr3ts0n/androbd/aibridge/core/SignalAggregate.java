package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Windowed statistics for one signal: the semantic compression of a time
 * series into {@code last / min / max / mean / slope / n} (spec 6.3).
 *
 * <p>Carries the canonical key, group and unit so the frame builder, token
 * budgeter and UI table view can all share the same object. {@code slope} is in
 * value-units per second; {@code n} is the number of samples in the window and
 * is always reported for transparency (spec risk: slow adapters -> small n).</p>
 */
public final class SignalAggregate
{
    public final double last;
    public final double min;
    public final double max;
    public final double mean;
    public final double slope;
    public final int n;

    // Filled in by DataCollector when snapshotting.
    String key;
    String description;
    String unit = "";
    SignalGroup group = SignalGroup.OTHER;
    /** Raw window samples; only attached (and serialized) at FULL detail. */
    double[] samples;

    public SignalAggregate(double last, double min, double max, double mean,
                           double slope, int n)
    {
        this.last = last;
        this.min = min;
        this.max = max;
        this.mean = mean;
        this.slope = slope;
        this.n = n;
    }

    public String key() { return key; }
    public String description() { return description; }
    public String unit() { return unit; }
    public SignalGroup group() { return group; }

    /** Range of the window; 0 for a constant signal. */
    public double range() { return max - min; }

    /**
     * Serialize to the per-signal JSON object used in the frame at the given
     * {@link DetailLevel}, rounding to {@code decimals} fractional digits.
     *
     * <ul>
     *   <li>MINIMAL  -> {@code last (+unit)}</li>
     *   <li>STANDARD -> {@code last/min/max/mean/unit/n}</li>
     *   <li>EXTENDED -> standard {@code + slope}</li>
     *   <li>FULL     -> extended {@code + samples[]}</li>
     * </ul>
     */
    public Map<String, Object> toJsonMap(DetailLevel detail, int decimals)
    {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("last", Numbers.round(last, decimals));
        if (detail.includesAggregates())
        {
            m.put("min", Numbers.round(min, decimals));
            m.put("max", Numbers.round(max, decimals));
            m.put("mean", Numbers.round(mean, decimals));
        }
        if (detail.includesSlope())
        {
            double s = Numbers.round(slope, Math.max(decimals, 2));
            if (s != 0.0) m.put("slope", s);
        }
        if (unit != null && !unit.isEmpty())
        {
            m.put("unit", unit);
        }
        if (detail.includesAggregates())
        {
            m.put("n", n);
        }
        if (detail.includesSamples() && samples != null)
        {
            List<Object> raw = new ArrayList<>(samples.length);
            for (double v : samples) raw.add(Numbers.round(v, decimals));
            m.put("samples", raw);
        }
        return m;
    }
}
