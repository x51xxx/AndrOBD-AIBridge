package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Canonical signal dictionary.
 *
 * <p>AndrOBD (and custom PID files) expose data items under a variety of
 * mnemonics depending on locale and vehicle. To produce a stable AI frame and
 * to let the diagnostic rules look signals up by a well-known name, every
 * incoming data item is resolved to a {@link CanonicalSignal} with a fixed
 * key, {@link SignalGroup} and ASCII unit. Resolution is alias-based and
 * tolerant: unmatched items fall through to {@link SignalGroup#OTHER} keeping
 * their original key.</p>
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
    public static final String ENGINE_LOAD = "ENGINE_LOAD";
    public static final String THROTTLE    = "THROTTLE";
    public static final String TIMING_ADV  = "TIMING_ADV";
    public static final String AMBIENT     = "AMBIENT";

    public static final String STFT_B1     = "STFT_B1";
    public static final String LTFT_B1     = "LTFT_B1";
    public static final String STFT_B2     = "STFT_B2";
    public static final String LTFT_B2     = "LTFT_B2";
    public static final String FUEL_RATE   = "FUEL_RATE";
    public static final String FUEL_PRESS  = "FUEL_PRESSURE";
    public static final String FUEL_LEVEL  = "FUEL_LEVEL";

    public static final String O2_B1S1     = "O2_B1S1";
    public static final String O2_B1S2     = "O2_B1S2";
    public static final String CAT_TEMP    = "CAT_TEMP";

    public static final String CTRL_VOLT   = "CTRL_VOLT";
    public static final String TRANS_TEMP  = "TRANS_TEMP";

    private static final List<CanonicalSignal> SIGNALS = buildSignals();

    private SignalCatalog() {}

    private static List<CanonicalSignal> buildSignals()
    {
        List<CanonicalSignal> s = new ArrayList<>();
        // Engine
        s.add(new CanonicalSignal(RPM, SignalGroup.ENGINE, "rpm",
                "RPM", "ENGINE_RPM", "ENGINE SPEED", "ENGINESPEED"));
        s.add(new CanonicalSignal(SPEED, SignalGroup.ENGINE, "km/h",
                "VEHICLE_SPEED", "VEHICLESPEED", "VSS", "SPEED"));
        s.add(new CanonicalSignal(ECT, SignalGroup.ENGINE, "degC",
                "ENGINE_COOLANT", "COOLANT_TEMP", "COOLANT", "ECT", "CTS"));
        s.add(new CanonicalSignal(IAT, SignalGroup.ENGINE, "degC",
                "INTAKE_AIR", "INTAKE_TEMP", "IAT"));
        s.add(new CanonicalSignal(MAF, SignalGroup.ENGINE, "g/s",
                "MASS_AIR_FLOW", "AIR_FLOW", "MAF"));
        s.add(new CanonicalSignal(MAP, SignalGroup.ENGINE, "kPa",
                "MANIFOLD_PRESSURE", "MANIFOLD_ABSOLUTE", "MAP"));
        s.add(new CanonicalSignal(ENGINE_LOAD, SignalGroup.ENGINE, "%",
                "ENGINE_LOAD", "CALCULATED_LOAD", "LOAD"));
        s.add(new CanonicalSignal(THROTTLE, SignalGroup.ENGINE, "%",
                "THROTTLE_POSITION", "THROTTLE", "TPS"));
        s.add(new CanonicalSignal(TIMING_ADV, SignalGroup.ENGINE, "deg",
                "TIMING_ADVANCE", "SPARK_ADVANCE", "IGNITION_TIMING", "TIMING"));
        s.add(new CanonicalSignal(AMBIENT, SignalGroup.ENGINE, "degC",
                "AMBIENT_AIR", "AMBIENT_TEMP", "AMBIENT"));
        // Fuel
        s.add(new CanonicalSignal(STFT_B1, SignalGroup.FUEL, "%",
                "SHORT_TERM_FUEL_TRIM_BANK_1", "SHORT_FUEL_TRIM_1", "SHRTFT1",
                "STFT_B1", "STFT1", "STFTB1"));
        s.add(new CanonicalSignal(LTFT_B1, SignalGroup.FUEL, "%",
                "LONG_TERM_FUEL_TRIM_BANK_1", "LONG_FUEL_TRIM_1", "LONGFT1",
                "LTFT_B1", "LTFT1", "LTFTB1"));
        s.add(new CanonicalSignal(STFT_B2, SignalGroup.FUEL, "%",
                "SHORT_TERM_FUEL_TRIM_BANK_2", "SHORT_FUEL_TRIM_2", "SHRTFT2",
                "STFT_B2", "STFT2", "STFTB2"));
        s.add(new CanonicalSignal(LTFT_B2, SignalGroup.FUEL, "%",
                "LONG_TERM_FUEL_TRIM_BANK_2", "LONG_FUEL_TRIM_2", "LONGFT2",
                "LTFT_B2", "LTFT2", "LTFTB2"));
        s.add(new CanonicalSignal(FUEL_RATE, SignalGroup.FUEL, "L/h",
                "ENGINE_FUEL_RATE", "FUEL_RATE", "FUELRATE"));
        s.add(new CanonicalSignal(FUEL_PRESS, SignalGroup.FUEL, "kPa",
                "FUEL_RAIL_PRESSURE", "FUEL_PRESSURE", "FUELPRESS"));
        s.add(new CanonicalSignal(FUEL_LEVEL, SignalGroup.FUEL, "%",
                "FUEL_LEVEL", "FUEL_TANK_LEVEL"));
        // Emissions
        s.add(new CanonicalSignal(O2_B1S1, SignalGroup.EMISSIONS, "V",
                "O2_B1S1", "O2S11", "OXYGEN_B1S1", "LAMBDA_B1S1"));
        s.add(new CanonicalSignal(O2_B1S2, SignalGroup.EMISSIONS, "V",
                "O2_B1S2", "O2S12", "OXYGEN_B1S2", "LAMBDA_B1S2"));
        s.add(new CanonicalSignal(CAT_TEMP, SignalGroup.EMISSIONS, "degC",
                "CATALYST_TEMP", "CAT_TEMP", "CATALYST"));
        // Electrical
        s.add(new CanonicalSignal(CTRL_VOLT, SignalGroup.ELECTRICAL, "V",
                "CONTROL_MODULE_VOLTAGE", "CONTROL_MODULE_VOLT", "ECU_VOLTAGE",
                "BATTERY_VOLTAGE", "MODULE_VOLTAGE", "CMV"));
        // Transmission
        s.add(new CanonicalSignal(TRANS_TEMP, SignalGroup.TRANSMISSION, "degC",
                "TRANSMISSION_TEMP", "TRANS_TEMP", "ATF_TEMP", "GEARBOX_TEMP",
                "TRANS_FLUID_TEMP"));
        return Collections.unmodifiableList(s);
    }

    /**
     * Resolve an incoming data item (its mnemonic + description) to a
     * canonical signal. Returns {@code null} when nothing matches.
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
