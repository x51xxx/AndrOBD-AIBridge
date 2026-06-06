package com.fr3ts0n.androbd.aibridge.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.fr3ts0n.androbd.aibridge.core.CoreTestSupport.agg;
import static com.fr3ts0n.androbd.aibridge.core.SignalCatalog.*;
import static org.junit.jupiter.api.Assertions.*;

class DiagnosticsTest
{
    private final DiagnosticEngine engine = StandardDiagnostics.defaultEngine();

    private List<Finding> run(Map<String, SignalAggregate> snap,
                              List<Dtc> active)
    {
        return engine.evaluate(new DiagnosticContext(snap, active, null));
    }

    private static Map<String, SignalAggregate> snap(SignalAggregate... aggs)
    {
        Map<String, SignalAggregate> m = new LinkedHashMap<>();
        for (SignalAggregate a : aggs) m.put(a.key(), a);
        return m;
    }

    private static boolean hasCode(List<Finding> fs, String code, Finding.Severity sev)
    {
        for (Finding f : fs)
        {
            if (f.code.equals(code) && f.severity == sev) return true;
        }
        return false;
    }

    @Test void leanConditionIsCritical()
    {
        // warm engine, STFT+LTFT = 5 + 12 = 17 % -> strong lean
        Map<String, SignalAggregate> s = snap(
                agg(ECT, SignalGroup.ENGINE, 88, 92, 90),
                agg(STFT_B1, SignalGroup.FUEL, 5, 5, 5),
                agg(LTFT_B1, SignalGroup.FUEL, 12, 12, 12));
        assertTrue(hasCode(run(s, null), "fuel.lean.b1", Finding.Severity.CRITICAL));
    }

    @Test void richConditionIsWarn()
    {
        Map<String, SignalAggregate> s = snap(
                agg(ECT, SignalGroup.ENGINE, 88, 92, 90),
                agg(STFT_B1, SignalGroup.FUEL, -6, -6, -6),
                agg(LTFT_B1, SignalGroup.FUEL, -6, -6, -6));
        assertTrue(hasCode(run(s, null), "fuel.rich.b1", Finding.Severity.WARN));
    }

    @Test void coldEngineSuppressesFuelTrim()
    {
        Map<String, SignalAggregate> s = snap(
                agg(ECT, SignalGroup.ENGINE, 20, 30, 25),    // cold
                agg(LTFT_B1, SignalGroup.FUEL, 20, 20, 20)); // would be lean if warm
        assertTrue(run(s, null).isEmpty());
    }

    @Test void vacuumLeakHintAtIdle()
    {
        Map<String, SignalAggregate> s = snap(
                agg(ECT, SignalGroup.ENGINE, 88, 92, 90),
                agg(RPM, SignalGroup.ENGINE, 780, 820, 800), // idle
                agg(STFT_B1, SignalGroup.FUEL, 10, 10, 10),
                agg(LTFT_B1, SignalGroup.FUEL, 4, 4, 4));
        assertTrue(hasCode(run(s, null), "fuel.vacuum_leak.b1", Finding.Severity.INFO));
    }

    @Test void engineOverheat()
    {
        Map<String, SignalAggregate> s = snap(
                agg(ECT, SignalGroup.ENGINE, 95, 121, 110));
        assertTrue(hasCode(run(s, null), "engine.overheat", Finding.Severity.CRITICAL));
    }

    @Test void transmissionOverheat()
    {
        Map<String, SignalAggregate> s = snap(
                agg(TRANS_TEMP, SignalGroup.TRANSMISSION, 90, 118, 100));
        assertTrue(hasCode(run(s, null), "trans.overheat", Finding.Severity.CRITICAL));
    }

    @Test void underchargeWarn()
    {
        Map<String, SignalAggregate> s = snap(
                agg(RPM, SignalGroup.ENGINE, 780, 820, 800),
                agg(CTRL_VOLT, SignalGroup.ELECTRICAL, 12.7, 12.9, 12.8));
        assertTrue(hasCode(run(s, null), "electrical.undercharge", Finding.Severity.WARN));
    }

    @Test void overchargeWarn()
    {
        Map<String, SignalAggregate> s = snap(
                agg(RPM, SignalGroup.ENGINE, 780, 820, 800),
                agg(CTRL_VOLT, SignalGroup.ELECTRICAL, 15.2, 15.4, 15.3));
        assertTrue(hasCode(run(s, null), "electrical.overcharge", Finding.Severity.WARN));
    }

    @Test void healthyVoltageNoFinding()
    {
        Map<String, SignalAggregate> s = snap(
                agg(RPM, SignalGroup.ENGINE, 780, 820, 800),
                agg(CTRL_VOLT, SignalGroup.ELECTRICAL, 14.1, 14.3, 14.2));
        assertTrue(run(s, null).isEmpty());
    }

    @Test void catalystDtcWarn()
    {
        List<Dtc> active = new ArrayList<>(Arrays.asList(
                new Dtc("P0420", "Catalyst System Efficiency Below Threshold")));
        assertTrue(hasCode(run(snap(), active), "emissions.catalyst", Finding.Severity.WARN));
    }

    @Test void misfireDtcIdentifiesCylinder()
    {
        List<Dtc> active = new ArrayList<>(Arrays.asList(
                new Dtc("P0301", "Cylinder 1 Misfire Detected")));
        List<Finding> fs = run(snap(), active);
        assertTrue(hasCode(fs, "engine.misfire", Finding.Severity.WARN));
        boolean mentionsCyl1 = fs.stream().anyMatch(f -> f.message.contains("cylinder 1"));
        assertTrue(mentionsCyl1);
    }

    @Test void findingsSortedCriticalFirst()
    {
        Map<String, SignalAggregate> s = snap(
                agg(ECT, SignalGroup.ENGINE, 95, 121, 110),  // critical overheat
                agg(RPM, SignalGroup.ENGINE, 780, 820, 800),
                agg(CTRL_VOLT, SignalGroup.ELECTRICAL, 12.8, 13.0, 12.9)); // warn
        List<Finding> fs = run(s, null);
        assertFalse(fs.isEmpty());
        assertEquals(Finding.Severity.CRITICAL, fs.get(0).severity);
    }
}
