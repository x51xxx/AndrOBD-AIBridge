package com.fr3ts0n.androbd.aibridge.core;

import java.util.List;

/**
 * A single diagnostic scenario: inspects the {@link DiagnosticContext} and
 * emits zero or more {@link Finding}s. Implementations encode a research-backed
 * heuristic (fuel trim, catalyst efficiency, overheating, charging, ...).
 */
public interface DiagnosticRule
{
    List<Finding> evaluate(DiagnosticContext ctx);
}
