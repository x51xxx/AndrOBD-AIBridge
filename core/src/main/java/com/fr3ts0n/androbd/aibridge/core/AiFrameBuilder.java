package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Assembles an {@link AiFrame} from a {@link DataCollector} snapshot plus DTC /
 * freeze-frame / vehicle context, governed by a {@link ReportProfile}
 * (selection, detail, sections, token budget) and enriched with derived
 * {@link Finding} notes from a {@link DiagnosticEngine}.
 *
 * <p>Pipeline (spec 6.3/6.4):</p>
 * <ol>
 *   <li>snapshot all signals (with raw samples when the profile is FULL);</li>
 *   <li>run diagnostics over the <i>complete</i> snapshot (notes use all data);</li>
 *   <li>filter to the profile's eligible groups/keys;</li>
 *   <li>apply the token budget (top-N, drop-unchanged);</li>
 *   <li>group survivors and attach the selected sections.</li>
 * </ol>
 */
public final class AiFrameBuilder
{
    private final DiagnosticEngine diagnostics;
    private final Clock clock;

    public AiFrameBuilder()
    {
        this(StandardDiagnostics.defaultEngine(), Clock.SYSTEM);
    }

    public AiFrameBuilder(DiagnosticEngine diagnostics, Clock clock)
    {
        this.diagnostics = diagnostics;
        this.clock = clock;
    }

    /** Convenience overload without DTC / freeze-frame / vehicle context. */
    public AiFrame build(DataCollector collector, AiBridgeConfig config)
    {
        return build(collector, config, null, null, null, null);
    }

    public AiFrame build(DataCollector collector,
                         AiBridgeConfig config,
                         VehicleInfo vehicle,
                         List<Dtc> activeDtc,
                         List<Dtc> pendingDtc,
                         Map<String, Object> freezeFrame)
    {
        ReportProfile profile = config.profile != null
                ? config.profile : ReportProfiles.defaultProfile();

        AiFrame frame = new AiFrame();
        frame.capturedAtMs = clock.nowMs();
        frame.windowSeconds = config.effectiveWindowSeconds();
        frame.profileId = profile.id();
        frame.detail = profile.detail();
        frame.rounding = profile.rounding();
        frame.includeDtc = profile.includeDtc();
        frame.includeFreezeFrame = profile.includeFreezeFrame();
        frame.includeVehicle = profile.includeVehicle();

        // 1. snapshot (raw samples only when needed -> FULL detail)
        Map<String, SignalAggregate> all =
                collector.snapshot(profile.detail().includesSamples());

        // 2. diagnostics over the complete snapshot
        if (profile.includeNotes())
        {
            DiagnosticContext ctx = new DiagnosticContext(all, activeDtc, pendingDtc);
            for (Finding f : diagnostics.evaluate(ctx))
            {
                frame.notes.add(f.toNote());
            }
        }

        // 3. filter to eligible signals for this profile
        Map<String, SignalAggregate> eligible = new java.util.LinkedHashMap<>();
        for (SignalAggregate a : all.values())
        {
            if (profile.allowsKey(a.key(), a.group()))
            {
                eligible.put(a.key(), a);
            }
        }

        // 4. token budget
        Map<String, SignalAggregate> kept = TokenBudget.apply(eligible, profile);

        // 5. group survivors
        for (SignalAggregate a : kept.values())
        {
            frame.addSignal(a);
        }

        // sections
        if (profile.includeVehicle()) frame.vehicle = vehicle;
        if (profile.includeDtc())
        {
            if (activeDtc != null) frame.activeDtc = new ArrayList<>(activeDtc);
            if (pendingDtc != null) frame.pendingDtc = new ArrayList<>(pendingDtc);
            if (profile.includeFreezeFrame() && freezeFrame != null)
            {
                frame.freezeFrame.putAll(freezeFrame);
            }
        }
        return frame;
    }
}
