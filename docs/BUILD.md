# Build, install & test guide

This guide covers building the AIBridge plugin, installing it next to AndrOBD,
and verifying the live `DATALIST`/`DATA` flow on an **ELM327 emulator** (no car
needed) — i.e. milestones **M0** (data flow on emulator) and **M1** (frame +
clipboard sink) from the spec.

---

## 1. Prerequisites

| Tool | Version | Notes |
|------|---------|-------|
| JDK | 17+ | required by Android Gradle Plugin 8.x (the `:core` tests also run on 17/21) |
| Android SDK | platform **34**, build-tools 34.x | via Android Studio or `cmdline-tools` |
| Python | 3.8+ | only for the ELM327 emulator |
| AndrOBD | latest | the host app — [F-Droid](https://f-droid.org/packages/com.fr3ts0n.ecu.gui.androbd/) / [Play](https://play.google.com/store/apps/details?id=com.fr3ts0n.ecu.gui.androbd) / [source](https://github.com/fr3ts0n/AndrOBD) |

### Point Gradle at the Android SDK

Create `local.properties` in the repo root (do **not** commit it):

```properties
sdk.dir=/path/to/Android/Sdk
```

or export `ANDROID_HOME=/path/to/Android/Sdk`. Accept the SDK licenses once:

```bash
yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "platforms;android-34" "build-tools;34.0.0"
```

### Pin the plugin framework dependency

`aibridge/build.gradle` pulls the AndrOBD plugin framework from JitPack:

```gradle
implementation 'com.github.fr3ts0n:AndrOBD-libplugin:master-SNAPSHOT'
```

For reproducible builds, replace `master-SNAPSHOT` with a specific commit hash or
tag from [AndrOBD-libplugin](https://github.com/fr3ts0n/AndrOBD-libplugin)
(e.g. the short SHA of the commit you want). The first JitPack build of a given
ref can take a minute while JitPack compiles it.

---

## 2. Build & test

### Core logic (no Android SDK needed)

```bash
./gradlew :core:test
```

Runs all pure-JVM unit tests (collection, aggregation, diagnostics, profiles,
fuel computation, DTC catalog, table rendering, serialization).

> In a sandbox without the Android SDK you can build/test `:core` in isolation
> with the JUnit console — see the note at the end of this file.

### Plugin APK

```bash
./gradlew :aibridge:assembleDebug
```

Output: `aibridge/build/outputs/apk/debug/aibridge-debug.apk`.

---

## 3. Install

Install AndrOBD (host) and the plugin on the same device/emulator:

```bash
# AndrOBD from F-Droid/Play, or build it from source; then:
adb install -r aibridge/build/outputs/apk/debug/aibridge-debug.apk
```

In **AndrOBD → Settings → Plugins**, the **AndrOBD AIBridge** plugin should be
listed (it answers the host's `IDENTIFY` broadcast). Enable it. Open its
configuration to pick a **report profile** and **sinks** (clipboard is on by
default).

---

## 4. ELM327 emulator (M0 — data flow without a car)

The plugin needs a live OBD session to receive `DATALIST`/`DATA`. Use
[Ircama/ELM327-emulator](https://github.com/Ircama/ELM327-emulator) over TCP.

```bash
pip install ELM327-emulator
# expose a TCP port (35000 is the conventional choice)
python -m elm -n 35000
#  or simply:  elm -n 35000
```

The emulator prints a prompt and serves default PIDs. Useful prompt commands:

```text
scenario car      # switch to a richer "car" data scenario
counters          # show how many requests each PID received
help              # list commands
```

### Connect AndrOBD to the emulator

AndrOBD talks to a **network (WiFi) ELM327** as `host:port`:

- **Android emulator (AVD):** the host machine is reachable at `10.0.2.2`.
  In AndrOBD → Settings → Communication → device type **Network**, set
  `10.0.2.2:35000`.
- **Physical phone on the same Wi-Fi:** use your computer's LAN IP, e.g.
  `192.168.1.20:35000`.

Then in AndrOBD press **Connect** and start **Online data** (measurements). You
should see live values updating — that confirms the emulator ↔ AndrOBD link.

---

## 5. Verify the plugin (M1 — frame + clipboard)

With data flowing and the AIBridge plugin enabled:

1. **Watch the logs:**
   ```bash
   adb logcat | grep -i AiBridge
   ```
   On `DATALIST`/`DATA` you'll see the collector filling; on a capture you'll see
   `frame built: N signals, M notes`.

2. **Trigger a frame:** either set a **capture interval** (> 0) in the plugin
   config for periodic frames, or fire the plugin's **manual action** from
   AndrOBD's plugin list (the `ACTION` intent).

3. **Check the output:** with the clipboard sink enabled, paste anywhere to get
   the `androbd.ai_frame.v1` JSON. Enable the **file** sink to also write
   `…/Android/data/com.fr3ts0n.androbd.aibridge/files/ai/ai_frame_*.json`.

4. **Table view / export:** open **AndrOBD AI frame** (its launcher icon, or the
   plugin settings → "Table view / export"). Press **Generate** to see the
   current frame as a table, then **Copy frame** / **Export JSON** / **Export
   CSV**.

A reference of the expected JSON is in [`sample_ai_frame.json`](sample_ai_frame.json).

---

## 6. Optional: richer data

- **Fuel type** (plugin config) sets the model used to compute `FUEL_RATE` from
  MAF when the vehicle has no fuel-rate PID; `FUEL_ECONOMY` (L/100km) is derived
  from rate and speed.
- **Custom / per-make signals:** drop an OBDb-style definitions file at
  `…/Android/data/com.fr3ts0n.androbd.aibridge/files/custom/aibridge_signals.txt`
  (format and examples in [`custom-signals.example.txt`](custom-signals.example.txt)).
  The emulator's `car` scenario plus your custom PIDs let you exercise the
  injection / transmission grouping end-to-end.

---

## 7. Troubleshooting

| Symptom | Fix |
|---------|-----|
| Plugin not in AndrOBD's list | Reinstall the APK; ensure AndrOBD is recent enough to support plugins; re-open AndrOBD so it re-broadcasts `IDENTIFY`. |
| Connected but no values | Check the emulator prompt shows incoming requests (`counters`); confirm the `host:port` (use `10.0.2.2` from an AVD, LAN IP from a phone). |
| Empty `signals` in the frame | The active profile may drop flat signals (`overview`) — try `full_snapshot`, or let more data accumulate (longer window). |
| JitPack build fails | Pin `AndrOBD-libplugin` to a known-good commit; retry (first build of a ref is slow). |
| `SDK location not found` | Set `sdk.dir` in `local.properties` or `ANDROID_HOME`. |
| Gradle/AGP needs JDK 17 | Build with JDK 17+ (`java -version`). |

---

## Appendix: building `:core` without Gradle/Android SDK

Handy in minimal CI/sandboxes. Download the JUnit console once, then:

```bash
mkdir -p build-core/main build-core/test
javac -d build-core/main $(find core/src/main/java -name '*.java')
javac -cp build-core/main:junit-console.jar -d build-core/test \
      $(find core/src/test/java -name '*.java')
java -jar junit-console.jar execute \
      --class-path build-core/main:build-core/test --scan-class-path
```

(`junit-console.jar` =
`org.junit.platform:junit-platform-console-standalone`.)
