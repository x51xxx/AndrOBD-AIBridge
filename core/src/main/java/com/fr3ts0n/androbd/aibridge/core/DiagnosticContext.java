package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Read-only view passed to {@link DiagnosticRule}s: the full signal snapshot
 * plus active/pending DTCs. Rules query signals by canonical key and inspect
 * DTC code prefixes. Evaluation always runs against the complete snapshot (not
 * the token-budgeted subset) so derived notes use all available evidence.
 */
public final class DiagnosticContext
{
    private final Map<String, SignalAggregate> signals;
    private final List<Dtc> active;
    private final List<Dtc> pending;

    public DiagnosticContext(Map<String, SignalAggregate> signals,
                             List<Dtc> active, List<Dtc> pending)
    {
        this.signals = signals;
        this.active = active != null ? active : new ArrayList<>();
        this.pending = pending != null ? pending : new ArrayList<>();
    }

    public boolean has(String key) { return signals.containsKey(key); }

    public SignalAggregate get(String key) { return signals.get(key); }

    /** Window mean for {@code key}, or {@code fallback} when absent. */
    public double mean(String key, double fallback)
    {
        SignalAggregate a = signals.get(key);
        return a != null ? a.mean : fallback;
    }

    public double max(String key, double fallback)
    {
        SignalAggregate a = signals.get(key);
        return a != null ? a.max : fallback;
    }

    public double range(String key, double fallback)
    {
        SignalAggregate a = signals.get(key);
        return a != null ? a.range() : fallback;
    }

    /** True if any active/pending DTC starts with one of {@code prefixes}. */
    public boolean hasDtcPrefix(String... prefixes)
    {
        return firstDtcWithPrefix(prefixes) != null;
    }

    /** First active-or-pending DTC code matching any prefix, or {@code null}. */
    public String firstDtcWithPrefix(String... prefixes)
    {
        for (Dtc d : allDtcs())
        {
            String c = d.code.toUpperCase(Locale.ROOT);
            for (String p : prefixes)
            {
                if (c.startsWith(p.toUpperCase(Locale.ROOT))) return c;
            }
        }
        return null;
    }

    public List<Dtc> allDtcs()
    {
        List<Dtc> all = new ArrayList<>(active.size() + pending.size());
        all.addAll(active);
        all.addAll(pending);
        return all;
    }

    /** Engine considered "warm" (closed loop) when ECT mean &gt; 60 degC or unknown. */
    public boolean engineWarm()
    {
        return !has(SignalCatalog.ECT) || mean(SignalCatalog.ECT, 90) > 60;
    }

    /** Engine considered running when RPM mean &gt; 400 or RPM unknown. */
    public boolean engineRunning()
    {
        return !has(SignalCatalog.RPM) || mean(SignalCatalog.RPM, 800) > 400;
    }

    /** Engine considered at idle (running and below ~1100 rpm). */
    public boolean atIdle()
    {
        return has(SignalCatalog.RPM) && mean(SignalCatalog.RPM, 800) < 1100
                && mean(SignalCatalog.RPM, 800) > 300;
    }
}
