package com.fr3ts0n.androbd.aibridge.core;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Diagnostic Trouble Code with description and origin, for the frame's
 * {@code dtc} block (spec 6.3 / 9).
 */
public final class Dtc
{
    public enum Source { GENERIC, MANUFACTURER }

    public final String code;        // e.g. "P0301"
    public final String description; // human readable, ASCII
    public final Source source;

    public Dtc(String code, String description)
    {
        this(code, description, classify(code));
    }

    public Dtc(String code, String description, Source source)
    {
        this.code = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        // Fall back to the local DTC catalog when no description is supplied,
        // so a bare code (e.g. read from the stream) still carries meaning.
        String desc = (description == null || description.trim().isEmpty())
                ? DtcCatalog.describe(this.code) : description.trim();
        this.description = desc;
        this.source = source;
    }

    /** Build a DTC from a bare code, describing it via the local catalog. */
    public static Dtc of(String code)
    {
        return new Dtc(code, null);
    }

    /**
     * Generic (SAE) vs manufacturer-specific per the second digit of the code:
     * {@code P0/P2}, {@code C0/U0...} are generic, {@code P1/C1/B1/U1} are
     * manufacturer specific.
     */
    static Source classify(String code)
    {
        if (code == null || code.length() < 2) return Source.GENERIC;
        char second = Character.toUpperCase(code.charAt(1));
        return (second == '1') ? Source.MANUFACTURER : Source.GENERIC;
    }

    public Map<String, Object> toJsonMap()
    {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        if (!description.isEmpty()) m.put("desc", description);
        m.put("source", source == Source.GENERIC ? "generic" : "manufacturer");
        return m;
    }
}
