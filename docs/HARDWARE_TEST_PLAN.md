# Hardware Test Plan — ALL ITEMS OUTSTANDING

No physical vehicle or adapter testing was performed in this development phase (no Android device/vehicle available in the build environment). Nothing in this project may be labelled VERIFIED until these pass on real hardware.

## Per-family checklist (repeat for Tara, Dena, Samand, Pars, Soren)
- [ ] Pair ELM327 Mini V2.1, connect RFCOMM, complete 5-stage state machine
- [ ] Adapter Test: record identity, unsupported AT commands, avg response, stability
- [ ] PID discovery vs. actual ECU; list PIDs that return NO DATA
- [ ] Validate RPM (vs. cluster), coolant temp (vs. cluster after warm-up), speed (vs. GPS/cluster), voltage (vs. multimeter)
- [ ] Induce/record a real DTC (e.g. unplug MAF with engine off, key on) — read Mode 03/07, freeze frame, then clear with Mode 04 and confirm
- [ ] K-Line cars (older Pars/Samand): test at least two adapter clones; log K-Line failures
- [ ] Tara/Dena AT: confirm TCM/ABS/SRS correctly shown as not accessible (no false claims)
- [ ] Disconnect adapter mid-poll: app must surface disconnection, not freeze or show stale data as live
- [ ] Android 12/13/14 permission flow (BLUETOOTH_CONNECT/SCAN)
- [ ] RTL/Persian UI review on a real device; VIN/DTC LTR alignment

## Adapter matrix to test
- [ ] ELM327 Mini V2.1 clone (primary target)
- [ ] V1.5 PIC-based adapter (K-Line comparison)
- [ ] Vehicle list: Tara V1/V2/V4, Dena/Dena Plus (ME7.4.9 & ME17 cars), Samand XU7 (SAGEM & Bosch cars) & EF7, Pars XU7/TU5/XU7P, Soren/Soren Plus

## Exit criteria for "VERIFIED" label (per profile)
All checklist items pass on at least one real car of that exact trim/ECU, with logs saved; only then may confidence be raised in VehicleDatabase and VEHICLE_COMPATIBILITY.md.
