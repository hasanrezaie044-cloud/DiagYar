# ECU Research — Iranian Domestic Vehicles

## ECU families found
| ECU | Maker | Engines / vehicles | Transport notes | Confidence |
|---|---|---|---|---|
| KESENS (via Sazeh Pouyesh) | KESENS (CN) | TU5P: Tara, Rana Plus, 207, Shahin-family TU5P applications | CAN; structure reported similar to Bosch ME17-generation Chinese ECUs (claim: REPORTED, tuning sources) | DOCUMENTED (fitment) |
| Bosch ME7.4.9 | Bosch | EF7 petrol/dual-fuel: Samand EF7 (1389–94), Dena early, Rana | KWP2000/CAN depending on application | DOCUMENTED |
| Bosch ME17 (ME17.9.x generation) | Bosch | EF7 dual-fuel (from ~1395), TU5/EF7 in 206/207/405/Pars/Samand/Dena | CAN, TriCore MCU | DOCUMENTED |
| Bosch ME7.4.4 / M7.4.4 | Bosch | XU7 & TU5: Pars, 405, Samand, 206 (1389–93 XU7) | K-Line KWP; 4-wire vs 6-wire pedal HW variants | DOCUMENTED |
| Bosch MP7.3 | Bosch | Pars ELX Zantia 1800 (1383–91) | K-Line | REPORTED |
| SAGEM S2000 / S2000-10(LC), SL96 | SAGEM | XU7: Pars/405/Samand (1382–83 S2000-10) | K-Line; external fan unit on early cars | DOCUMENTED |
| Valeo S2000 / J35 | Valeo | Pars/405 variants | K-Line | REPORTED |
| Siemens (petrol & bi-fuel) | Siemens/Continental | XU7/EF7: Pars, Samand, Soren | K-Line KWP2000 | DOCUMENTED |
| Crouse EasyU2 / EasyU2.5 | Crouse (IR) | Pars, Samand EF7 newer | CAN/K-Line by variant | REPORTED |
| Sazeh Pouyesh SSAT | Sazeh Pouyesh (IR) | TU5 Pars/405, bi-fuel variants | — | REPORTED |
| AECS FC50 | AECS | Pars TU5/XU7 newer | CAN-era | REPORTED |
| EZAM SB16 | EZAM (IR) | Pars (incl. reportedly XU7P) | CAN-era | REPORTED |
| MAW (Gharb Steel) | MAW (IR) | TU3/TU5 applications | — | REPORTED |

## Diagnostic protocol reality
- Newer cars (Tara, Dena Plus, ME17/KESENS cars): ISO 15765-4 CAN 11-bit 500k for legislated OBD-II.
- Older XU7 cars (SAGEM/Siemens/ME7.4.4): ISO 9141-2 / ISO 14230-4 KWP2000 on K-Line. Many cheap ELM327 V2.1 clones are unstable or non-functional on K-Line — this is a hardware-clone limitation, not an app bug.
- Enhanced diagnostics (ABS, SRS, BCM, TCM, cluster, EPS) use manufacturer-specific KWP2000/UDS with ECU-specific CAN IDs/session/security. No verified, publicly documented address set was found for IKCO modules that would justify implementation. Status: research gap, not implemented.

## Standard OBD support
Engine ECUs above generally expose SAE J1979 Modes 01/03/04/07 and often 02/09/0A, but PID coverage varies by calibration. DiagYar therefore discovers supported PIDs at runtime (0100/0120/0140) and never displays unsupported sensors.

## Research gaps (explicit)
1. Exact KESENS ECU hardware/software IDs per Tara version (V1–V4) — not public.
2. XU7P ECU (Pars/Soren Plus) — unconfirmed.
3. Tara V3 existence/specification — not found in official sources reviewed.
4. UDS/KWP addressing & DTC tables for IKCO ABS/SRS/BCM/TCM — requires OEM/tool documentation or bench research; intentionally not guessed.
5. Mode 06 (on-board monitoring) coverage per ECU — untested.
