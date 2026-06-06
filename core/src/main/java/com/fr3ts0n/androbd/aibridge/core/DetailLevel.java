package com.fr3ts0n.androbd.aibridge.core;

/**
 * How much per-signal information a report profile emits — the "detail" knob
 * that trades token budget for analytical depth.
 *
 * <ul>
 *   <li>{@link #MINIMAL}  — {@code last} (+ unit). Dashboard-style snapshot.</li>
 *   <li>{@link #STANDARD} — {@code last/min/max/mean/n} (+ unit). The default
 *       windowed aggregate from the spec schema.</li>
 *   <li>{@link #EXTENDED} — standard plus {@code slope} (trend) for time-series
 *       reasoning.</li>
 *   <li>{@link #FULL}     — extended plus the raw {@code samples} array, for
 *       deep analysis where the agent should see the full window. Most verbose;
 *       "collect as much as possible".</li>
 * </ul>
 */
public enum DetailLevel
{
    MINIMAL("minimal"),
    STANDARD("standard"),
    EXTENDED("extended"),
    FULL("full");

    private final String id;

    DetailLevel(String id) { this.id = id; }

    public String id() { return id; }

    public boolean includesAggregates() { return this != MINIMAL; }
    public boolean includesSlope() { return this == EXTENDED || this == FULL; }
    public boolean includesSamples() { return this == FULL; }

    public static DetailLevel fromId(String id, DetailLevel fallback)
    {
        if (id != null)
        {
            for (DetailLevel d : values())
            {
                if (d.id.equalsIgnoreCase(id.trim())) return d;
            }
        }
        return fallback;
    }
}
