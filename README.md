# Indoor-BLE-Client

Native Kotlin Android app that scans for BLE iBeacons and streams detections to a laptop/server over UDP for indoor localization experiments.

## What it does

- Scans nearby BLE advertisements using Android's `BluetoothLeScanner` (low-latency mode).
- Filters Apple iBeacon manufacturer payloads (`0x004C`, iBeacon prefix `0x02 0x15`).
- Extracts the beacon `minor` value and the observed `rssi`.
- Sends a JSON UDP packet to `<target-ip>:8080` for each detected iBeacon:

```json
{"type":"ble","minor":1,"rssi":-63}
```

## Project structure / file guide

| Path | Purpose |
|---|---|
| `app/src/main/java/com/poc/bleudp/MainActivity.kt` | Main Android `Activity`: UI (IP input/start/status), permission request, BLE scan start, UDP send on detection. |
| `app/src/main/java/com/poc/bleudp/IBeaconParser.kt` | Pure Kotlin iBeacon parsing/JSON formatting logic (kept separate so it can be unit tested). |
| `app/src/test/java/com/poc/bleudp/IBeaconParserTest.kt` | JVM unit tests for iBeacon parsing and JSON payload formatting. |
| `app/src/main/AndroidManifest.xml` | Android manifest: BLE/location/internet permissions and launcher activity declaration. |
| `app/build.gradle` | App module Gradle config (Android SDK levels, Kotlin/Java 17, JUnit test dependency). |
| `build.gradle` | Top-level Gradle plugin versions (Android Gradle Plugin, Kotlin Android). |
| `settings.gradle` | Gradle plugin/dependency repositories and module include (`:app`). |
| `.github/workflows/build.yml` | GitHub Actions workflow to build `app-debug.apk` on push/manual dispatch. |
| `.gitignore` | Ignores local machine/IDE/build artifacts (e.g. `local.properties`, `.gradle/`, build outputs). |
| `agent.md` | Short guide for coding agents working in this repo (behavior, layout, commands). |
| `README.md` | This file. |

## Build

This is a Gradle Android project (no wrapper committed). CI uses **Gradle 8.7** and **JDK 17**.

```bash
gradle assembleDebug
```

The debug APK is produced at:

`app/build/outputs/apk/debug/app-debug.apk`

## Test

Unit tests cover the iBeacon parsing/JSON formatting logic:

```bash
gradle test
```

(Or run the module task: `gradle :app:testDebugUnitTest`)

## Notes

- `local.properties` is machine-specific (Android SDK path) and should not be committed.
- On Android 12+ the app requests `BLUETOOTH_SCAN`; on older versions it uses location permission for BLE scanning.
- The UDP target port is currently fixed to `8080` in `MainActivity.kt`.
