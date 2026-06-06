package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Runs a set of {@link DiagnosticRule}s over a {@link DiagnosticContext} and
 * collects their {@link Finding}s, sorted most-severe first. The resulting
 * findings feed the AI frame's {@code notes} array.
 */
public final class DiagnosticEngine
{
    private final List<DiagnosticRule> rules;

    public DiagnosticEngine(List<DiagnosticRule> rules)
    {
        this.rules = new ArrayList<>(rules);
    }

    public List<Finding> evaluate(DiagnosticContext ctx)
    {
        List<Finding> findings = new ArrayList<>();
        for (DiagnosticRule rule : rules)
        {
            try
            {
                List<Finding> r = rule.evaluate(ctx);
                if (r != null) findings.addAll(r);
            }
            catch (RuntimeException ex)
            {
                // A misbehaving rule must never break frame generation (AC6/AC7).
            }
        }
        // CRITICAL first, then WARN, then INFO; stable otherwise.
        findings.sort((a, b) -> b.severity.ordinal() - a.severity.ordinal());
        return Collections.unmodifiableList(findings);
    }
}
