package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.fr3ts0n.androbd.aibridge.core.SignalCatalog.*;

/**
 * Library of research-backed diagnostic scenarios.
 *
 * <p>Each rule turns live aggregates and DTCs into a short, actionable
 * {@link Finding}. Thresholds are documented inline with the rationale they
 * come from (automotive diagnostic literature / SAE OBD-II behaviour):</p>
 *
 * <ul>
 *   <li><b>Fuel trim</b> — normal correction is within +/-10%; values beyond
 *       +/-15% warrant investigation (catalyst/engine risk). Persistently
 *       positive = lean (excess air: vacuum leak, MAF) or insufficient fuel;
 *       persistently negative = rich. High positive trim that is worst at idle
 *       (high manifold vacuum) points to an unmetered-air / vacuum leak.</li>
 *   <li><b>Engine overheating</b> — normal coolant ~85-104 degC; sustained
 *       readings above ~110 degC indicate overheating.</li>
 *   <li><b>Transmission overheat</b> — ATF is safe up to ~104 degC (220 F);
 *       above ~116 degC (240 F) oxidation and clutch damage begin.</li>
 *   <li><b>Charging system</b> — a healthy 12 V system charges at ~13.5-14.8 V
 *       with the engine running; sustained &lt;13.2 V is undercharging
 *       (alternator/belt/regulator), &gt;15.0 V is overcharging.</li>
 *   <li><b>Catalyst efficiency</b> — P0420/P0421/P0430/P0431, and a downstream
 *       O2 sensor that swings as widely as the upstream one, indicate a
 *       degraded converter.</li>
 *   <li><b>Misfire</b> — P0300-P0312 isolate random/per-cylinder misfire;
 *       unstable idle rpm is a supporting symptom.</li>
 * </ul>
 */
public final class StandardDiagnostics
{
    private StandardDiagnostics() {}

    /** Default engine wiring every standard scenario. */
    public static DiagnosticEngine defaultEngine()
    {
        return new DiagnosticEngine(defaultRules());
    }

    public static List<DiagnosticRule> defaultRules()
    {
        return Arrays.asList(
                new FuelTrimRule(STFT_B1, LTFT_B1, "b1"),
                new FuelTrimRule(STFT_B2, LTFT_B2, "b2"),
                new EngineOverheatRule(),
                new TransmissionOverheatRule(),
                new ChargingSystemRule(),
                new CatalystEfficiencyRule(),
                new MisfireRule()
        );
    }

    // ---------------------------------------------------------------- fuel ---

    /** Lean/rich detection plus a vacuum-leak hint for one bank. */
    static final class FuelTrimRule implements DiagnosticRule
    {
        private final String stftKey, ltftKey, bank;
        FuelTrimRule(String stftKey, String ltftKey, String bank)
        {
            this.stftKey = stftKey; this.ltftKey = ltftKey; this.bank = bank;
        }

        @Override public List<Finding> evaluate(DiagnosticContext ctx)
        {
            if (!ctx.has(stftKey) && !ctx.has(ltftKey)) return none();
            // Fuel trims are only meaningful in warm closed-loop operation.
            if (!ctx.engineWarm()) return none();

            double stft = ctx.mean(stftKey, 0);
            double ltft = ctx.mean(ltftKey, 0);
            double total = stft + ltft; // combined correction
            List<Finding> out = new ArrayList<>();

            if (total >= 15.0)
            {
                out.add(new Finding("fuel.lean." + bank, Finding.Severity.CRITICAL,
                        "fuel trim " + bank + " high (" + pct(total) + "); strong lean"
                        + " condition - check for vacuum/intake leak, MAF, or weak"
                        + " fuel delivery"));
            }
            else if (total >= 10.0)
            {
                out.add(new Finding("fuel.lean." + bank, Finding.Severity.WARN,
                        "fuel trim " + bank + " elevated (" + pct(total) + "); running"
                        + " lean - watch for vacuum leak / MAF drift"));
            }
            else if (total <= -15.0)
            {
                out.add(new Finding("fuel.rich." + bank, Finding.Severity.CRITICAL,
                        "fuel trim " + bank + " low (" + pct(total) + "); strong rich"
                        + " condition - check injectors, fuel pressure, MAF"));
            }
            else if (total <= -10.0)
            {
                out.add(new Finding("fuel.rich." + bank, Finding.Severity.WARN,
                        "fuel trim " + bank + " negative (" + pct(total) + ");"
                        + " running rich"));
            }

            // Vacuum-leak signature: large positive trim worst at idle.
            if (ctx.atIdle() && stft >= 8.0 && total >= 8.0)
            {
                out.add(new Finding("fuel.vacuum_leak." + bank, Finding.Severity.INFO,
                        "high positive fuel trim " + bank + " at idle suggests an"
                        + " unmetered-air / vacuum leak (trim should improve as rpm"
                        + " rises)"));
            }
            return out;
        }

        private static String pct(double v) { return fmt(v) + "%"; }
    }

    // ---------------------------------------------------------- temperature ---

    static final class EngineOverheatRule implements DiagnosticRule
    {
        @Override public List<Finding> evaluate(DiagnosticContext ctx)
        {
            if (!ctx.has(ECT)) return none();
            double max = ctx.max(ECT, 0);
            if (max >= 120.0)
            {
                return one(new Finding("engine.overheat", Finding.Severity.CRITICAL,
                        "coolant peaked at " + deg(max) + "; engine overheating -"
                        + " stop and investigate cooling system"));
            }
            if (max >= 110.0)
            {
                return one(new Finding("engine.overheat", Finding.Severity.WARN,
                        "coolant reached " + deg(max) + "; above normal operating"
                        + " range - check cooling system"));
            }
            return none();
        }
    }

    static final class TransmissionOverheatRule implements DiagnosticRule
    {
        @Override public List<Finding> evaluate(DiagnosticContext ctx)
        {
            if (!ctx.has(TRANS_TEMP)) return none();
            double max = ctx.max(TRANS_TEMP, 0);
            if (max >= 116.0)
            {
                return one(new Finding("trans.overheat", Finding.Severity.CRITICAL,
                        "transmission fluid peaked at " + deg(max) + "; fluid"
                        + " oxidation/clutch damage range - cool down before driving"));
            }
            if (max >= 104.0)
            {
                return one(new Finding("trans.overheat", Finding.Severity.WARN,
                        "transmission fluid reached " + deg(max) + "; above the safe"
                        + " ~104 degC limit - reduce load"));
            }
            return none();
        }
    }

    // ------------------------------------------------------------- charging ---

    static final class ChargingSystemRule implements DiagnosticRule
    {
        @Override public List<Finding> evaluate(DiagnosticContext ctx)
        {
            if (!ctx.has(CTRL_VOLT) || !ctx.engineRunning()) return none();
            double v = ctx.mean(CTRL_VOLT, 14.0);
            if (v < 12.4)
            {
                return one(new Finding("electrical.undercharge", Finding.Severity.CRITICAL,
                        "system voltage " + volt(v) + " with engine running; not"
                        + " charging - check alternator/belt/regulator"));
            }
            if (v < 13.2)
            {
                return one(new Finding("electrical.undercharge", Finding.Severity.WARN,
                        "system voltage " + volt(v) + " is low for a running engine"
                        + " (expect 13.5-14.8 V) - possible weak charging"));
            }
            if (v > 15.0)
            {
                return one(new Finding("electrical.overcharge", Finding.Severity.WARN,
                        "system voltage " + volt(v) + " is high - possible voltage"
                        + " regulator fault (overcharging risks the battery)"));
            }
            return none();
        }
    }

    // ------------------------------------------------------------- catalyst ---

    static final class CatalystEfficiencyRule implements DiagnosticRule
    {
        @Override public List<Finding> evaluate(DiagnosticContext ctx)
        {
            String code = ctx.firstDtcWithPrefix("P0420", "P0421", "P0430", "P0431");
            if (code != null)
            {
                return one(new Finding("emissions.catalyst", Finding.Severity.WARN,
                        "catalyst efficiency code " + code + " present; downstream O2"
                        + " indicates a degraded converter"));
            }
            // Heuristic: a healthy downstream O2 sensor stays relatively steady.
            // Wide swings (mirroring the upstream sensor) hint at poor conversion.
            if (ctx.has(O2_B1S2) && ctx.engineWarm() && ctx.range(O2_B1S2, 0) >= 0.6)
            {
                return one(new Finding("emissions.catalyst", Finding.Severity.INFO,
                        "downstream O2 (b1s2) swinging widely ("
                        + fmt(ctx.range(O2_B1S2, 0)) + " V range); monitor catalyst"
                        + " efficiency"));
            }
            return none();
        }
    }

    // -------------------------------------------------------------- misfire ---

    static final class MisfireRule implements DiagnosticRule
    {
        @Override public List<Finding> evaluate(DiagnosticContext ctx)
        {
            String code = ctx.firstDtcWithPrefix("P030");
            if (code != null)
            {
                String where = "P0300".equals(code)
                        ? "random/multiple cylinders"
                        : "cylinder " + cylinderOf(code);
                return one(new Finding("engine.misfire", Finding.Severity.WARN,
                        "misfire detected (" + code + ", " + where + "); check"
                        + " ignition, injector and compression"));
            }
            // Supporting symptom: unstable idle speed.
            if (ctx.atIdle() && ctx.range(RPM, 0) >= 300.0)
            {
                return one(new Finding("engine.idle_unstable", Finding.Severity.INFO,
                        "idle speed unstable (" + fmt(ctx.range(RPM, 0)) + " rpm"
                        + " swing); possible misfire or idle-control issue"));
            }
            return none();
        }

        private static String cylinderOf(String code)
        {
            // P030X -> cylinder X (last digit)
            char c = code.charAt(code.length() - 1);
            return Character.isDigit(c) ? String.valueOf(c) : "?";
        }
    }

    // ------------------------------------------------------------- helpers ---

    private static List<Finding> none() { return Collections.emptyList(); }
    private static List<Finding> one(Finding f) { return Collections.singletonList(f); }

    private static String fmt(double v)
    {
        double r = Numbers.round(v, 1);
        if (r == Math.rint(r)) return Long.toString((long) r);
        return Double.toString(r);
    }

    private static String deg(double v) { return fmt(v) + " degC"; }
    private static String volt(double v) { return fmt(v) + " V"; }
}
