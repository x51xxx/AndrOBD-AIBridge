# Diagnostic scenarios & report profiles

This document describes the research-backed **diagnostic scenarios** the AIBridge
plugin can detect, and the **report profiles** that select what data is collected
for the agent and at what level of detail.

Everything here lives in the pure-Java `:core` module and is unit tested, so the
behaviour is identical whether a frame is produced by the plugin, the periodic
capture loop, or the UI export.

---

## 1. Report profiles

A **report profile** (`ReportProfile`) is a reusable template that declares, for a
given analysis goal:

- **which** signals to collect (by group and/or explicit canonical key),
- **what** sections to include (signals, DTCs, freeze-frame, vehicle, notes),
- **what detail level** each signal is emitted at,
- the **token budget** (max signals, drop-unchanged, rounding).

### Detail levels (`DetailLevel`)

| Level      | Per-signal fields                         | Use case |
|------------|-------------------------------------------|----------|
| `minimal`  | `last` (+ `unit`)                         | dashboard / smallest frame |
| `standard` | `last/min/max/mean/unit/n`                | default windowed aggregate |
| `extended` | standard + `slope` (trend)                | time-series reasoning |
| `full`     | extended + raw `samples[]`                | deep analysis, "collect as much as possible" |

### Built-in profiles (`ReportProfiles`)

| id             | Name                     | Focus |
|----------------|--------------------------|-------|
| `full_snapshot`| Full vehicle snapshot    | every group, `full` detail with raw samples |
| `overview`     | Overview                 | all groups, `standard`, drop-unchanged, top-24 |
| `dashboard`    | Dashboard (latest only)  | `minimal`, no notes, top-16 |
| `fuel_system`  | Fuel system diagnostic   | trims, O2, MAF/MAP, load, rpm — lean/rich/vacuum |
| `emissions`    | Emissions and catalyst   | O2 sensors, catalyst temp, trims |
| `engine`       | Engine performance       | core engine signals, `extended` |
| `transmission` | Transmission             | trans temp + load/speed context |
| `charging`     | Charging system          | control-module voltage + engine state |

Profiles are selected in the plugin configuration screen and can be overridden
(detail level, max-signals) per the user's needs. Custom profiles can be added
at runtime via `ReportProfiles.register(...)`.

---

## 2. Diagnostic scenarios (`StandardDiagnostics`)

Each scenario inspects the windowed aggregates and DTCs and, when its condition
holds, emits a short ASCII `note` (severity-tagged) into the frame. Thresholds
come from standard automotive OBD-II diagnostic practice.

### 2.1 Fuel trim — lean / rich / vacuum leak
- Normal fuel-trim correction is within **±10 %**; sustained values beyond
  **±15 %** warrant investigation (catalyst/engine risk).
- Persistently **positive** trim ⇒ **lean** (excess air: vacuum leak, MAF
  problem) or insufficient fuel; persistently **negative** ⇒ **rich**.
- A large positive trim that is **worst at idle** (highest manifold vacuum)
  points to an unmetered-air / **vacuum leak**.
- Only evaluated with the engine **warm** (closed loop, ECT > 60 °C).

### 2.2 Engine overheating
- Normal coolant ≈ 85–104 °C. Window **max ≥ 110 °C** ⇒ warn,
  **≥ 120 °C** ⇒ critical.

### 2.3 Transmission overheat
- ATF is safe up to ≈ **104 °C (220 °F)**; above ≈ **116 °C (240 °F)** oxidation
  and clutch damage begin. Mapped to warn / critical on window max.

### 2.4 Charging system
- A healthy 12 V system charges at **≈ 13.5–14.8 V** with the engine running.
  Sustained **< 13.2 V** ⇒ undercharge (alternator/belt/regulator),
  **< 12.4 V** ⇒ critical, **> 15.0 V** ⇒ overcharge (regulator fault).

### 2.5 Catalyst efficiency
- `P0420/P0421/P0430/P0431` ⇒ catalyst efficiency fault.
- Heuristic: a healthy **downstream O2** sensor stays relatively steady; wide
  swings (mirroring the upstream sensor) hint at poor conversion.

### 2.6 Misfire
- `P0300`–`P0312` isolate random / per-cylinder misfire (cylinder = last digit).
- Supporting symptom: unstable idle rpm (large idle-speed swing).

---

## 3. Sources

Thresholds and heuristics above are consolidated from public automotive
diagnostic references on fuel-trim interpretation, catalyst/O2 diagnostics,
coolant/transmission temperature limits, and 12 V charging-system behaviour
(see the project notes / commit history for the specific articles consulted).
They are intended as **screening heuristics** for an AI agent, not as a
substitute for a full workshop diagnosis.
