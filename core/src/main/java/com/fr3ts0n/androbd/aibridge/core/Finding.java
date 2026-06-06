package com.fr3ts0n.androbd.aibridge.core;

/**
 * A derived diagnostic insight produced by a {@link DiagnosticRule}.
 *
 * <p>Findings become the short, ASCII {@code notes} entries in the AI frame
 * (spec 9: "short derived conclusions"). Each carries a machine code, a
 * severity and a human-readable message ending with a brief, research-backed
 * rationale so the downstream LLM has actionable context without re-deriving
 * it from raw aggregates.</p>
 */
public final class Finding
{
    public enum Severity
    {
        INFO("info"),
        WARN("warn"),
        CRITICAL("critical");

        final String tag;
        Severity(String tag) { this.tag = tag; }
    }

    public final String code;        // stable id, e.g. "fuel.lean.b1"
    public final Severity severity;
    public final String message;     // ASCII, compact

    public Finding(String code, Severity severity, String message)
    {
        this.code = code;
        this.severity = severity;
        this.message = message;
    }

    /** Rendered note text for the frame, e.g. {@code "[warn] ..."}. */
    public String toNote()
    {
        return "[" + severity.tag + "] " + message;
    }
}
