# Verification record

For the latest 0.3.0-alpha01 build, optional MQTT TLS and parameter audit, see [0.3 release and verification](RELEASE-0.3.md). Earlier Android 8 support and reading settings are described in [0.2 notes](RELEASE-0.2.md). The record below describes the initial 0.1 build.

Initial implementation 2026-11-28.

## Confirmed local results

- JDK 17, Gradle 8.11.1 (distribution SHA-256 checked against the official checksum), Android SDK 35 and Build Tools 35.0.0 installed in this chat workspace.
- `:core:test`: **10 passed, 0 failed, 0 skipped**.
- `:app:lintDebug`: **0 errors, 15 warnings** in the generated report. Warnings include newer dependency versions, unused resources, KTX suggestions and API-specific manifest/backup hints. Dependencies are deliberately pinned; a full production dependency/security audit is pending.
- `:app:assembleDebug` and `:app:assembleDebugAndroidTest`: **BUILD SUCCESSFUL**.
- APK metadata confirms package `cz.ok2clj.evobdbridge`, version `0.1.0-alpha01`, minimum API 29 (Android 10), target API 35.
- `apksigner verify --verbose`: signature verified, APK Signature Scheme v2, debug certificate. This is an installable test build, not a production release.
- APK checked to contain all four profiles and Paho/CanZE/OBDb notices.
- Delivered local APK SHA-256: `50fb1bcfd3cd75d0df749450bc464e6be36d8ce9734c8d70ae6f30a6454fbca3` (24,873,650 bytes).
- Code/resource build snapshot: `c0e70ec79fdca3c411e25baf521f65e03b98abfb`. Later documentation/ignore-only commits do not change the APK. The final Apache-license asset update changes only `assets/notices/Apache-2.0.txt` and `assets/notices/THIRD_PARTY.md`; all DEX files and the binary Android manifest match the preceding tested code/resource snapshot `966a4477f10156c6153bcc6368cefac2675cc904`.

## GitHub Actions

Automated build and report/APK upload succeeded for the application code at `b171558621961f5d6b8fffb0fcd13fbaeb6072d5`: https://github.com/ok2clj/EV-OBD-bridge/actions/runs/46197092622 . The final code/resource snapshot also passed an independent build and API 29 emulator test: https://github.com/ok2clj/EV-OBD-bridge/actions/runs/46197338515 . Both jobs completed successfully. API 29 demo instrumentation **passed** at `b171558621961f5d6b8fffb0fcd13fbaeb6072d5`: 1 test started, 1 finished, BUILD SUCCESSFUL. It started the foreground demo, observed measurements and stopped the service without a Bluetooth adapter. The final license-asset snapshot `c0e70ec79fdca3c411e25baf521f65e03b98abfb` also passed the build, checks/APK artifact upload and API 29 demo emulator step: https://github.com/ok2clj/EV-OBD-bridge/actions/runs/46197590179 . Both build and emulator reports are available as artifacts. No physical Bluetooth adapter or live MQTT broker was involved in this demo test.

The first development runs exposed obsolete SDK setup defaults and a Kotlin receiver-name collision in MQTT credentials; both were fixed. Failed intermediate runs are retained as development history.

## Test scope

JVM checks cover all four bundled profiles, command injection/write/reset/tester-present rejection, source/range constraints, ZE50/ZE40 scaling, one licensed OBDb ID.4 fixture, malformed/negative/ambiguous replies, fail-closed voltage handling, missing-response counter and HA entity separation/expiry. Android Compose instrumentation covers demo start, receipt of simulated measurements and stop without Bluetooth.

## Not yet verified on real hardware

- Every vehicle PID and ECU address on a physical car, all firmware/pack variants and particularly Enyaq adaptation.
- vLinker MC+ BLE service/characteristic layout, notification reliability, reconnect behavior and adapter voltage accuracy.
- Other BLE adapters, clone ELM327 compatibility and Classic SPP sockets.
- Screen-off operation and OEM battery management on a physical Android 10+ phone.
- Vehicle/adapter sleep behavior and 12 V drain. No claim of unattended battery protection.
- End-to-end MQTT TLS with an actual broker and automatic entities in a running Home Assistant instance, certificate failures and broker ACLs.

## Deliberately unfinished

Stable release signing / distribution, automatic all-day charging detection, exact charging state/power, signed/multi-frame decoders, graphs, profile online updates, custom BLE UUID input, private CA/mTLS, HA birth subscription and migration/removal of retained discovery entities. Existing entities can be deleted through the broker by clearing their retained config topics; app UI does not delete them. Demo values are fixed simulation fixtures, not a vehicle simulator.
