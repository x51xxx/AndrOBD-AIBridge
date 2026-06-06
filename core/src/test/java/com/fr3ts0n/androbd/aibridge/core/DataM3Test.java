package com.fr3ts0n.androbd.aibridge.core;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.fr3ts0n.androbd.aibridge.core.CoreTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class DataM3Test
{
    // --- DTC catalog (S1/S4) -------------------------------------------------

    @Test void curatedDtcDescriptions()
    {
        assertEquals("Cylinder 1 Misfire Detected", DtcCatalog.describe("P0301"));
        assertEquals("Catalyst System Efficiency Below Threshold (Bank 1)",
                DtcCatalog.describe("P0420"));
        assertEquals("Torque Converter Clutch Circuit Malfunction",
                DtcCatalog.describe("P0740")); // transmission
    }

    @Test void structuralFallbackForUnknownCodes()
    {
        // P0387 -> powertrain, third char '3' = ignition/misfire, generic
        String d = DtcCatalog.describe("P0387");
        assertTrue(d.contains("powertrain"));
        assertTrue(d.contains("ignition"));
        assertTrue(d.contains("generic"));
        assertEquals("network", DtcCatalog.system("U0100"));
    }

    @Test void manufacturerSpecificStructural()
    {
        String d = DtcCatalog.describe("P1234");
        assertTrue(d.contains("manufacturer-specific"));
    }

    @Test void bareDtcGetsDescribed()
    {
        Dtc dtc = Dtc.of("P0171");
        assertEquals("System Too Lean (Bank 1)", dtc.description);
        assertEquals(Dtc.Source.GENERIC, dtc.source);
    }

    // --- Computed fuel consumption (S2/AC10) ---------------------------------

    @Test void fuelRateComputedFromMafWhenPidAbsent()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate("Mass Air Flow;MAF;;g/s");
        feed(c, clk, "Mass Air Flow", new double[]{10, 10, 10}, 1000);

        SignalAggregate fr = c.snapshot().get(SignalCatalog.FUEL_RATE);
        assertNotNull(fr, "FUEL_RATE should be derived from MAF");
        assertEquals(SignalGroup.FUEL, fr.group());
        // 10 g/s / 14.7 * 3600 / 745 g/L = ~3.287 L/h
        assertEquals(3.287, fr.last, 0.05);
        assertEquals("L/h", fr.unit());
    }

    @Test void fuelEconomyComputedFromRateAndSpeed()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate("Vehicle Speed;Speed;;km/h\nMass Air Flow;MAF;;g/s");
        feed(c, clk, "Vehicle Speed", new double[]{50, 50, 50}, 1000);
        feed(c, clk, "Mass Air Flow", new double[]{10, 10, 10}, 1000);

        SignalAggregate econ = c.snapshot().get(SignalCatalog.FUEL_ECONOMY);
        assertNotNull(econ, "FUEL_ECONOMY should be derived");
        // ~3.287 L/h at 50 km/h -> 6.57 L/100km
        assertEquals(6.57, econ.last, 0.2);
        assertEquals("L/100km", econ.unit());
    }

    @Test void hostFuelRateSuppressesDerivation()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate("Engine Fuel Rate;Fuel rate;;L/h\nMass Air Flow;MAF;;g/s");
        feed(c, clk, "Mass Air Flow", new double[]{10, 10}, 1000);
        feed(c, clk, "Engine Fuel Rate", new double[]{2.0, 2.0}, 1000);

        SignalAggregate fr = c.snapshot().get(SignalCatalog.FUEL_RATE);
        assertNotNull(fr);
        // Should reflect the host PID (2.0), not a MAF-derived value (~3.3).
        assertEquals(2.0, fr.last, 1e-9);
    }

    @Test void noEconomyAtStandstill()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate("Vehicle Speed;Speed;;km/h\nMass Air Flow;MAF;;g/s");
        feed(c, clk, "Vehicle Speed", new double[]{0, 0}, 1000);
        feed(c, clk, "Mass Air Flow", new double[]{5, 5}, 1000);
        assertNull(c.snapshot().get(SignalCatalog.FUEL_ECONOMY));
    }

    // --- Custom signal definitions / OBDb (S3/S5, AC11) ----------------------

    @Test void customDefinitionResolvesToCanonicalKeyAndGroup()
    {
        int n = SignalCatalog.loadDefinitions(
                "# per-make transmission PID\n" +
                "GBX_OIL_P|transmission|kPa|GEARBOX_OIL_PRESSURE,GBX_OIL_P");
        assertEquals(1, n);

        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate("Gearbox Oil Pressure;Gearbox oil pressure;;kPa");
        feed(c, clk, "Gearbox Oil Pressure", new double[]{120, 130}, 1000);

        SignalAggregate a = c.snapshot().get("GBX_OIL_P");
        assertNotNull(a, "custom-defined signal should resolve to its key");
        assertEquals(SignalGroup.TRANSMISSION, a.group());
        assertEquals("kPa", a.unit());
    }

    @Test void unknownSignalGroupedHeuristically()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate("Clutch Slip;Clutch slip ratio;;%");
        feed(c, clk, "Clutch Slip", new double[]{1, 2}, 1000);

        SignalAggregate a = c.snapshot().get("Clutch Slip");
        assertNotNull(a);
        assertEquals(SignalGroup.TRANSMISSION, a.group()); // "clutch" keyword
    }
}
