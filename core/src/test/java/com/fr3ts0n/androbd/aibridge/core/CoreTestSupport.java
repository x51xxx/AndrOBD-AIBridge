package com.fr3ts0n.androbd.aibridge.core;

/** Shared helpers for the core unit tests. */
final class CoreTestSupport
{
    private CoreTestSupport() {}

    /** A clock we can advance deterministically in tests. */
    static final class MutableClock implements Clock
    {
        long t;
        MutableClock(long start) { this.t = start; }
        @Override public long nowMs() { return t; }
        void advance(long ms) { t += ms; }
    }

    /** Feed {@code count} numeric samples of {@code name} spaced {@code stepMs} apart. */
    static void feed(DataCollector c, MutableClock clk, String name,
                     double[] values, long stepMs)
    {
        for (double v : values)
        {
            c.onDataUpdate(name, String.valueOf(v));
            clk.advance(stepMs);
        }
    }

    /** Build a decorated aggregate directly (for diagnostic-rule tests). */
    static SignalAggregate agg(String key, SignalGroup group,
                               double min, double max, double mean)
    {
        SignalAggregate a = new SignalAggregate(mean, min, max, mean, 0.0, 10);
        a.key = key;
        a.group = group;
        return a;
    }
}
