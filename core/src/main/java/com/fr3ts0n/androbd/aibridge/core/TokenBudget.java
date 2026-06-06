package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Token-budget reduction (spec 6.4): given the eligible signals for a profile,
 * keep the most relevant ones so the frame stays compact.
 *
 * <p>Relevance favours signals the profile explicitly whitelisted and signals
 * that are actually moving (a flat reading carries little information). When
 * {@code dropUnchanged} is set, near-constant non-whitelisted signals are
 * removed outright; otherwise they are merely de-prioritised. Finally the
 * top-N by score is kept when {@code maxSignals > 0}.</p>
 */
public final class TokenBudget
{
    private TokenBudget() {}

    private static final double FLAT_EPS = 1e-6;

    /**
     * Filter and rank {@code eligible} (already group/key filtered) signals.
     * Returns a new ordered map of the survivors, highest relevance first.
     */
    public static Map<String, SignalAggregate> apply(
            Map<String, SignalAggregate> eligible, ReportProfile profile)
    {
        boolean whitelistMode = !profile.signalKeys().isEmpty();
        boolean dropUnchanged = profile.dropUnchanged();
        int maxSignals = profile.maxSignals();

        List<SignalAggregate> list = new ArrayList<>(eligible.values());

        // Optionally drop flat, non-whitelisted signals entirely.
        if (dropUnchanged)
        {
            list.removeIf(a ->
                    !(whitelistMode && profile.signalKeys().contains(a.key))
                    && Math.abs(a.range()) <= FLAT_EPS);
        }

        // Score: whitelisted signals always rank first; then by normalised
        // variation (range relative to magnitude), then by sample count.
        list.sort(Comparator
                .comparingDouble((SignalAggregate a) -> -relevance(a, profile)));

        if (maxSignals > 0 && list.size() > maxSignals)
        {
            list = list.subList(0, maxSignals);
        }

        Map<String, SignalAggregate> out = new LinkedHashMap<>();
        for (SignalAggregate a : list) out.put(a.key, a);
        return out;
    }

    private static double relevance(SignalAggregate a, ReportProfile profile)
    {
        double score = 0;
        if (profile.signalKeys().contains(a.key)) score += 1_000_000;
        double denom = Math.max(1.0, Math.abs(a.mean));
        score += (a.range() / denom);     // normalised variation
        score += Math.min(a.n, 1000) * 1e-4; // slight preference for more data
        return score;
    }
}
