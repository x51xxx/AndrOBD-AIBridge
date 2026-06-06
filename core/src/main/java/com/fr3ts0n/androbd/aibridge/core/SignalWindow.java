package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * Time- and size-bounded ring buffer of samples for a single signal.
 *
 * <p>Implements the collection requirement (spec 6.2): records
 * {@code (timestamp, value)} into a sliding window (default 60 s) with a memory
 * cap, dropping the oldest samples first. All access is guarded by an external
 * lock held by {@link DataCollector}; this class itself is not synchronized.</p>
 */
final class SignalWindow
{
    private static final class Point
    {
        final long t;       // epoch millis
        final double v;
        Point(long t, double v) { this.t = t; this.v = v; }
    }

    private final Deque<Point> points = new ArrayDeque<>();
    private long windowMs;
    private int maxSamples;

    SignalWindow(long windowMs, int maxSamples)
    {
        this.windowMs = windowMs;
        this.maxSamples = maxSamples;
    }

    void setWindowMs(long windowMs) { this.windowMs = windowMs; }
    void setMaxSamples(int maxSamples) { this.maxSamples = maxSamples; }

    /** Append a sample and evict anything outside the window / cap. */
    void add(long timestampMs, double value)
    {
        if (Double.isNaN(value)) return; // ignore non-numeric updates
        points.addLast(new Point(timestampMs, value));
        evict(timestampMs);
    }

    private void evict(long now)
    {
        long cutoff = now - windowMs;
        // drop by age
        while (!points.isEmpty() && points.peekFirst().t < cutoff)
        {
            points.pollFirst();
        }
        // drop by size (memory cap)
        while (points.size() > maxSamples)
        {
            points.pollFirst();
        }
    }

    boolean isEmpty() { return points.isEmpty(); }

    /**
     * Compute the windowed aggregate relative to {@code now}, dropping any
     * stale samples first. Returns {@code null} when no samples remain.
     */
    SignalAggregate aggregate(long now)
    {
        evict(now);
        if (points.isEmpty()) return null;

        int n = points.size();
        double last = points.peekLast().v;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double sum = 0.0;

        // For slope (least-squares over time in seconds), accumulate sums.
        long t0 = points.peekFirst().t;
        double sx = 0, sy = 0, sxx = 0, sxy = 0;
        for (Point p : points)
        {
            double x = (p.t - t0) / 1000.0; // seconds since window start
            double y = p.v;
            if (y < min) min = y;
            if (y > max) max = y;
            sum += y;
            sx += x; sy += y; sxx += x * x; sxy += x * y;
        }
        double mean = sum / n;
        double slope = 0.0;
        double denom = (n * sxx) - (sx * sx);
        if (n >= 2 && Math.abs(denom) > 1e-9)
        {
            slope = ((n * sxy) - (sx * sy)) / denom; // value units per second
        }
        return new SignalAggregate(last, min, max, mean, slope, n);
    }

    /** Snapshot of raw values (used by tests / variance-style diagnostics). */
    double[] values()
    {
        double[] out = new double[points.size()];
        int i = 0;
        for (Iterator<Point> it = points.iterator(); it.hasNext(); )
        {
            out[i++] = it.next().v;
        }
        return out;
    }
}
