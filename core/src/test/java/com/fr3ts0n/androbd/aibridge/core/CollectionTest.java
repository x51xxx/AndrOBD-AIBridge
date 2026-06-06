package com.fr3ts0n.androbd.aibridge.core;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.fr3ts0n.androbd.aibridge.core.CoreTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class CollectionTest
{
    @Test void parsesLeadingNumbers()
    {
        assertEquals(2450.0, Numbers.parseLeadingNumber("2450"));
        assertEquals(92.0, Numbers.parseLeadingNumber("92 degC"));
        assertEquals(-4.1, Numbers.parseLeadingNumber("-4.1%"));
        assertTrue(Double.isNaN(Numbers.parseLeadingNumber("----")));
        assertTrue(Double.isNaN(Numbers.parseLeadingNumber("WVWZZZ")));
    }

    @Test void dataListBuildsCanonicalRegistry()
    {
        MutableClock clk = new MutableClock(1_000_000);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate(
                "RPM;Engine RPM;820;rpm\n" +
                "Engine Coolant Temp;Coolant;90;°C\n" +
                "SHRTFT1;Short term fuel trim b1;2;%");
        // unit normalized to ASCII, coolant resolved to ECT group ENGINE
        Map<String, SignalAggregate> snap = c.snapshot();
        assertTrue(snap.containsKey(SignalCatalog.RPM));
        assertTrue(snap.containsKey(SignalCatalog.ECT));
        assertTrue(snap.containsKey(SignalCatalog.STFT_B1));
        assertEquals("degC", snap.get(SignalCatalog.ECT).unit());
        assertEquals(SignalGroup.ENGINE, snap.get(SignalCatalog.RPM).group());
        assertEquals(SignalGroup.FUEL, snap.get(SignalCatalog.STFT_B1).group());
    }

    @Test void windowAggregatesLastMinMaxMeanSlopeN()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate("RPM;Engine RPM;;rpm");
        // rising ramp 800,900,1000,1100,1200 at 1s spacing
        feed(c, clk, "RPM", new double[]{800, 900, 1000, 1100, 1200}, 1000);
        SignalAggregate a = c.snapshot().get(SignalCatalog.RPM);
        assertEquals(5, a.n);
        assertEquals(1200, a.last);
        assertEquals(800, a.min);
        assertEquals(1200, a.max);
        assertEquals(1000, a.mean, 1e-9);
        assertEquals(100.0, a.slope, 1e-6); // +100 rpm/s
    }

    @Test void oldSamplesDropOutOfWindow()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(10, 1000, clk); // 10s window
        c.onDataListUpdate("RPM;Engine RPM;;rpm");
        c.onDataUpdate("RPM", "800");
        clk.advance(20_000); // 20s later -> first sample expired
        c.onDataUpdate("RPM", "1000");
        SignalAggregate a = c.snapshot().get(SignalCatalog.RPM);
        assertEquals(1, a.n);
        assertEquals(1000, a.last);
    }
}
