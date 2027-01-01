# Agent Guide (Indoor-BLE-Client)

This file is a quick guide for coding agents working in this repository.

## Project summary
- Android app (Kotlin) that scans for nearby BLE iBeacons and sends detected readings to a laptop/server over UDP as JSON.
- Single-module Gradle project (`:app`).
- Main package: `com.poc.bleudp`.

## Key behavior
- UI: simple `Activity` with an IP input, a start button, and a status/log text view.
- BLE: uses `BluetoothLeScanner` with low-latency scan settings.
- iBeacon detection: parses Apple manufacturer data (`0x004C`) and checks iBeacon prefix `0x02 0x15`.
- Output: sends `{"type":"ble","minor":<minor>,"rssi":<rssi>}` as a UDP packet to `<ip>:8080`.

## Repo layout / file responsibilities
- `app/src/main/java/com/poc/bleudp/MainActivity.kt` - Android UI + BLE scan lifecycle + UDP send.
- `app/src/main/java/com/poc/bleudp/IBeaconParser.kt` - Pure parsing/formatting logic for iBeacon payloads (unit-testable).
- `app/src/test/java/com/poc/bleudp/IBeaconParserTest.kt` - JVM unit tests for parser/JSON formatting.
- `app/src/main/AndroidManifest.xml` - App manifest, permissions, launcher activity.
- `app/build.gradle` - Android app module config and dependencies.
- `build.gradle` - Top-level Gradle plugin versions.
- `settings.gradle` - Gradle repositories and included modules.
- `.github/workflows/build.yml` - CI workflow that builds the debug APK on GitHub Actions.
- `README.md` - Human-facing project overview and file map.
- `.gitignore` - Ignores local/IDE/Gradle build artifacts (including `local.properties`).

## Build / test
- Build debug APK: `gradle assembleDebug` (CI uses Gradle 8.7 + JDK 17).
- Run unit tests: `gradle test` (or `gradle :app:testDebugUnitTest`).

## Notes for changes
- Keep BLE parsing logic in `IBeaconParser.kt` so it stays unit-testable without Android framework dependencies.
- Do not commit `local.properties` (machine-specific SDK path).
- When changing scan payload format, update both `IBeaconParser.toJson()` and the tests.
