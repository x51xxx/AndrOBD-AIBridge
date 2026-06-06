package com.fr3ts0n.androbd.aibridge.core;

import org.junit.jupiter.api.Test;

import static com.fr3ts0n.androbd.aibridge.core.CoreTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class FrameTableTest
{
    private AiFrame engineFrame()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate(
                "RPM;Engine RPM;;rpm\n" +
                "Engine Coolant Temp;Coolant;;degC");
        feed(c, clk, "RPM", new double[]{800, 1200, 1600}, 1000);
        feed(c, clk, "Engine Coolant Temp", new double[]{80, 85, 90}, 1000);

        AiBridgeConfig cfg = new AiBridgeConfig();
        cfg.profile = ReportProfiles.ENGINE_PERF;
        return new AiFrameBuilder(StandardDiagnostics.defaultEngine(), clk).build(c, cfg);
    }

    @Test void rowsMirrorFrameSignals()
    {
        FrameTable t = FrameTable.of(engineFrame());
        assertEquals(2, t.rows().size());
        FrameTable.Row rpm = t.rows().stream()
                .filter(r -> r.key.equals(SignalCatalog.RPM)).findFirst().orElse(null);
        assertNotNull(rpm);
        assertEquals(800, rpm.min, 1e-9);
        assertEquals(1600, rpm.max, 1e-9);
        assertEquals(1200, rpm.mean, 1e-9);
        assertEquals("rpm", rpm.unit);
        assertEquals("Coolant", t.rows().stream()
                .filter(r -> r.key.equals(SignalCatalog.ECT)).findFirst().get().description);
    }

    @Test void plainTextHasHeaderAndRows()
    {
        String txt = FrameTable.of(engineFrame()).toPlainText();
        assertTrue(txt.contains("GROUP"));
        assertTrue(txt.contains("SIGNAL"));
        assertTrue(txt.contains("MEAN"));
        assertTrue(txt.contains("Engine RPM"));
        // header underline present
        assertTrue(txt.contains("----"));
    }

    @Test void csvHasHeaderAndRowPerSignal()
    {
        String csv = FrameTable.of(engineFrame()).toCsv();
        String[] lines = csv.trim().split("\n");
        assertEquals(3, lines.length); // header + 2 signals
        assertEquals("group,signal,value,unit,min,max,mean,n", lines[0]);
        assertTrue(csv.contains("engine,Engine RPM,"));
    }
}
