# Verification record

Initial implementation 2026-11-28. This file is updated with actual build/test results before delivery.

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
