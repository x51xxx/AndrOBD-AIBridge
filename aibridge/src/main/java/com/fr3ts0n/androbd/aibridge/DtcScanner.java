package com.fr3ts0n.androbd.aibridge;

import com.fr3ts0n.androbd.aibridge.core.Dtc;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Best-effort collector of DTCs seen in the host data stream.
 *
 * <p>The plugin framework delivers data items as {@code Name=Value} updates and
 * does not separate fault codes from live values. AndrOBD exposes trouble codes
 * as data items whose value is a code (optionally with a description). We treat
 * any update whose value starts with a {@code P/C/B/U + 4 hex} token as a DTC,
 * keeping the latest set. This is intentionally tolerant; on vehicles where
 * codes are not surfaced this way the {@code dtc} block simply stays empty
 * (the JSON schema allows that).</p>
 */
final class DtcScanner
{
    /** e.g. "P0301", "P0301 Cylinder 1 Misfire", "U0100-..." */
    private static final Pattern DTC = Pattern.compile(
            "^\\s*([PCBU][0-9][0-9A-Fa-f]{2,3})\\b[\\s:;-]*(.*)$");

    private final Map<String, Dtc> active = new LinkedHashMap<>();

    /** Inspect one data update; returns true if it looked like a DTC. */
    boolean offer(String name, String value)
    {
        if (value == null) return false;
        java.util.regex.Matcher m = DTC.matcher(value);
        if (!m.matches()) return false;
        String code = m.group(1).toUpperCase(java.util.Locale.ROOT);
        String desc = m.group(2) != null ? m.group(2).trim() : "";
        active.put(code, new Dtc(code, desc));
        return true;
    }

    java.util.List<Dtc> activeDtcs()
    {
        return new java.util.ArrayList<>(active.values());
    }

    void clear() { active.clear(); }
}
