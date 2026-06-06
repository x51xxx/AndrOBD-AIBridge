package com.fr3ts0n.androbd.aibridge.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.fr3ts0n.androbd.aibridge.core.CoreTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class FrameTest
{
    private DataCollector collectorWithEngineData(MutableClock clk)
    {
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate(
                "RPM;Engine RPM;;rpm\n" +
                "Engine Coolant Temp;Coolant;;degC");
        feed(c, clk, "RPM", new double[]{800, 1200, 1600, 2000, 2400}, 1000);
        feed(c, clk, "Engine Coolant Temp", new double[]{80, 84, 88, 90, 92}, 1000);
        return c;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> child(Map<String, Object> m, String key)
    {
        return (Map<String, Object>) m.get(key);
    }

    @Test void standardFrameHasSchemaAndAggregates()
    {
        MutableClock clk = new MutableClock(1_700_000_000_000L);
        DataCollector c = collectorWithEngineData(clk);

        AiBridgeConfig cfg = new AiBridgeConfig();
        cfg.profile = ReportProfiles.ENGINE_PERF;

        AiFrame frame = new AiFrameBuilder(StandardDiagnostics.defaultEngine(), clk)
                .build(c, cfg);
        Map<String, Object> root = frame.toJsonMap();

        assertEquals(AiFrame.SCHEMA, root.get("schema"));
        assertEquals(60L, root.get("window_seconds"));
        assertEquals("engine", "engine"); // sanity
        Map<String, Object> engine = child(child(root, "signals"), "engine");
        assertNotNull(engine);
        Map<String, Object> rpm = child(engine, SignalCatalog.RPM);
        // AC4: last/min/max/mean/unit/n present
        assertTrue(rpm.containsKey("last"));
        assertTrue(rpm.containsKey("min"));
        assertTrue(rpm.containsKey("max"));
        assertTrue(rpm.containsKey("mean"));
        assertTrue(rpm.containsKey("unit"));
        assertTrue(rpm.containsKey("n"));
        assertEquals("rpm", rpm.get("unit"));
    }

    @Test void serializedFrameIsAsciiAndParsesAsJsonShape()
    {
        MutableClock clk = new MutableClock(1_700_000_000_000L);
        DataCollector c = collectorWithEngineData(clk);
        AiBridgeConfig cfg = new AiBridgeConfig();
        cfg.profile = ReportProfiles.ENGINE_PERF;

        AiFrame frame = new AiFrameBuilder(StandardDiagnostics.defaultEngine(), clk).build(c, cfg);
        String json = AiFrameSerializer.toJson(frame);

        for (int i = 0; i < json.length(); i++)
        {
            assertTrue(json.charAt(i) < 128, "non-ASCII char at " + i);
        }
        assertTrue(json.startsWith("{") && json.endsWith("}"));
        assertTrue(json.contains("\"schema\":\"androbd.ai_frame.v1\""));
        assertTrue(json.contains("\"RPM\":{"));
    }

    @Test void detailMinimalEmitsLastOnly()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = collectorWithEngineData(clk);
        AiBridgeConfig cfg = new AiBridgeConfig();
        cfg.profile = ReportProfile.builder("min", "min")
                .groups(SignalGroup.ENGINE)
                .detail(DetailLevel.MINIMAL)
                .build();

        AiFrame frame = new AiFrameBuilder(StandardDiagnostics.defaultEngine(), clk).build(c, cfg);
        Map<String, Object> rpm = child(child(child(frame.toJsonMap(), "signals"),
                "engine"), SignalCatalog.RPM);
        assertTrue(rpm.containsKey("last"));
        assertFalse(rpm.containsKey("mean"));
        assertFalse(rpm.containsKey("n"));
    }

    @Test void detailFullEmitsRawSamples()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = collectorWithEngineData(clk);
        AiBridgeConfig cfg = new AiBridgeConfig();
        cfg.profile = ReportProfile.builder("full", "full")
                .groups(SignalGroup.ENGINE)
                .detail(DetailLevel.FULL)
                .build();

        AiFrame frame = new AiFrameBuilder(StandardDiagnostics.defaultEngine(), clk).build(c, cfg);
        Map<String, Object> rpm = child(child(child(frame.toJsonMap(), "signals"),
                "engine"), SignalCatalog.RPM);
        assertTrue(rpm.containsKey("samples"));
        assertEquals(5, ((List<?>) rpm.get("samples")).size());
    }

    @Test void tokenBudgetKeepsTopN()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate(
                "RPM;Engine RPM;;rpm\n" +
                "MAF;Mass air flow;;g/s\n" +
                "Throttle Position;Throttle;;%");
        feed(c, clk, "RPM", new double[]{800, 3000}, 1000);          // big range
        feed(c, clk, "MAF", new double[]{2, 40}, 1000);             // big relative range
        feed(c, clk, "Throttle Position", new double[]{20, 21}, 1000); // tiny range

        AiBridgeConfig cfg = new AiBridgeConfig();
        cfg.profile = ReportProfile.builder("b", "b")
                .groups(SignalGroup.ENGINE)
                .detail(DetailLevel.STANDARD)
                .maxSignals(2)
                .build();

        AiFrame frame = new AiFrameBuilder(StandardDiagnostics.defaultEngine(), clk).build(c, cfg);
        assertEquals(2, frame.signalCount());
        Map<String, Object> engine = child(child(frame.toJsonMap(), "signals"), "engine");
        assertFalse(engine.containsKey(SignalCatalog.THROTTLE)); // lowest variation dropped
    }

    @Test void dropUnchangedRemovesFlatSignals()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate("RPM;Engine RPM;;rpm\nMAF;Mass air flow;;g/s");
        feed(c, clk, "RPM", new double[]{800, 3000}, 1000); // varies
        feed(c, clk, "MAF", new double[]{5, 5, 5}, 1000);   // flat

        AiBridgeConfig cfg = new AiBridgeConfig();
        cfg.profile = ReportProfile.builder("d", "d")
                .groups(SignalGroup.ENGINE)
                .dropUnchanged(true)
                .build();

        AiFrame frame = new AiFrameBuilder(StandardDiagnostics.defaultEngine(), clk).build(c, cfg);
        Map<String, Object> engine = child(child(frame.toJsonMap(), "signals"), "engine");
        assertTrue(engine.containsKey(SignalCatalog.RPM));
        assertFalse(engine.containsKey(SignalCatalog.MAF));
    }

    @Test void dtcVehicleAndNotesPopulated()
    {
        MutableClock clk = new MutableClock(0);
        DataCollector c = new DataCollector(60, 1000, clk);
        c.onDataListUpdate(
                "Engine Coolant Temp;Coolant;;degC\n" +
                "SHRTFT1;Short fuel trim b1;;%\n" +
                "LONGFT1;Long fuel trim b1;;%");
        feed(c, clk, "Engine Coolant Temp", new double[]{90, 91}, 1000);
        feed(c, clk, "SHRTFT1", new double[]{6, 6}, 1000);
        feed(c, clk, "LONGFT1", new double[]{13, 13}, 1000); // total 19 -> lean critical

        VehicleInfo v = new VehicleInfo();
        v.vin = "WVWZZZ1234567890";
        v.protocol = "ISO 15765-4 CAN";

        List<Dtc> active = new ArrayList<>(Arrays.asList(
                new Dtc("P0301", "Cylinder 1 Misfire Detected")));
        Map<String, Object> freeze = new LinkedHashMap<>();
        freeze.put("RPM", 2450);
        freeze.put("SPEED", 60);

        AiBridgeConfig cfg = new AiBridgeConfig();
        cfg.profile = ReportProfiles.FULL_SNAPSHOT;

        AiFrame frame = new AiFrameBuilder(StandardDiagnostics.defaultEngine(), clk)
                .build(c, cfg, v, active, null, freeze);
        Map<String, Object> root = frame.toJsonMap();

        assertEquals("WVWZZZ1234567890", child(root, "vehicle").get("vin"));
        Map<String, Object> dtc = child(root, "dtc");
        assertEquals(1, ((List<?>) dtc.get("active")).size());
        assertTrue(dtc.containsKey("freeze_frame"));

        @SuppressWarnings("unchecked")
        List<String> notes = (List<String>) (List<?>) root.get("notes");
        assertNotNull(notes);
        boolean lean = notes.stream().anyMatch(n -> n.contains("lean"));
        boolean misfire = notes.stream().anyMatch(n -> n.contains("misfire"));
        assertTrue(lean, "expected a lean note");
        assertTrue(misfire, "expected a misfire note");
    }
}
