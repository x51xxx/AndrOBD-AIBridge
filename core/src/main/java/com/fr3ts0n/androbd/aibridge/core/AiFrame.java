package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory model of an {@code androbd.ai_frame.v1} document (spec 9).
 *
 * <p>Built by {@link AiFrameBuilder} and shared by every consumer: the plugin
 * sinks serialize it via {@link AiFrameSerializer}, and the UI table view reads
 * its grouped {@link SignalAggregate}s directly, guaranteeing the two never
 * diverge (spec 7 / S7).</p>
 */
public final class AiFrame
{
    public static final String SCHEMA = "androbd.ai_frame.v1";

    public long capturedAtMs;
    public long windowSeconds;
    public String profileId;
    public DetailLevel detail = DetailLevel.STANDARD;
    public int rounding = 2;

    public VehicleInfo vehicle;
    public List<Dtc> activeDtc = new ArrayList<>();
    public List<Dtc> pendingDtc = new ArrayList<>();
    public Map<String, Object> freezeFrame = new LinkedHashMap<>();

    /** group -> (canonical key -> aggregate), insertion ordered. */
    public final Map<SignalGroup, Map<String, SignalAggregate>> signals =
            new LinkedHashMap<>();

    public final List<String> notes = new ArrayList<>();

    public boolean includeDtc = true;
    public boolean includeFreezeFrame = true;
    public boolean includeVehicle = true;

    /** Add an aggregate under its group. */
    void addSignal(SignalAggregate agg)
    {
        signals.computeIfAbsent(agg.group(), g -> new LinkedHashMap<>())
               .put(agg.key(), agg);
    }

    /** Total number of signals across all groups. */
    public int signalCount()
    {
        int n = 0;
        for (Map<String, SignalAggregate> g : signals.values()) n += g.size();
        return n;
    }

    /**
     * Build the ordered JSON value tree for this frame. Empty groups and empty
     * sections are omitted (spec 9: "omit empty groups").
     */
    public Map<String, Object> toJsonMap()
    {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema", SCHEMA);
        root.put("captured_at", IsoTime.format(capturedAtMs));
        root.put("window_seconds", windowSeconds);
        if (profileId != null && !profileId.isEmpty())
        {
            root.put("profile", profileId);
        }
        root.put("detail", detail.id());

        if (includeVehicle && vehicle != null && !vehicle.isEmpty())
        {
            root.put("vehicle", vehicle.toJsonMap());
        }

        if (includeDtc && (!activeDtc.isEmpty() || !pendingDtc.isEmpty()
                || (includeFreezeFrame && !freezeFrame.isEmpty())))
        {
            Map<String, Object> dtc = new LinkedHashMap<>();
            dtc.put("active", dtcList(activeDtc));
            dtc.put("pending", dtcList(pendingDtc));
            if (includeFreezeFrame && !freezeFrame.isEmpty())
            {
                dtc.put("freeze_frame", freezeFrame);
            }
            root.put("dtc", dtc);
        }

        Map<String, Object> sigOut = new LinkedHashMap<>();
        for (Map.Entry<SignalGroup, Map<String, SignalAggregate>> ge : signals.entrySet())
        {
            if (ge.getValue().isEmpty()) continue;
            Map<String, Object> groupMap = new LinkedHashMap<>();
            for (Map.Entry<String, SignalAggregate> se : ge.getValue().entrySet())
            {
                groupMap.put(se.getKey(), se.getValue().toJsonMap(detail, rounding));
            }
            sigOut.put(ge.getKey().jsonKey(), groupMap);
        }
        if (!sigOut.isEmpty())
        {
            root.put("signals", sigOut);
        }

        if (!notes.isEmpty())
        {
            root.put("notes", new ArrayList<Object>(notes));
        }
        return root;
    }

    private static List<Object> dtcList(List<Dtc> dtcs)
    {
        List<Object> out = new ArrayList<>(dtcs.size());
        for (Dtc d : dtcs) out.add(d.toJsonMap());
        return out;
    }
}
