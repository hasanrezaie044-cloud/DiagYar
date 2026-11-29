# Architecture

- **Stack**: Kotlin, Jetpack Compose (Material 3), MVVM, Coroutines/Flow, Room, DataStore. Manual wiring (no DI framework) to keep the build reproducible; repositories are constructor-injected into `DiagViewModel`.
- **Layers**:
  - `core/` — SAE J1979 PID definitions & formulas, ELM response parser, DTC decoder + curated Persian DTC knowledge base. Pure Kotlin, unit-tested.
  - `elm/` — `ElmTransport` abstraction (Bluetooth RFCOMM impl + labelled Demo impl), `Elm327Engine` (serialized command queue via Mutex, 5-stage connection state, PID discovery, adapter self-test). A future USB/BLE/Wi-Fi or ISO-TP adapter implements `ElmTransport` (or a sibling interface) without touching UI or OBD logic.
  - `vehicle/` — structured vehicle/ECU profile database (`VehicleProfile`) + `assets/vehicles.json` mirror (schemaVersion 1). Vehicle-specific logic is data, not hardcoded branches. Every profile carries sources + confidence.
  - `data/` — Room (sessions, recordings), DataStore (settings: theme, demo flag, vehicle, poll interval). Local-only; no network code exists in the app.
  - `report/` — PDF export via Android `PdfDocument` into app-private storage.
  - `ui/` — Compose screens: Home, Vehicle selection (manufacturer→model→engine→trim cascade), Connect, Adapter Test, DTC scan + detail, Live dashboard (selectable PID gauges + Canvas charts + recording), Enhanced diagnostics (honest per-module status), Health report (no invented health %), History, Settings.
- **Policies enforced in code**: demo data is always labelled; unsupported PIDs/DTC explanations are never invented (generic fallback explicitly says so); clear-DTC requires confirmation; enhanced modules display NOT_IMPLEMENTED until verified.
- **minSdk 26 / targetSdk 34** — covers the overwhelming majority of active Iranian Android devices while allowing Android 12+ Bluetooth permission model (BLUETOOTH_CONNECT/SCAN, `neverForLocation`).
