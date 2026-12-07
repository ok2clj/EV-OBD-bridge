# Profile evidence and limitations

Initial evidence checked 2026-11-28; latest extensions and sources checked 2026-12-07. The table below describes the initial 0.1 subset; see [0.3 additions and audit](RELEASE-0.3.md) for currently selectable metrics and current Enyaq evidence. "Source checked" means a request, address and formula were located in a pinned public source. It does not mean this project was tested on a car.

| Profile | Initial metrics | Source | Hardware status |
|---|---|---|---|
| Zoe ZE50 | USOC `229002` /100; HV voltage `229005` /10 | CanZE ZOE_Ph2/LBC_Fields.csv and _Ecus.csv | Not tested |
| Zoe ZE40 | BMS SOC `222002` ×0.02; SOH `223206` ×1 | CanZE ZOE/EVC_Fields.csv and _Ecus.csv | Not tested; model/firmware coverage uncertain |
| ID.4 | estimated display SOC `22028C` ×20.4/46 −6.4; HV voltage `221E3B` /4 | OBDb Volkswagen-ID.4, signalsets/v3/default.json, 2021 fixtures | Not tested; SOC estimate is not the exact dashboard value |
| Enyaq gen 1 | same two MEB metrics as ID.4 | Explicit adaptation from licensed ID.4 data | Hypothesis only; no Enyaq fixture found |

CanZE revision: `e9554a6081187b034ff79d032e2eaeb94c1206b1`, GPL-3.0-or-later. ZE50 response `18DAF1DB`, request `18DADBF1` (CAN 29-bit, 500 kbit/s). ZE40 EVC response `7EC`, request `7E4` (CAN 11-bit, 500 kbit/s). Data offsets are measured from the byte AFTER the UDS positive-response service and DID: e.g. `62 90 02 1A 5E` → `0x1A5E /100 = 67.50%`.

OBDb ID.4 revision: `f0f88ef0eb37c3221acae9f6ae2273bb0281f623`, CC BY-SA 4.0. Request header `17FC007B`, response `17FE007B`, CAN 29-bit 500 kbit/s. We expand OBDb's `pri=17`, `hdr=FC00`, `tst=7B`. 2021 fixture `17FE007B0462028CAE` yields approximately 70.76522%. ELM CAF1/H0 removes the CAN header and single-frame length before our decoder. Test includes this normalized payload. Enyaq repository `a620a2e4e8663c207ece15aa7559aae5e0e759a1` has no commands; it is not evidence of Enyaq compatibility.

Transport assumptions requiring hardware validation: ELM ISO-TP CAF1 output normalization, 29-bit ATCP/ATSH addressing, receive filter, adapter clone command support, actual BLE GATT mapping and notification/write behavior. This alpha accepts only complete compact replies. It deliberately rejects raw CAN and indexed multiline dumps. Large multi-frame replies, arbitrary bitfields, instantaneous battery power, charging-state detection and complete cell arrays remain unsupported. Version 0.3 adds selected battery-current readings; version 0.2 added signed decoding, selected temperature signals, min/max cell voltage and charging-power limits.

## JSON schema version 1

Use a bundled JSON as the template. Required: schemaVersion, stable id/name, protocol (`6` or `7`), status (`experimental`), sources with URL/revision/license, and 1–32 uniquely named metrics. Each metric defines a fixed UDS `22xxxx` request, explicit request/response CAN headers, payload byte offset/length (1–4 bytes), big-endian scaling (unsigned by default; optional `signed: true` for two’s complement) `raw × scale + add`, finite min/max, unit, HA class and demo value. Optional `nameCs` supplies a Czech label. No executable expressions or custom AT initialization. Imported profiles remain experimental and need code/source review and physical validation. Unknown fields such as notes are informational.

Only the two source licenses currently reviewed are allowed by the importer. Add code support after reviewing another license rather than relabelling someone else's data. IDs, file sizes, request shape, addressing, offsets and numerical bounds are checked before use. Bundled profiles can be overridden by the same id through the local importer; the UI's manual awake confirmation still applies. Use a new id to preserve existing HA entity meaning.

For new selectable metrics, signed decoding, configurable periods and Android 8 support see [0.2 notes](RELEASE-0.2.md).

Version 0.3 refreshes ID.4/Enyaq sources, adds explicitly selected measurements and documents the full structural inventory: [0.3 notes](RELEASE-0.3.md).
