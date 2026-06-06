package com.fr3ts0n.androbd.aibridge.core;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * A diagnostic <b>report profile</b> — a reusable template that declares, for a
 * given analysis goal, <i>which</i> data to collect, in <i>what</i> sections /
 * format, and at <i>what</i> level of detail.
 *
 * <p>Profiles are how the user selectively gathers "as much information as
 * useful" for the agent without hand-tuning every knob: pick "Fuel system
 * diagnostic" or "Full vehicle snapshot" and the frame builder applies the
 * right signal selection, detail level, sections and token budget.</p>
 *
 * <p>Selection semantics:</p>
 * <ul>
 *   <li>{@link #groups} — empty means "all groups"; otherwise only these groups
 *       are eligible.</li>
 *   <li>{@link #signalKeys} — empty means "all signals within the eligible
 *       groups"; otherwise restrict to exactly these canonical keys (still
 *       intersected with {@code groups}).</li>
 *   <li>{@link #maxSignals} — 0 means unbounded; otherwise the token budget
 *       keeps the top-N most relevant signals.</li>
 * </ul>
 *
 * Immutable; build via {@link Builder}.
 */
public final class ReportProfile
{
    private final String id;
    private final String name;
    private final String description;
    private final Set<SignalGroup> groups;
    private final Set<String> signalKeys;
    private final DetailLevel detail;
    private final boolean includeDtc;
    private final boolean includeFreezeFrame;
    private final boolean includeVehicle;
    private final boolean includeNotes;
    private final boolean dropUnchanged;
    private final int rounding;
    private final int maxSignals;
    private final long windowSecondsOverride;

    private ReportProfile(Builder b)
    {
        this.id = b.id;
        this.name = b.name;
        this.description = b.description;
        this.groups = Collections.unmodifiableSet(b.groups.isEmpty()
                ? EnumSet.noneOf(SignalGroup.class) : EnumSet.copyOf(b.groups));
        this.signalKeys = Collections.unmodifiableSet(new LinkedHashSet<>(b.signalKeys));
        this.detail = b.detail;
        this.includeDtc = b.includeDtc;
        this.includeFreezeFrame = b.includeFreezeFrame;
        this.includeVehicle = b.includeVehicle;
        this.includeNotes = b.includeNotes;
        this.dropUnchanged = b.dropUnchanged;
        this.rounding = b.rounding;
        this.maxSignals = b.maxSignals;
        this.windowSecondsOverride = b.windowSecondsOverride;
    }

    public String id() { return id; }
    public String name() { return name; }
    public String description() { return description; }
    public Set<SignalGroup> groups() { return groups; }
    public Set<String> signalKeys() { return signalKeys; }
    public DetailLevel detail() { return detail; }
    public boolean includeDtc() { return includeDtc; }
    public boolean includeFreezeFrame() { return includeFreezeFrame; }
    public boolean includeVehicle() { return includeVehicle; }
    public boolean includeNotes() { return includeNotes; }
    public boolean dropUnchanged() { return dropUnchanged; }
    public int rounding() { return rounding; }
    public int maxSignals() { return maxSignals; }
    public long windowSecondsOverride() { return windowSecondsOverride; }

    /** True when this profile may emit a signal of the given group. */
    public boolean allowsGroup(SignalGroup g)
    {
        return groups.isEmpty() || groups.contains(g);
    }

    /** True when the given canonical key is eligible (group + key filters). */
    public boolean allowsKey(String key, SignalGroup group)
    {
        if (!allowsGroup(group)) return false;
        return signalKeys.isEmpty() || signalKeys.contains(key);
    }

    public Builder toBuilder()
    {
        return new Builder(id, name)
                .description(description)
                .groups(groups)
                .signalKeys(signalKeys)
                .detail(detail)
                .includeDtc(includeDtc)
                .includeFreezeFrame(includeFreezeFrame)
                .includeVehicle(includeVehicle)
                .includeNotes(includeNotes)
                .dropUnchanged(dropUnchanged)
                .rounding(rounding)
                .maxSignals(maxSignals)
                .windowSecondsOverride(windowSecondsOverride);
    }

    public static Builder builder(String id, String name)
    {
        return new Builder(id, name);
    }

    /** Mutable builder with sensible STANDARD defaults. */
    public static final class Builder
    {
        private final String id;
        private final String name;
        private String description = "";
        private final Set<SignalGroup> groups = EnumSet.noneOf(SignalGroup.class);
        private final Set<String> signalKeys = new LinkedHashSet<>();
        private DetailLevel detail = DetailLevel.STANDARD;
        private boolean includeDtc = true;
        private boolean includeFreezeFrame = true;
        private boolean includeVehicle = true;
        private boolean includeNotes = true;
        private boolean dropUnchanged = false;
        private int rounding = 2;
        private int maxSignals = 0;          // unbounded
        private long windowSecondsOverride = 0; // use collector default

        Builder(String id, String name) { this.id = id; this.name = name; }

        public Builder description(String d) { this.description = d; return this; }
        public Builder groups(SignalGroup... g)
        {
            for (SignalGroup x : g) groups.add(x);
            return this;
        }
        public Builder groups(Set<SignalGroup> g) { groups.addAll(g); return this; }
        public Builder signalKeys(String... k)
        {
            for (String x : k) signalKeys.add(x);
            return this;
        }
        public Builder signalKeys(Set<String> k) { signalKeys.addAll(k); return this; }
        public Builder detail(DetailLevel d) { this.detail = d; return this; }
        public Builder includeDtc(boolean v) { this.includeDtc = v; return this; }
        public Builder includeFreezeFrame(boolean v) { this.includeFreezeFrame = v; return this; }
        public Builder includeVehicle(boolean v) { this.includeVehicle = v; return this; }
        public Builder includeNotes(boolean v) { this.includeNotes = v; return this; }
        public Builder dropUnchanged(boolean v) { this.dropUnchanged = v; return this; }
        public Builder rounding(int d) { this.rounding = Math.max(0, d); return this; }
        public Builder maxSignals(int n) { this.maxSignals = Math.max(0, n); return this; }
        public Builder windowSecondsOverride(long s) { this.windowSecondsOverride = Math.max(0, s); return this; }

        public ReportProfile build() { return new ReportProfile(this); }
    }
}
