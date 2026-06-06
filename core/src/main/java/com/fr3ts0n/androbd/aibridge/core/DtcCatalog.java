package com.fr3ts0n.androbd.aibridge.core;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Local DTC description database (spec S1/S4).
 *
 * <p>Provides a human-readable description for a trouble code so the AI frame
 * carries meaning, not just the bare code. It combines:</p>
 * <ol>
 *   <li>a curated map of the most common generic (SAE) powertrain and
 *       transmission codes, and</li>
 *   <li>a structural decoder following the SAE J2012 code layout, so even an
 *       uncurated {@code P/C/B/U} code gets a sensible subsystem description.</li>
 * </ol>
 *
 * <p>Manufacturer-specific codes (second digit {@code 1}) are reported as such;
 * a richer per-make database can be layered on later (OBDb).</p>
 */
public final class DtcCatalog
{
    private static final Map<String, String> CURATED = new HashMap<>();

    private DtcCatalog() {}

    /** Best available description for {@code code}; never {@code null}. */
    public static String describe(String code)
    {
        if (code == null) return "";
        String c = code.trim().toUpperCase(Locale.ROOT);
        String curated = CURATED.get(c);
        if (curated != null) return curated;
        return structural(c);
    }

    /** Top-level system for a code: powertrain/chassis/body/network. */
    public static String system(String code)
    {
        if (code == null || code.isEmpty()) return "unknown";
        switch (Character.toUpperCase(code.charAt(0)))
        {
            case 'P': return "powertrain";
            case 'C': return "chassis";
            case 'B': return "body";
            case 'U': return "network";
            default:  return "unknown";
        }
    }

    /** Structural description from the J2012 code layout (fallback). */
    static String structural(String c)
    {
        if (c.length() < 2) return "unknown trouble code";
        String sys = system(c);
        boolean mfr = c.length() >= 2 && c.charAt(1) == '1';
        String subsystem = "";
        if (c.charAt(0) == 'P' && c.length() >= 3)
        {
            subsystem = powertrainSubsystem(c.charAt(2));
        }
        StringBuilder sb = new StringBuilder();
        sb.append(sys);
        if (!subsystem.isEmpty()) sb.append(" - ").append(subsystem);
        sb.append(mfr ? " (manufacturer-specific)" : " (generic)");
        return sb.toString();
    }

    /** Third character of a P-code maps to a subsystem (SAE J2012). */
    private static String powertrainSubsystem(char third)
    {
        switch (Character.toUpperCase(third))
        {
            case '0': return "fuel/air metering and emission controls";
            case '1': return "fuel and air metering";
            case '2': return "fuel and air metering (injector circuit)";
            case '3': return "ignition system or misfire";
            case '4': return "auxiliary emission controls";
            case '5': return "vehicle speed, idle control, auxiliary inputs";
            case '6': return "computer output circuit";
            case '7':
            case '8':
            case '9': return "transmission";
            case 'A':
            case 'B':
            case 'C': return "hybrid propulsion";
            default:  return "";
        }
    }

    static
    {
        // Fuel & air metering
        put("P0100", "Mass or Volume Air Flow Circuit Malfunction");
        put("P0101", "Mass Air Flow Circuit Range/Performance");
        put("P0102", "Mass Air Flow Circuit Low Input");
        put("P0103", "Mass Air Flow Circuit High Input");
        put("P0106", "Manifold Absolute Pressure Range/Performance");
        put("P0107", "Manifold Absolute Pressure Circuit Low Input");
        put("P0108", "Manifold Absolute Pressure Circuit High Input");
        put("P0112", "Intake Air Temperature Circuit Low Input");
        put("P0113", "Intake Air Temperature Circuit High Input");
        put("P0116", "Engine Coolant Temperature Range/Performance");
        put("P0117", "Engine Coolant Temperature Circuit Low Input");
        put("P0118", "Engine Coolant Temperature Circuit High Input");
        put("P0120", "Throttle/Pedal Position Sensor A Circuit Malfunction");
        put("P0121", "Throttle/Pedal Position Sensor A Range/Performance");
        put("P0122", "Throttle/Pedal Position Sensor A Circuit Low Input");
        put("P0123", "Throttle/Pedal Position Sensor A Circuit High Input");
        put("P0128", "Coolant Thermostat Below Regulating Temperature");
        // O2 sensors
        put("P0130", "O2 Sensor Circuit (Bank 1 Sensor 1)");
        put("P0131", "O2 Sensor Circuit Low Voltage (Bank 1 Sensor 1)");
        put("P0132", "O2 Sensor Circuit High Voltage (Bank 1 Sensor 1)");
        put("P0133", "O2 Sensor Circuit Slow Response (Bank 1 Sensor 1)");
        put("P0134", "O2 Sensor Circuit No Activity (Bank 1 Sensor 1)");
        put("P0135", "O2 Sensor Heater Circuit (Bank 1 Sensor 1)");
        put("P0136", "O2 Sensor Circuit (Bank 1 Sensor 2)");
        put("P0137", "O2 Sensor Circuit Low Voltage (Bank 1 Sensor 2)");
        put("P0138", "O2 Sensor Circuit High Voltage (Bank 1 Sensor 2)");
        put("P0140", "O2 Sensor Circuit No Activity (Bank 1 Sensor 2)");
        put("P0141", "O2 Sensor Heater Circuit (Bank 1 Sensor 2)");
        // Fuel system rich/lean
        put("P0171", "System Too Lean (Bank 1)");
        put("P0172", "System Too Rich (Bank 1)");
        put("P0174", "System Too Lean (Bank 2)");
        put("P0175", "System Too Rich (Bank 2)");
        put("P0190", "Fuel Rail Pressure Sensor Circuit Malfunction");
        put("P0200", "Injector Circuit Malfunction");
        put("P0217", "Engine Coolant Over Temperature Condition");
        put("P0218", "Transmission Fluid Over Temperature Condition");
        // Misfire
        put("P0300", "Random/Multiple Cylinder Misfire Detected");
        put("P0301", "Cylinder 1 Misfire Detected");
        put("P0302", "Cylinder 2 Misfire Detected");
        put("P0303", "Cylinder 3 Misfire Detected");
        put("P0304", "Cylinder 4 Misfire Detected");
        put("P0305", "Cylinder 5 Misfire Detected");
        put("P0306", "Cylinder 6 Misfire Detected");
        put("P0307", "Cylinder 7 Misfire Detected");
        put("P0308", "Cylinder 8 Misfire Detected");
        // Knock / crank / cam
        put("P0325", "Knock Sensor 1 Circuit (Bank 1)");
        put("P0335", "Crankshaft Position Sensor A Circuit");
        put("P0340", "Camshaft Position Sensor A Circuit");
        // Emission controls
        put("P0401", "Exhaust Gas Recirculation Flow Insufficient Detected");
        put("P0402", "Exhaust Gas Recirculation Flow Excessive Detected");
        put("P0420", "Catalyst System Efficiency Below Threshold (Bank 1)");
        put("P0421", "Warm Up Catalyst Efficiency Below Threshold (Bank 1)");
        put("P0430", "Catalyst System Efficiency Below Threshold (Bank 2)");
        put("P0431", "Warm Up Catalyst Efficiency Below Threshold (Bank 2)");
        put("P0440", "Evaporative Emission Control System Malfunction");
        put("P0442", "Evaporative Emission System Leak Detected (small leak)");
        put("P0446", "Evaporative Emission System Vent Control Circuit");
        put("P0455", "Evaporative Emission System Leak Detected (large leak)");
        // Speed / idle / output
        put("P0500", "Vehicle Speed Sensor Malfunction");
        put("P0505", "Idle Air Control System Malfunction");
        put("P0506", "Idle Air Control System RPM Lower Than Expected");
        put("P0507", "Idle Air Control System RPM Higher Than Expected");
        // Voltage / computer
        put("P0562", "System Voltage Low");
        put("P0563", "System Voltage High");
        put("P0601", "Internal Control Module Memory Check Sum Error");
        put("P0606", "ECM/PCM Processor Fault");
        // Transmission (S4)
        put("P0700", "Transmission Control System Malfunction");
        put("P0705", "Transmission Range Sensor Circuit Malfunction (PRNDL)");
        put("P0710", "Transmission Fluid Temperature Sensor Circuit");
        put("P0715", "Input/Turbine Speed Sensor Circuit Malfunction");
        put("P0720", "Output Speed Sensor Circuit Malfunction");
        put("P0730", "Incorrect Gear Ratio");
        put("P0740", "Torque Converter Clutch Circuit Malfunction");
        put("P0741", "Torque Converter Clutch Circuit Performance/Stuck Off");
        put("P0750", "Shift Solenoid A Malfunction");
        put("P0755", "Shift Solenoid B Malfunction");
        put("P0760", "Shift Solenoid C Malfunction");
    }

    private static void put(String code, String desc) { CURATED.put(code, desc); }
}
