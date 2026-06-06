package com.fr3ts0n.androbd.aibridge.core;

import java.util.List;
import java.util.Map;

/**
 * Minimal, dependency-free JSON writer.
 *
 * <p>The AI frame must be ASCII-only and compact (token efficient), and the
 * exact same serializer is reused by both the plugin and the UI export so the
 * format can never diverge. Rather than pull in {@code org.json} (Android) or
 * a third-party library (which would break the pure-Java {@code :core} unit
 * tests), this writer emits canonical, deterministic JSON from plain
 * {@link Map} / {@link List} / {@link Number} / {@link String} / {@link Boolean}
 * trees built by {@link AiFrame}.</p>
 *
 * <ul>
 *   <li>Object keys preserve insertion order (use {@link java.util.LinkedHashMap}).</li>
 *   <li>Non-ASCII characters are escaped as {@code \\uXXXX} so the output is
 *       strictly ASCII (the schema requires ASCII keys and unit strings).</li>
 *   <li>Whole-valued numbers are emitted without a trailing {@code .0}.</li>
 *   <li>{@code null}, {@code NaN} and infinities are emitted as JSON {@code null}.</li>
 * </ul>
 */
public final class Json
{
    private Json() {}

    /** Serialize a value tree to compact JSON. */
    public static String write(Object value)
    {
        StringBuilder sb = new StringBuilder(256);
        writeValue(sb, value);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void writeValue(StringBuilder sb, Object value)
    {
        if (value == null)
        {
            sb.append("null");
        }
        else if (value instanceof Map)
        {
            writeObject(sb, (Map<String, Object>) value);
        }
        else if (value instanceof List)
        {
            writeArray(sb, (List<Object>) value);
        }
        else if (value instanceof String)
        {
            writeString(sb, (String) value);
        }
        else if (value instanceof Boolean)
        {
            sb.append(((Boolean) value) ? "true" : "false");
        }
        else if (value instanceof Number)
        {
            writeNumber(sb, (Number) value);
        }
        else
        {
            // Fallback: treat unknown types as their textual representation.
            writeString(sb, String.valueOf(value));
        }
    }

    private static void writeObject(StringBuilder sb, Map<String, Object> map)
    {
        sb.append('{');
        boolean first = true;
        for (Map.Entry<String, Object> e : map.entrySet())
        {
            if (e.getValue() == null) continue;          // omit null fields
            if (!first) sb.append(',');
            first = false;
            writeString(sb, e.getKey());
            sb.append(':');
            writeValue(sb, e.getValue());
        }
        sb.append('}');
    }

    private static void writeArray(StringBuilder sb, List<Object> list)
    {
        sb.append('[');
        boolean first = true;
        for (Object item : list)
        {
            if (!first) sb.append(',');
            first = false;
            writeValue(sb, item);
        }
        sb.append(']');
    }

    private static void writeNumber(StringBuilder sb, Number number)
    {
        double d = number.doubleValue();
        if (Double.isNaN(d) || Double.isInfinite(d))
        {
            sb.append("null");
            return;
        }
        // Emit integral values without a fractional part for compactness.
        if (d == Math.rint(d) && Math.abs(d) < 1e15)
        {
            sb.append(Long.toString((long) d));
        }
        else
        {
            sb.append(Double.toString(d));
        }
    }

    private static void writeString(StringBuilder sb, String s)
    {
        sb.append('"');
        int len = s.length();
        for (int i = 0; i < len; i++)
        {
            char c = s.charAt(i);
            switch (c)
            {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n");  break;
                case '\r': sb.append("\\r");  break;
                case '\t': sb.append("\\t");  break;
                case '\b': sb.append("\\b");  break;
                case '\f': sb.append("\\f");  break;
                default:
                    if (c < 0x20 || c > 0x7E)
                    {
                        // Control characters and any non-ASCII -> \\uXXXX.
                        sb.append("\\u");
                        String hex = Integer.toHexString(c);
                        for (int p = hex.length(); p < 4; p++) sb.append('0');
                        sb.append(hex);
                    }
                    else
                    {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }
}
