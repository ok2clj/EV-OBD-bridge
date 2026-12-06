# 0.2.0-alpha01 — selectable telemetry and Android 8

Changes 2026-12-06:
- Per-vehicle Reading settings menu: select at least one metric; choices are saved locally. Unselected metrics are not requested or published. Default selection remains the original SOC/voltage/SOH subset.
- Target batch periods 5, 10, 30, 60 or 300 seconds, start-to-start. If reads take longer, wait 500 ms before the next batch; no catch-up burst. Physical query spacing remains 500 ms. Demo uses the selected period too.
- MQTT discovery contains selected metrics; old unselected configurations are removed on connection. Expiry is max(120 s, 3 × selected period). This change should be checked against a live HA instance.
- Android minimum API 26 (8.0), target remains 35. API 26–28 use the two-argument startForeground call; API 29+ retain the service type. CI tests API 26, 29 and 35. BLE on Android 8–11 needs location permission and potentially enabled location services.
- Hard 15-minute coroutine timeout prevents the larger selection extending the polling session. No automatic wake/reconnect is added.

## Added metrics

All mappings are source-checked, NOT vehicle-tested. Source revisions/licenses remain those in docs/PROFILES.md and THIRD_PARTY.md. No proprietary or unlicensed tables were added.

| Car | Additional selectable metrics | Pinned evidence |
|---|---|---|
| Zoe ZE50 | SOH, min/max cell voltage, ECU supply voltage, average/min/max battery temperature, maximum permitted charge power | CanZE ZOE_Ph2/LBC_Fields.csv: 229003, 229009, 229007, 229011, 229012–229014, 229018 |
| Zoe ZE40 | Battery rack temperature | CanZE ZOE/EVC_Fields.csv: 222001 |
| ID.4 | Min/max battery temperature; separate ECU SOC without the display-estimation formula | OBDb ID.4: 221E0F, 221E0E, 223DEF (ECU 17FC0076) |
| Enyaq gen1 | Min/max battery temperature | Unverified adaptation of ID.4 mapping; NOT confirmed Enyaq support |

CanZE applies its raw offset BEFORE scaling, whereas this JSON applies `raw × scale + add`. Temperatures 229012–14 use `(raw−640)/16 = raw/16−40`; ZE40 temperature uses `raw−40`. Signed two's-complement decoding was added for MEB temperatures and ECU SOC.

Maximum permitted charging power is a limit, NOT actual charging power. Individual cell arrays, actual battery current/power, charging-state detection and odometer/range remain pending; these need further decoding and model-specific verification. Large multi-frame replies are still rejected.

The initial version's broader sleep/hardware limitations still apply. Selecting a faster period can keep a vehicle awake. Use this alpha only during a manually supervised session.

Validation: local Gradle execution is blocked by the current environment's refusal to bind its required local socket; GitHub Actions is used for build/lint/unit and emulator validation. Results will be recorded after the run.

## Confirmed verification

GitHub Actions run https://github.com/ok2clj/EV-OBD-bridge/actions/runs/47649614979 , executable source commit `8f053e962037a9912e09988c7e62348a0a88895f`:
- APK and test APK assembled successfully; Android Lint passed.
- 13 JVM unit tests passed (10 existing + 3 selection/timing/signed-decoding tests).
- API 26 / Android 8.0: 2 UI tests passed.
- API 29 / Android 10: 2 UI tests passed.
- API 35 / Android 15: 2 UI tests passed.
- UI tests check demo start/measurement/stop and opening the reading menu with a 300-second option. These tests use no vehicle or live broker; BLE/SPP and physical screen-off behavior remain unverified.

APK ZIP artifact: https://github.com/ok2clj/EV-OBD-bridge/actions/runs/47649614979/artifacts/15987598035 . The ZIP contains app-debug.apk with minimum API 26, version 0.2.0-alpha01 (versionCode 2).

GitHub sign-in is required for this private repository. Debug signing keys can differ from previous builds. If an update is rejected due to a signature mismatch, export your measurements before uninstalling the old app; uninstalling deletes measurements and settings. Stable release signing remains pending.
