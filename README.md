# AndrOBD AIBridge

An [AndrOBD](https://github.com/fr3ts0n/AndrOBD) plugin that turns a live OBD-II
session into compact, **AI-ready JSON frames** (`androbd.ai_frame.v1`): it
collects the host's unfiltered data stream into sliding windows, compresses each
signal into windowed statistics, runs research-backed **diagnostic scenarios**,
and emits a token-efficient frame to one or more output sinks (clipboard, file,
HTTP, MQTT).

Built as a **plugin**, not a core fork, so it tracks AndrOBD upstream without
merge conflicts (per the project specification).

## Why

LLM agents reason much better over a few kilobytes of *semantically compressed*
telemetry than over thousands of raw sample rows. AIBridge does that compression
on-device:

- raw time series → `last / min / max / mean / slope / n` per signal,
- active DTCs + freeze-frame as a snapshot of conditions,
- short derived **notes** (e.g. *"fuel trim b1 high (19.4%); strong lean
  condition"*),
- selectable **report profiles** controlling exactly what to collect and at what
  detail level.

See `docs/diagnostic-scenarios.md` for the full scenario/profile catalog and
`docs/sample_ai_frame.json` for a real generated frame.

## Modules

| Module     | Type                | Builds here? | Contents |
|------------|---------------------|--------------|----------|
| `:core`    | pure-Java library   | ✅ yes        | collection, aggregation, profiles, diagnostics, JSON serializer — fully unit-tested on the JVM |
| `:aibridge`| Android application  | needs Android SDK | the AndrOBD plugin Service, configuration UI, and output sinks |

Keeping the analytical logic in a dependency-free `:core` means the AI-frame
format is produced by a **single serializer** shared by the plugin and any UI
export, and is testable without an emulator or device.

## The AI frame (`androbd.ai_frame.v1`)

```jsonc
{
  "schema": "androbd.ai_frame.v1",
  "captured_at": "2025-06-06T11:40:35Z",
  "window_seconds": 60,
  "profile": "fuel_system",
  "detail": "extended",
  "vehicle": { "vin": "...", "protocol": "ISO 15765-4 CAN" },
  "dtc": {
    "active": [ { "code": "P0301", "desc": "Cylinder 1 Misfire Detected", "source": "generic" } ],
    "pending": [],
    "freeze_frame": { "RPM": 2450, "SPEED": 60, "ECT": 92 }
  },
  "signals": {
    "fuel":   { "LTFT_B1": { "last": 13, "min": 12, "max": 14, "mean": 13, "unit": "%", "n": 5 } },
    "engine": { "RPM": { "last": 900, "min": 820, "max": 2100, "mean": 1414, "unit": "rpm", "n": 5 } }
  },
  "notes": [ "[critical] fuel trim b1 high (19.4%); strong lean condition - ..." ]
}
```

Rules: ASCII-only keys/units (`degC`, not `°C`), empty groups/sections omitted,
integral numbers without a trailing `.0`.

## Report profiles & detail levels

Pick a **profile** to control what the agent receives:

- `full_snapshot` — everything, full detail incl. raw `samples[]` ("collect as
  much as possible"),
- `overview` (default), `dashboard`,
- focused diagnostics: `fuel_system`, `emissions`, `engine`, `transmission`,
  `charging`.

Detail levels: `minimal` → `standard` → `extended` (+trend) → `full` (+raw
samples). Full catalog in `docs/diagnostic-scenarios.md`.

## Diagnostic scenarios

Research-backed heuristics that add `notes` to the frame: fuel-trim lean/rich
and vacuum-leak detection, engine overheating, transmission overheat, charging
under/overcharge, catalyst efficiency, and misfire. Thresholds and rationale are
documented in `docs/diagnostic-scenarios.md`.

## Data coverage (M3)

- **Extended DTC descriptions** — local catalog of common generic/transmission
  codes plus SAE J2012 structural decoding, so bare codes carry meaning.
- **Computed fuel consumption** — `FUEL_RATE` derived from MAF (gasoline/diesel/
  LPG model) when the PID is absent, plus `FUEL_ECONOMY` (L/100km) from rate and
  speed.
- **Custom / per-make signals** — an extensible catalog loads OBDb-style
  definitions from `<app-files>/custom/aibridge_signals.txt`
  (`KEY|group|unit|aliases`), and unmatched signals are grouped heuristically.
  See `docs/custom-signals.example.txt`.

## Table view & export (M4)

The plugin includes a built-in **table view** (`FrameViewActivity`) that renders
the current frame as `Description | Value | Unit | min | max | mean`, with
**Generate**, **Copy frame** (clipboard), **Export JSON** and **Export CSV**
actions. The table, clipboard and exports are produced by the same
`FrameTable` / `AiFrameSerializer` used by the sinks, so they never diverge from
the JSON frame. Open it from the plugin's settings ("Table view / export") or
its launcher icon.

## Output sinks (spec 6.5)

Configurable, at least one enabled:

- **clipboard** (MVP default),
- **file** — JSON under `<app-files>/ai/` with a timestamped name,
- **HTTP POST** — to an agent endpoint (URL + headers),
- **MQTT** — publish to a topic (reuses the MqttPublisher client).

An optional **prompt template** (`{frame}` placeholder) wraps the JSON for LLM
sinks.

## Building & testing

Full step-by-step build, install and **ELM327-emulator** verification (M0/M1)
are in **[`docs/BUILD.md`](docs/BUILD.md)**. Quick reference:

### Core (no Android SDK required)

```bash
./gradlew :core:test
```

Runs all pure-JVM unit tests (40): parsing, windowing, token budget, detail
levels, every diagnostic scenario, computed fuel signals, DTC catalog, table
rendering and end-to-end frame serialization. `:core` can also be built with the
JUnit console standalone when no Gradle/Android setup is available
(see `docs/BUILD.md`).

### Plugin APK (requires Android SDK)

```bash
./gradlew :aibridge:assembleDebug   # -> aibridge/build/outputs/apk/debug/
```

The `:aibridge` module depends on the AndrOBD plugin framework
(`com.github.fr3ts0n:AndrOBD-libplugin` via JitPack — pin a commit/tag for
reproducible builds) and on the Paho MQTT client. Install the APK alongside
AndrOBD; the host discovers it via the `IDENTIFY` broadcast and lists it under
plugins.

### Try it without a car

Run [Ircama/ELM327-emulator](https://github.com/Ircama/ELM327-emulator)
(`elm -n 35000`), point AndrOBD's network adapter at it (`10.0.2.2:35000` from an
AVD), connect, then trigger the plugin and paste the clipboard. Details in
[`docs/BUILD.md`](docs/BUILD.md).


## How it plugs into AndrOBD

`AiBridgePlugin` extends the framework `Plugin` service and implements
`ConfigurationHandler`, `ActionHandler` and `DataReceiver`, so the host
auto-derives FEATURES = `PLUGIN_CONFIG | MANUAL_ACTION | DATA_UPDATE`. The host
streams `DATALIST` (signal registry) and `DATA` (`key=value`) updates into the
collector; a manual `ACTION` (or the configurable capture interval) builds a
frame and dispatches it to the sinks.

## License

GPL-3.0-or-later, compatible with the AndrOBD base project and the plugin
framework. See `LICENSE`.
