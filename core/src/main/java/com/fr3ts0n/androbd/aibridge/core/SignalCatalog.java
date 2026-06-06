package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Canonical signal dictionary.
 *
 * <p>AndrOBD (and custom PID files) expose data items under a variety of
 * mnemonics depending on locale and vehicle. To produce a stable AI frame and
 * to let the diagnostic rules look signals up by a well-known name, every
 * incoming data item is resolved to a {@link CanonicalSignal} with a fixed
 * key, {@link SignalGroup} and ASCII unit. Resolution is alias-based and
 * tolerant: unmatched items are grouped heuristically by their description so
 * even proprietary injection / transmission PIDs land in a sensible group.</p>
 *
 * <p>The catalog is <b>extensible</b> (spec S3/S5, AC11): custom signal
 * definitions sourced from OBDb / per-make signal sets can be registered at
 * runtime via {@link #registerCustom} or loaded from a text file with
 * {@link #loadDefinitions}, without recompiling.</p>
 *
 * <p>The canonical keys mirror the schema example in the specification
 * ({@code RPM}, {@code ECT}, {@code STFT_B1}, {@code LTFT_B1},
 * {@code FUEL_RATE}, {@code TRANS_TEMP}, ...).</p>
 */
public final class SignalCatalog
{
    /** A well-known signal definition. */
    public static final class CanonicalSignal
    {
        public final String key;
        public final SignalGroup group;
        public final String unit;
        final String[] aliases;

        CanonicalSignal(String key, SignalGroup group, String unit, String... aliases)
        {
            this.key = key;
            this.group = group;
            this.unit = unit;
            this.aliases = aliases;
        }
    }

    // --- Well-known canonical keys (also referenced by diagnostic rules) ----
    public static final String RPM         = "RPM";
    public static final String SPEED       = "SPEED";
    public static final String ECT         = "ECT";
    public static final String IAT         = "IAT";
    public static final String MAF         = "MAF";
    public static final String MAP         = "MAP";
    public static final String BARO        = "BARO";
    public static final String ENGINE_LOAD = "ENGINE_LOAD";
    public static final String THROTTLE    = "THROTTLE";
    public static final String ACCEL_PEDAL = "ACCEL_PEDAL";
    public static final String TIMING_ADV  = "TIMING_ADV";
    public static final String AMBIENT     = "AMBIENT";
    public static final String OIL_TEMP    = "OIL_TEMP";
    public static final String RUNTIME     = "RUNTIME";

    public static final String STFT_B1     = "STFT_B1";
    public static final String LTFT_B1     = "LTFT_B1";
    public static final String STFT_B2     = "STFT_B2";
    public static final String LTFT_B2     = "LTFT_B2";
    public static final String FUEL_RATE   = "FUEL_RATE";
    public static final String FUEL_ECONOMY= "FUEL_ECONOMY";
    public static final String FUEL_PRESS  = "FUEL_PRESSURE";
    public static final String FUEL_RAIL_PRESS = "FUEL_RAIL_PRESSURE";
    public static final String FUEL_LEVEL  = "FUEL_LEVEL";
    public static final String CMD_EQUIV   = "CMD_EQUIV_RATIO";
    public static final String INJ_TIMING  = "INJ_TIMING";

    public static final String O2_B1S1     = "O2_B1S1";
    public static final String O2_B1S2     = "O2_B1S2";
    public static final String O2_B2S1     = "O2_B2S1";
    public static final String O2_B2S2     = "O2_B2S2";
    public static final String CAT_TEMP    = "CAT_TEMP";
    public static final String EGR_CMD     = "EGR_CMD";
    public static final String EGR_ERROR   = "EGR_ERROR";
    public static final String EVAP_PURGE  = "EVAP_PURGE";
    public static final String DPF_TEMP    = "DPF_TEMP";

    public static final String CTRL_VOLT   = "CTRL_VOLT";

    public static final String TRANS_TEMP  = "TRANS_TEMP";
    public static final String GEAR        = "GEAR";
    public static final String TURBINE_RPM = "TURBINE_RPM";
    public static final String OUTPUT_RPM  = "OUTPUT_SHAFT_RPM";
    public static final String TCC_DUTY    = "TCC_DUTY";

    /** Live registry (built-ins first, then any custom definitions). */
    private static final List<CanonicalSignal> SIGNALS = new CopyOnWriteArrayList<>();
    /** key -> definition index for O(1) lookup of units/groups. */
    private static final Map<String, CanonicalSignal> INDEX = new LinkedHashMap<>();

    static { loadBuiltIns(); }

    private SignalCatalog() {}

    private static void add(CanonicalSignal s)
    {
        SIGNALS.add(s);
        synchronized (INDEX) { INDEX.put(s.key, s); }
    }

    private static void loadBuiltIns()
    {
        // Engine
        add(new CanonicalSignal(RPM, SignalGroup.ENGINE, "rpm",
                "RPM", "ENGINE_RPM", "ENGINE SPEED", "ENGINESPEED"));
        add(new CanonicalSignal(SPEED, SignalGroup.ENGINE, "km/h",
                "VEHICLE_SPEED", "VEHICLESPEED", "VSS", "SPEED"));
        add(new CanonicalSignal(ECT, SignalGroup.ENGINE, "degC",
                "ENGINE_COOLANT", "COOLANT_TEMP", "COOLANT", "ECT", "CTS"));
        add(new CanonicalSignal(IAT, SignalGroup.ENGINE, "degC",
                "INTAKE_AIR", "INTAKE_TEMP", "IAT"));
        add(new CanonicalSignal(MAF, SignalGroup.ENGINE, "g/s",
                "MASS_AIR_FLOW", "AIR_FLOW", "MAF"));
        add(new CanonicalSignal(MAP, SignalGroup.ENGINE, "kPa",
                "MANIFOLD_PRESSURE", "MANIFOLD_ABSOLUTE", "MAP", "BOOST"));
        add(new CanonicalSignal(BARO, SignalGroup.ENGINE, "kPa",
                "BAROMETRIC", "BARO_PRESSURE", "BARO"));
        add(new CanonicalSignal(ENGINE_LOAD, SignalGroup.ENGINE, "%",
                "ENGINE_LOAD", "CALCULATED_LOAD", "ABSOLUTE_LOAD", "LOAD"));
        add(new CanonicalSignal(THROTTLE, SignalGroup.ENGINE, "%",
                "THROTTLE_POSITION", "THROTTLE", "TPS"));
        add(new CanonicalSignal(ACCEL_PEDAL, SignalGroup.ENGINE, "%",
                "ACCELERATOR_PEDAL", "PEDAL_POSITION", "APP"));
        add(new CanonicalSignal(TIMING_ADV, SignalGroup.ENGINE, "deg",
                "TIMING_ADVANCE", "SPARK_ADVANCE", "IGNITION_TIMING", "TIMING"));
        add(new CanonicalSignal(AMBIENT, SignalGroup.ENGINE, "degC",
                "AMBIENT_AIR", "AMBIENT_TEMP", "AMBIENT"));
        add(new CanonicalSignal(OIL_TEMP, SignalGroup.ENGINE, "degC",
                "ENGINE_OIL_TEMP", "OIL_TEMP", "OIL_TEMPERATURE"));
        add(new CanonicalSignal(RUNTIME, SignalGroup.ENGINE, "s",
                "RUN_TIME", "ENGINE_RUN_TIME", "RUNTIME"));
        // Fuel / injection
        add(new CanonicalSignal(STFT_B1, SignalGroup.FUEL, "%",
                "SHORT_TERM_FUEL_TRIM_BANK_1", "SHORT_FUEL_TRIM_1", "SHRTFT1",
                "STFT_B1", "STFT1", "STFTB1"));
        add(new CanonicalSignal(LTFT_B1, SignalGroup.FUEL, "%",
                "LONG_TERM_FUEL_TRIM_BANK_1", "LONG_FUEL_TRIM_1", "LONGFT1",
                "LTFT_B1", "LTFT1", "LTFTB1"));
        add(new CanonicalSignal(STFT_B2, SignalGroup.FUEL, "%",
                "SHORT_TERM_FUEL_TRIM_BANK_2", "SHORT_FUEL_TRIM_2", "SHRTFT2",
                "STFT_B2", "STFT2", "STFTB2"));
        add(new CanonicalSignal(LTFT_B2, SignalGroup.FUEL, "%",
                "LONG_TERM_FUEL_TRIM_BANK_2", "LONG_FUEL_TRIM_2", "LONGFT2",
                "LTFT_B2", "LTFT2", "LTFTB2"));
        add(new CanonicalSignal(FUEL_RATE, SignalGroup.FUEL, "L/h",
                "ENGINE_FUEL_RATE", "FUEL_RATE", "FUELRATE"));
        add(new CanonicalSignal(FUEL_ECONOMY, SignalGroup.FUEL, "L/100km",
                "FUEL_ECONOMY", "FUEL_CONSUMPTION"));
        add(new CanonicalSignal(FUEL_PRESS, SignalGroup.FUEL, "kPa",
                "FUEL_PRESSURE", "FUELPRESS"));
        add(new CanonicalSignal(FUEL_RAIL_PRESS, SignalGroup.FUEL, "kPa",
                "FUEL_RAIL_PRESSURE", "FUEL_RAIL_GAUGE", "RAIL_PRESSURE"));
        add(new CanonicalSignal(FUEL_LEVEL, SignalGroup.FUEL, "%",
                "FUEL_LEVEL", "FUEL_TANK_LEVEL"));
        add(new CanonicalSignal(CMD_EQUIV, SignalGroup.FUEL, "ratio",
                "COMMANDED_EQUIVALENCE", "EQUIV_RATIO", "LAMBDA_COMMANDED"));
        add(new CanonicalSignal(INJ_TIMING, SignalGroup.FUEL, "deg",
                "INJECTION_TIMING", "INJ_TIMING"));
        // Emissions
        add(new CanonicalSignal(O2_B1S1, SignalGroup.EMISSIONS, "V",
                "O2_B1S1", "O2S11", "OXYGEN_B1S1", "LAMBDA_B1S1"));
        add(new CanonicalSignal(O2_B1S2, SignalGroup.EMISSIONS, "V",
                "O2_B1S2", "O2S12", "OXYGEN_B1S2", "LAMBDA_B1S2"));
        add(new CanonicalSignal(O2_B2S1, SignalGroup.EMISSIONS, "V",
                "O2_B2S1", "O2S21", "OXYGEN_B2S1"));
        add(new CanonicalSignal(O2_B2S2, SignalGroup.EMISSIONS, "V",
                "O2_B2S2", "O2S22", "OXYGEN_B2S2"));
        add(new CanonicalSignal(CAT_TEMP, SignalGroup.EMISSIONS, "degC",
                "CATALYST_TEMP", "CAT_TEMP", "CATALYST"));
        add(new CanonicalSignal(EGR_CMD, SignalGroup.EMISSIONS, "%",
                "COMMANDED_EGR", "EGR_COMMANDED", "EGR_CMD"));
        add(new CanonicalSignal(EGR_ERROR, SignalGroup.EMISSIONS, "%",
                "EGR_ERROR", "EGR_ERR"));
        add(new CanonicalSignal(EVAP_PURGE, SignalGroup.EMISSIONS, "%",
                "EVAP_PURGE", "COMMANDED_EVAP", "PURGE"));
        add(new CanonicalSignal(DPF_TEMP, SignalGroup.EMISSIONS, "degC",
                "DPF_TEMP", "PARTICULATE_TEMP", "SOOT_TEMP"));
        // Electrical
        add(new CanonicalSignal(CTRL_VOLT, SignalGroup.ELECTRICAL, "V",
                "CONTROL_MODULE_VOLTAGE", "CONTROL_MODULE_VOLT", "ECU_VOLTAGE",
                "BATTERY_VOLTAGE", "MODULE_VOLTAGE", "CMV"));
        // Transmission
        add(new CanonicalSignal(TRANS_TEMP, SignalGroup.TRANSMISSION, "degC",
                "TRANSMISSION_TEMP", "TRANS_TEMP", "ATF_TEMP", "GEARBOX_TEMP",
                "TRANS_FLUID_TEMP"));
        add(new CanonicalSignal(GEAR, SignalGroup.TRANSMISSION, "",
                "CURRENT_GEAR", "GEAR_POSITION", "SELECTED_GEAR", "GEAR"));
        add(new CanonicalSignal(TURBINE_RPM, SignalGroup.TRANSMISSION, "rpm",
                "TURBINE_SPEED", "TURBINE_RPM", "INPUT_SHAFT_SPEED"));
        add(new CanonicalSignal(OUTPUT_RPM, SignalGroup.TRANSMISSION, "rpm",
                "OUTPUT_SHAFT_SPEED", "OUTPUT_SHAFT_RPM", "TRANS_OUTPUT_SPEED"));
        add(new CanonicalSignal(TCC_DUTY, SignalGroup.TRANSMISSION, "%",
                "TCC_DUTY", "TORQUE_CONVERTER_CLUTCH", "LOCKUP_DUTY"));
    }

    /**
     * Register a custom signal definition (e.g. an OBDb per-make PID). If the
     * key already exists it is replaced. Aliases are matched case/separator
     * insensitively against incoming mnemonics and descriptions.
     */
    public static void registerCustom(String key, SignalGroup group, String unit,
                                      String... aliases)
    {
        if (key == null || key.trim().isEmpty()) return;
        String k = key.trim();
        // Remove any existing definition with the same key.
        for (CanonicalSignal s : SIGNALS)
        {
            if (s.key.equals(k)) { SIGNALS.remove(s); break; }
        }
        String[] al = (aliases != null && aliases.length > 0)
                ? aliases : new String[]{ k };
        add(new CanonicalSignal(k, group != null ? group : SignalGroup.OTHER,
                SignalCatalog.normalizeUnit(unit), al));
    }

    /**
     * Load custom definitions from a text block (one per non-comment line):
     * <pre>KEY|group|unit|alias1,alias2,...</pre>
     * {@code group} is a {@link SignalGroup} name (case-insensitive); lines
     * starting with {@code #} are comments. Returns the number loaded.
     */
    public static int loadDefinitions(String text)
    {
        if (text == null) return 0;
        int count = 0;
        for (String raw : text.split("\\r?\\n"))
        {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] f = line.split("\\|", -1);
            if (f.length < 2) continue;
            String key = f[0].trim();
            SignalGroup group = parseGroup(f[1].trim());
            String unit = f.length > 2 ? f[2].trim() : "";
            String[] aliases = f.length > 3 && !f[3].trim().isEmpty()
                    ? splitAliases(f[3]) : new String[]{ key };
            registerCustom(key, group, unit, aliases);
            count++;
        }
        return count;
    }

    private static String[] splitAliases(String csv)
    {
        String[] parts = csv.split(",");
        List<String> out = new ArrayList<>();
        for (String p : parts) if (!p.trim().isEmpty()) out.add(p.trim());
        return out.toArray(new String[0]);
    }

    private static SignalGroup parseGroup(String name)
    {
        try { return SignalGroup.valueOf(name.toUpperCase(Locale.ROOT)); }
        catch (Exception ex) { return SignalGroup.OTHER; }
    }

    /** Definition for an exact canonical key, or {@code null}. */
    public static CanonicalSignal byKey(String key)
    {
        synchronized (INDEX) { return INDEX.get(key); }
    }

    /**
     * Resolve an incoming data item (its mnemonic + description) to a
     * canonical signal. Returns {@code null} when nothing matches (caller then
     * falls back to {@link #groupFor}).
     */
    public static CanonicalSignal resolve(String name, String description)
    {
        String hayName = normalize(name);
        String hayDesc = normalize(description);
        CanonicalSignal best = null;
        int bestLen = -1;
        for (CanonicalSignal sig : SIGNALS)
        {
            for (String alias : sig.aliases)
            {
                String a = normalize(alias);
                boolean match = hayName.equals(a)
                        || tokenContains(hayName, a)
                        || tokenContains(hayDesc, a);
                // Prefer the longest matching alias to avoid e.g. "TEMP"
                // grabbing a more specific "COOLANT_TEMP".
                if (match && a.length() > bestLen)
                {
                    best = sig;
                    bestLen = a.length();
                }
            }
        }
        return best;
    }

    /**
     * Heuristic group for an unmatched (e.g. proprietary) signal, by scanning
     * its name and description for subsystem keywords. Keeps custom injection /
     * transmission PIDs in a meaningful group instead of {@code OTHER}.
     */
    public static SignalGroup groupFor(String name, String description)
    {
        String h = normalize(name) + "_" + normalize(description);
        if (containsAny(h, "TRANS", "GEAR", "ATF", "CLUTCH", "SHIFT", "TURBINE",
                "OUTPUT_SHAFT", "TCC", "TORQUE_CONV", "LOCKUP"))
            return SignalGroup.TRANSMISSION;
        if (containsAny(h, "O2", "OXYGEN", "CATALYST", "EGR", "EVAP", "PURGE",
                "NOX", "DPF", "SOOT", "PARTICULATE", "LAMBDA"))
            return SignalGroup.EMISSIONS;
        if (containsAny(h, "FUEL", "INJECT", "INJ", "RAIL", "TRIM", "AFR"))
            return SignalGroup.FUEL;
        if (containsAny(h, "VOLT", "BATTERY", "CURRENT", "CHARGE", "ALTERNATOR"))
            return SignalGroup.ELECTRICAL;
        if (containsAny(h, "RPM", "TEMP", "MAF", "MAP", "THROTTLE", "LOAD",
                "TIMING", "BOOST", "OIL", "COOLANT", "INTAKE", "SPEED", "PEDAL",
                "BARO", "KNOCK"))
            return SignalGroup.ENGINE;
        return SignalGroup.OTHER;
    }

    private static boolean containsAny(String hay, String... needles)
    {
        for (String n : needles)
        {
            if (("_" + hay + "_").contains("_" + n) || hay.contains(n)) return true;
        }
        return false;
    }

    /** Normalize ASCII unit strings (strip degree symbol etc.). */
    public static String normalizeUnit(String unit)
    {
        if (unit == null) return "";
        String u = unit.trim();
        u = u.replace("°C", "degC").replace("°F", "degF");
        u = u.replace("°", "deg");
        // Drop any remaining non-ASCII just in case.
        StringBuilder sb = new StringBuilder(u.length());
        for (int i = 0; i < u.length(); i++)
        {
            char c = u.charAt(i);
            if (c >= 0x20 && c <= 0x7E) sb.append(c);
        }
        return sb.toString().trim();
    }

    private static String normalize(String v)
    {
        if (v == null) return "";
        String s = v.toUpperCase(Locale.ROOT).trim();
        // Collapse separators to single underscores for token matching.
        StringBuilder sb = new StringBuilder(s.length());
        boolean lastSep = false;
        for (int i = 0; i < s.length(); i++)
        {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c))
            {
                sb.append(c);
                lastSep = false;
            }
            else if (!lastSep)
            {
                sb.append('_');
                lastSep = true;
            }
        }
        // trim leading/trailing underscores
        int from = 0, to = sb.length();
        while (from < to && sb.charAt(from) == '_') from++;
        while (to > from && sb.charAt(to - 1) == '_') to--;
        return sb.substring(from, to);
    }

    /** True when {@code alias} appears as a whole token (or substring) in {@code hay}. */
    private static boolean tokenContains(String hay, String alias)
    {
        if (hay.isEmpty() || alias.isEmpty()) return false;
        if (hay.equals(alias)) return true;
        // surround with underscores so we match token boundaries
        return ("_" + hay + "_").contains("_" + alias + "_");
    }

    /** All canonical signals (read-only) – used by presets/tests. */
    public static Map<String, SignalGroup> keysToGroups()
    {
        Map<String, SignalGroup> m = new LinkedHashMap<>();
        for (CanonicalSignal s : SIGNALS) m.put(s.key, s.group);
        return m;
    }
}
