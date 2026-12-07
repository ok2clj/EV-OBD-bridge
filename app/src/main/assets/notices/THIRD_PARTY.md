# Sources, attribution and licensing

Checked 2026-11-28. This is an engineering provenance audit, not a legal opinion.

## Included adaptations

- **CanZE**, Copyright (C) 2015 The CanZE Team, https://github.com/fesch/CanZE/tree/e9554a6081187b034ff79d032e2eaeb94c1206b1 . License statement in LICENSE.md and gpl.txt: GPL version 3 or later. Zoe profile request IDs, ECU addresses and linear scales were selected and converted to this project's JSON format; original app code/assets/icons were not copied. License and notice included under `LICENSE` and `licenses/CanZE-NOTICE.txt`.
- **OBDb contributors**, Volkswagen-ID.4, https://github.com/OBDb/Volkswagen-ID.4/tree/f0f88ef0eb37c3221acae9f6ae2273bb0281f623 . CC BY-SA 4.0, full license in `licenses/OBDb-CC-BY-SA-4.0.txt`, https://creativecommons.org/licenses/by-sa/4.0/ . Adapted two diagnostic signals, expanded addressing and changed JSON layout; ID.4 mapping also used as an unverified Enyaq hypothesis. One normalized SOC fixture is included in tests. Both MEB profile JSON files and that fixture remain CC BY-SA 4.0. No endorsement by OBDb is implied.

OBDb's repository includes a request to contact support@clutch.engineering and join https://discord.gg/AdJNJqF5vC before launching a product using its data. The user is informed here; no message was sent on their behalf. Before a product launch, review that notice with the maintainer. The explicit data license remains CC BY-SA 4.0.

## Reviewed, not copied

- EVNotify at `643c537ceb153fda3bf75a3d8d1e13786b6b10e1`: LICENSE.MD says CC BY-NC 4.0 with additional non-commercial rules. No code or profile data copied; avoided non-commercial licensing constraints.
- spot2000/Volkswagen-MEB-EV-CAN-parameters at `ce7a65e51d778ada83e28bf2d97e07a2cd6491ec`: no LICENSE file in the repository root; README describes author's IP. No table data copied. Public visibility alone is not a reuse license.
- OBDb/Skoda-Enyaq at `a620a2e4e8663c207ece15aa7559aae5e0e759a1`: CC BY-SA 4.0, empty signalset; not used as validated diagnostic evidence.

## Dependencies and references

Kotlin, kotlinx.coroutines, AndroidX/Compose, Gson and Gradle: Apache-2.0 upstream components (their own notices apply). The Apache-2.0 license text is included in `licenses/Apache-2.0.txt` and in APK assets. Runtime source locations: https://github.com/JetBrains/kotlin , https://github.com/Kotlin/kotlinx.coroutines , https://android.googlesource.com/platform/frameworks/support/ , https://github.com/google/gson . Gradle and its wrapper are build tools; they are not included in the APK. Eclipse Paho Java client 1.2.5 is dual EPL-2.0 / EDL-1.0; use the EDL distribution option with GPL-3.0-or-later application code, retain upstream notices packaged with the dependency. No external binary is relicensed by this repository. A complete resolved dependency notice/SBOM is pending before production distribution.

Primary implementation references:
- https://developer.android.com/develop/connectivity/bluetooth/bt-permissions
- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://www.home-assistant.io/integrations/mqtt/#mqtt-discovery
- https://www.elmelectronics.com/wp-content/uploads/2016/07/ELM327DS.pdf
- vLinker MC+ vendor forum UUID discussion: https://forum.vgatemall.com/printthread.php?tid=9336 (access denied during audit). UART identifiers are candidates pending physical GATT discovery; they are not claimed vendor-confirmed.

## Supplemental source audit — 2026-12-07 / version 0.3

The latest OBDb Volkswagen-ID.4 revision `4b3561e069463fb3f98ad15dbbf14678caf5ddbe` and Skoda-Enyaq revision `62294bb80cfe6c2bcac7eddc8096fdb0ac733824` were read in full for structural inventory; selected additional signals were adapted and tested against source-formula evidence. Both LICENSE files were checked to state CC BY-SA 4.0. Credit: OBDb contributors; source https://github.com/OBDb/Volkswagen-ID.4 and https://github.com/OBDb/Skoda-Enyaq . Adaptations include JSON conversion, Czech labels, selected fields, conservative plausibility ranges and Android decoding. These data/fixture adaptations remain CC BY-SA 4.0; there is no endorsement.

The Enyaq statement about an empty signalset above applies only to the initial historical snapshot; the current version uses its own non-empty licensed definitions. CanZE remains at the same pinned GPL-3.0-or-later revision. Structural inventory includes duplicate/template/unsupported records and is not vehicle validation. OBDb's request to contact its maintainer before a product launch still applies as a notice; no contact was made on the user's behalf. Full runtime notices remain in APK assets.
