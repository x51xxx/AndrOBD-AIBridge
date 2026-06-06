package com.fr3ts0n.androbd.aibridge.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.fr3ts0n.androbd.aibridge.core.SignalCatalog.*;

/**
 * Built-in library of {@link ReportProfile}s, each targeting one of the
 * researched diagnostic scenarios. Users pick a profile to control exactly
 * what the agent receives. Custom profiles can be added at runtime via
 * {@link #register(ReportProfile)}.
 */
public final class ReportProfiles
{
    /** Maximum information: every group, full detail incl. raw samples. */
    public static final ReportProfile FULL_SNAPSHOT = ReportProfile
            .builder("full_snapshot", "Full vehicle snapshot")
            .description("Everything available, full detail with raw samples - "
                    + "richest input for deep agent analysis")
            .detail(DetailLevel.FULL)
            .rounding(2)
            .maxSignals(0)
            .build();

    /** Balanced default: all groups, standard aggregates, modest budget. */
    public static final ReportProfile OVERVIEW = ReportProfile
            .builder("overview", "Overview")
            .description("All groups, standard aggregates - balanced default frame")
            .detail(DetailLevel.STANDARD)
            .dropUnchanged(true)
            .maxSignals(24)
            .build();

    /** Quick dashboard: latest values only, compact. */
    public static final ReportProfile DASHBOARD = ReportProfile
            .builder("dashboard", "Dashboard (latest only)")
            .description("Latest value per signal only - smallest frame")
            .detail(DetailLevel.MINIMAL)
            .includeNotes(false)
            .maxSignals(16)
            .build();

    /** Fuel-system diagnostic: trims, O2, MAF/MAP, load, rpm (lean/rich/vacuum). */
    public static final ReportProfile FUEL_SYSTEM = ReportProfile
            .builder("fuel_system", "Fuel system diagnostic")
            .description("Fuel trims, O2, MAF/MAP, load and rpm for lean/rich and "
                    + "vacuum-leak analysis")
            .groups(SignalGroup.FUEL, SignalGroup.EMISSIONS, SignalGroup.ENGINE)
            .signalKeys(STFT_B1, LTFT_B1, STFT_B2, LTFT_B2, FUEL_RATE, FUEL_ECONOMY,
                    FUEL_PRESS, FUEL_RAIL_PRESS, CMD_EQUIV, O2_B1S1, O2_B1S2,
                    MAF, MAP, ENGINE_LOAD, RPM, ECT, THROTTLE, SPEED)
            .detail(DetailLevel.EXTENDED)
            .build();

    /** Emissions / catalyst efficiency. */
    public static final ReportProfile EMISSIONS = ReportProfile
            .builder("emissions", "Emissions and catalyst")
            .description("O2 sensors, catalyst temp, fuel trims for converter "
                    + "efficiency assessment")
            .groups(SignalGroup.EMISSIONS, SignalGroup.FUEL)
            .signalKeys(O2_B1S1, O2_B1S2, CAT_TEMP, STFT_B1, LTFT_B1, STFT_B2, LTFT_B2)
            .detail(DetailLevel.EXTENDED)
            .build();

    /** Engine performance / drivability. */
    public static final ReportProfile ENGINE_PERF = ReportProfile
            .builder("engine", "Engine performance")
            .description("Core engine signals: rpm, load, MAF/MAP, throttle, "
                    + "temps, timing")
            .groups(SignalGroup.ENGINE)
            .detail(DetailLevel.EXTENDED)
            .build();

    /** Transmission. */
    public static final ReportProfile TRANSMISSION = ReportProfile
            .builder("transmission", "Transmission")
            .description("Transmission temperature and related load/speed signals")
            .groups(SignalGroup.TRANSMISSION, SignalGroup.ENGINE)
            .signalKeys(TRANS_TEMP, GEAR, TURBINE_RPM, OUTPUT_RPM, TCC_DUTY,
                    RPM, SPEED, ENGINE_LOAD, ECT)
            .detail(DetailLevel.EXTENDED)
            .build();

    /** Charging / electrical. */
    public static final ReportProfile CHARGING = ReportProfile
            .builder("charging", "Charging system")
            .description("Control-module/battery voltage with engine state for "
                    + "alternator/regulator checks")
            .groups(SignalGroup.ELECTRICAL, SignalGroup.ENGINE)
            .signalKeys(CTRL_VOLT, RPM, ENGINE_LOAD)
            .detail(DetailLevel.EXTENDED)
            .build();

    private static final Map<String, ReportProfile> REGISTRY = new LinkedHashMap<>();
    static
    {
        register(FULL_SNAPSHOT);
        register(OVERVIEW);
        register(DASHBOARD);
        register(FUEL_SYSTEM);
        register(EMISSIONS);
        register(ENGINE_PERF);
        register(TRANSMISSION);
        register(CHARGING);
    }

    private ReportProfiles() {}

    /** Register (or replace) a profile by its id. */
    public static void register(ReportProfile profile)
    {
        REGISTRY.put(profile.id(), profile);
    }

    /** Look up a profile by id, or {@link #OVERVIEW} when unknown. */
    public static ReportProfile byId(String id)
    {
        ReportProfile p = (id != null) ? REGISTRY.get(id) : null;
        return p != null ? p : OVERVIEW;
    }

    /** All registered profiles, in registration order. */
    public static Map<String, ReportProfile> all()
    {
        return Collections.unmodifiableMap(new LinkedHashMap<>(REGISTRY));
    }

    /** The default profile when none is configured. */
    public static ReportProfile defaultProfile() { return OVERVIEW; }
}
