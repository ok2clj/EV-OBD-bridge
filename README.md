# EV OBD Bridge

Android 8+ (API 26), Kotlin / Jetpack Compose. Czech and English. Version 0.3.0-alpha01.

Experimental local EV telemetry → Bluetooth ELM327 → MQTT (TLS / optional TCP) → Home Assistant. No mandatory cloud or subscription. This is an initial implementation, not certified vehicle compatibility.

## What is implemented

- Demo runs without a Bluetooth adapter; simulated values are clearly labelled and use separate MQTT entity identifiers.
- BLE scan and GATT UART transport (Vgate/vLinker, FFF0, FFE0, Nordic UART candidates); paired Classic SPP transport.
- Four JSON profiles: Renault Zoe ZE50, ZE40, Volkswagen ID.4, Škoda Enyaq first generation. See [profile evidence](docs/PROFILES.md).
- Explicit read-only UDS 0x22 allowlist, serialized ELM requests, bounded reply parsing, range validation.
- User-started foreground service with Stop notification, bounded wake lock, no boot start and no reconnect to the car.
- Supply-voltage check via ATRV before each batch; fail closed below 12.2 V or on unknown voltage. Three consecutive invalid readings stop the session. Selectable 5/10/30/60/300-second target periods and a hard 15-minute session timeout.
- SQLite history (50,000 samples), bounded event logs (1,000), CSV export via Android file picker.
- MQTT 3.1.1 with TLS by default and optional explicitly selected plaintext TCP, system trust store and hostname verification, QoS 1, retained HA discovery and availability, LWT, non-retained state, sensor expiry of max(120 seconds, three polling periods). Broker retry does not reconnect the vehicle.
- MQTT password encrypted with Android Keystore AES-GCM; backup disabled; no VIN, GPS, analytics, raw reply or credential logging.
- Reviewed JSON import through the Android file picker; profiles cannot supply arbitrary initialization commands or executable formulas.

## Install and first test

Download the debug APK from this chat or from **Actions → Android → EV-OBD-Bridge-debug** after a successful build. Allow installation from the app used to open the APK. Open EV OBD Bridge and use **Demo → Start session** first.

For a physical test, park the car safely, keep it awake, select the exact profile, choose **Vehicle**, grant Bluetooth permissions and choose **Find BLE adapters**. vLinker MC+ may advertise as `vLinker MC-IOS`. For Classic SPP, pair in Android settings first. Select the adapter, confirm the car is awake and start. Stop before locking/leaving the car. Do not use this alpha for unattended overnight monitoring.

Read-only requests can wake or keep an ECU awake. An adapter can consume 12 V power even when the app disconnects. Software cannot guarantee vehicle sleep or battery protection; adapter voltage may be inaccurate. This version does not send tester-present, change diagnostic sessions, clear faults, write data or issue vehicle-control commands. `ATLP` is allowlisted but not sent after a failed stream; adapter sleep is left to its own firmware.

MQTT: leave TLS on and enter `ssl://broker.example.org:8883`, username and password, then Save. To use a trusted local unencrypted broker, turn MQTT encryption (TLS) off and enter `tcp://192.168.1.10:1883`; credentials then travel unencrypted. Empty broker disables publishing. The certificate must be trusted by Android and match the hostname. No automatic downgrade. Use a broker account restricted to the app's `evobd/` and HA discovery topics. A blank password field preserves the saved password unless edited; editing then clearing it removes the password. Start a new session after changing settings.

## Build and test

JDK 17, Android SDK 35 / Build Tools 35.0.0, Gradle 8.11.1 (wrapper included):

```sh
./gradlew :core:test :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest  # connected API 26+ emulator/device
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`. CI also runs a Compose demo start/stop test on API 26, 29 and 35 emulators. CI uploads reports and APKs; it does not publish releases. Debug keys differ between clean CI runners and local builds, so uninstall may be required when changing build sources (this deletes app data). Stable release signing is intentionally not configured and no private signing key is committed.

See [verification](docs/VERIFICATION.md), [architecture](docs/ARCHITECTURE.md), [profiles](docs/PROFILES.md), and [third-party notices](THIRD_PARTY.md). Source code is GPL-3.0-or-later; adapted MEB profile data is CC BY-SA 4.0. Do not strip attribution when redistributing.

New metrics, reading settings, interval semantics and compatibility evidence: [0.2 release notes](docs/RELEASE-0.2.md).

Latest transport settings, additional values and parameter audit: [0.3 release notes](docs/RELEASE-0.3.md).
