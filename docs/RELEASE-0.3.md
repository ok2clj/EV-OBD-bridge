# 0.3.0-alpha01 — optional MQTT TLS and parameter audit

## MQTT

TLS remains the default. The `MQTT encryption (TLS)` switch can explicitly enable plaintext TCP. TLS URI: `ssl://hostname:8883`; plaintext URI: `tcp://hostname-or-ip:1883`. Switching transport changes a standard port to the corresponding standard port; custom ports are preserved. Save MQTT settings and start a new session.

Plaintext sends credentials and measurements without transport encryption. Use it only on a trusted network. Credentials stored on the phone still use Android Keystore AES-GCM. TLS certificate/hostname validation is unchanged; there is no automatic downgrade or trust-all mode. Android cleartext traffic is allowed for this user-selected transport; the app validates that the broker URI matches the explicit switch. HTTP/WebSocket URIs, embedded credentials, paths, query strings and fragments are rejected.

## Additional selectable values

| Profile | Total metrics | New in this version |
|---|---:|---|
| Zoe ZE50 | 17 | BMS SOC, battery current, regeneration/discharge power limits, sum of cell voltages, reported min/max-voltage cell indices |
| Zoe ZE40 | 14 | Speed, HV and 12 V voltage, odometer, DC-DC current, charger current, discharge/charge power limits, available energy, heating-water temperature, motor RPM |
| ID.4 | 14 | Alternative DC battery current, charge/discharge current limits, min/max cell SOC and cell voltage, battery coolant inlet/outlet temperatures |
| Enyaq gen1 | 14 | The same additional MEB values plus direct ECU SOC, now checked against its own community definitions |

New values are opt-in. The default polling subset remains as before this update, including on ZE40 where HV voltage was newly added. `defaultMetricIds` is optional in schema 1 and validated against the profile's metrics. Existing imported profiles remain compatible.

Current signs are source conventions and are NOT used to infer charging state. Power/current limits are NOT actual instantaneous charging power/current. Available discharge energy is an estimated stored-energy reading, not cumulative consumption. Odometer is reported as a total-increasing distance sensor; stored energy as `energy_storage`. Cell indices are the source's reported numbers; index-base/model coverage is not established.

Duplicate requests for multiple decoded values (e.g. inlet/outlet temperature) share one reply per batch. Poll spacing, chosen periods, manual awake confirmation, low-voltage guard, no vehicle reconnect, read-only 0x22 allowlist and hard 15-minute timeout remain in force.

## What was audited

The structural inventory scans every Fields CSV record in CanZE ZOE and ZOE_Ph2, and every signal in current OBDb ID.4 and Enyaq default signalsets. It classifies 49,863 definition records/signals. This is NOT 49,863 usable parameters on a car and NOT a claim that every candidate's calibration was manually verified. Some records are templates, duplicates, capability bitmaps, non-read commands or passive signals. A complete manufacturer-only parameter catalogue is not publicly established.

See `parameter-audit-0.3-summary.json` and the generated `outputs/parameter-audit-0.3.zip` (CSV inventory). Reproduce with `python3 scripts/audit_parameters.py`, using the licensed source snapshots in work/research and work/research-current. The source snapshots themselves are not bundled in the source ZIP. The selected 59 mappings have independent source-formula/layout evidence in `core/src/test/resources/parameter-evidence-0.3.json` and a JVM test checks every shipped metric against it.

Pinned source review on 2026-12-07:
- CanZE `e9554a6081187b034ff79d032e2eaeb94c1206b1` (current repository head unchanged), GPL-3.0-or-later.
- OBDb Volkswagen-ID.4 `4b3561e069463fb3f98ad15dbbf14678caf5ddbe`, CC BY-SA 4.0.
- OBDb Skoda-Enyaq `62294bb80cfe6c2bcac7eddc8096fdb0ac733824`, CC BY-SA 4.0. Unlike the old empty snapshot, this revision has its own signal definitions. Physical vehicle and firmware coverage remain unverified.

Deferred: complete per-cell arrays (pack-count dependent and polling-heavy), bitfield/enum charging-state interpretation, large multi-frame replies, string/identity/configuration/location signals, executable formulas and unlicensed sources. In particular ZE40 EVC 223204 has a suspicious width/offset combination in the source and is not included as whole-battery current. The selected charger-current signal is labelled separately. No writes, fault clearing, tester-present or actuator commands were added.

## Verification

Build, unit, UI and loopback MQTT checks are recorded here after CI completes. The loopback fixture checks the real Paho client sends a plaintext MQTT CONNECT with dummy credentials, receives CONNACK/PUBACK and publishes state; it is not an end-to-end Home Assistant or vehicle test.
