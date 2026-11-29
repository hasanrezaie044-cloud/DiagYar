# DiagYar | دیاگ‌یار

Professional Persian (RTL) Android diagnostic platform focused on Iranian domestic vehicles (IKCO Tara, Dena, Samand, Soren, Peugeot Pars), built around real Bluetooth ELM327 communication — not a generic OBD skin.

## What actually works (v1.0.0)
- Bluetooth Classic SPP connection to ELM327 (Mini V2.1 target), Android 12+ permissions, serialized AT/OBD commands, timeout & malformed-response handling, 5-stage connection state (BT ≠ ECU).
- ELM327 initialization + compatibility tester (identity, AT-command support, protocol, response time, stability, clone warnings).
- Standard OBD-II: PID discovery, live data with SAE J1979 formulas, DTC Modes 03/07/0A, Mode 04 clear (with confirmation), freeze frame, VIN.
- Curated Persian DTC explanations (causes explicitly labelled as *possible*, never as confirmed diagnosis); unknown codes get an honest generic entry.
- Researched vehicle/ECU profile database (KESENS/TU5P Tara, Bosch ME7.4.9/ME17 EF7, SAGEM/Siemens/Bosch XU7 cars, …) with per-profile sources and confidence levels (VERIFIED/DOCUMENTED/REPORTED/UNKNOWN).
- Live dashboard with selectable gauges, charts and recording; scan history (Room); PDF health report (no invented health scores); labelled demo mode.
- 100% local: no account, no server, no Firebase, no analytics, no ads.

## What is intentionally NOT claimed
ABS, airbag (SRS), BCM, transmission, cluster and EPS diagnostics are manufacturer-specific and **not implemented** — ELM327 standard access does not cover them, and no verified addressing was found. The app says so in the UI. No flashing, key programming, security access, coding, adaptations or actuator tests exist in this version.

## Build
Requires JDK 17 + Android SDK 34.
```bash
# If the Gradle wrapper scripts are not present yet, generate them once:
gradle wrapper --gradle-version 8.7   # or use a local Gradle 8.7 directly
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug     # app/build/outputs/apk/debug/
./gradlew :app:assembleRelease   # unsigned unless you add your own signing config
```
GitHub Actions (`.github/workflows/build.yml`) runs unit tests and builds debug + release APKs as downloadable artifacts on every push. Release signing: add your own `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` secrets and a `signingConfigs` block — never commit keystores.

## Docs
- [Vehicle compatibility research](docs/VEHICLE_COMPATIBILITY.md)
- [ECU research](docs/ECU_RESEARCH.md)
- [Diagnostic protocols](docs/DIAGNOSTIC_PROTOCOLS.md)
- [ELM327 compatibility](docs/ELM327_COMPATIBILITY.md)
- [Hardware test plan (all outstanding)](docs/HARDWARE_TEST_PLAN.md)
- [Architecture](docs/ARCHITECTURE.md)

## Status honesty
No profile is labelled VERIFIED: physical vehicle testing has not been performed yet. See the hardware test plan for what remains before any "fully supported" claim.
