# DiagYar — Vehicle Compatibility Database (Research)

Confidence labels: **VERIFIED** = reliable docs + physical test · **DOCUMENTED** = credible technical docs, not physically tested · **REPORTED** = credible technical community/parts sources, not independently verified · **UNKNOWN** = insufficient evidence. UNKNOWN is never shown in the app as supported. No profile below is VERIFIED yet — no physical vehicle testing has been performed in this phase (see HARDWARE_TEST_PLAN.md).

Sources used (research date 2026-11): ISACO parts listings (e.g. KESENS Tara ECU part 13660000), IKCO official model specifications, specialist Iranian ECU references/parts documentation for Bosch/SAGEM/Siemens/Crouse/AECS/EZAM ECUs (ecu.sisoog.com wiki ECU پژو 405/پارس, tajhizkhodrosamin.ir Bosch ME7.4.9/ME17, unitpart.ir KESENS Tara, ecu1.ir Bosch ME17 review). Forum posts were NOT treated as verified facts.

## A. IKCO Tara (TU5P / EC5, 1587cc, Euro 5)
| Version | Gearbox | ECU | Protocol (expected) | Std OBD-II | Confidence | Notes |
|---|---|---|---|---|---|---|
| V1 (1400–) | MT 5 | KESENS via Sazeh Pouyesh, p/n 13660000 | CAN 11b 500k | DOCUMENTED | DOCUMENTED | High-speed CAN network: engine ECU, immobilizer, ABS/ESC, EPS, OBD socket |
| V1 Plus | MT 6 | KESENS TU5P | CAN | REPORTED | REPORTED | Calibration differences likely |
| V2 (1400–) | AT 6 | KESENS TU5P | CAN | DOCUMENTED | DOCUMENTED | Separate TCM — not readable via standard ELM327 |
| V3 | — | Not officially documented in reviewed sources | — | UNKNOWN | UNKNOWN | Do not claim support |
| V4 (1402–) | AT 6 | KESENS TU5P (SW rev unconfirmed) | CAN | REPORTED | REPORTED | Exact HW/SW IDs not public |
Enhanced modules (ABS/ESC, SRS, BCM, EPS, TCM): UNKNOWN for ELM327 — not implemented.

## B. IKCO Dena family (EF7 1645cc / EF7-TC)
| Version | ECU | Protocol | Std OBD-II | Confidence | Notes |
|---|---|---|---|---|---|
| Dena EF7 | Bosch ME7.4.9 → ME17 by year | CAN / KWP2000 | DOCUMENTED | DOCUMENTED | Identify ECU from label before relying on profile |
| Dena Plus EF7 | Bosch ME17 (TriCore, CAN) | CAN | DOCUMENTED | DOCUMENTED | ME17 also used on TU5/EF7 in 206/207/405/Pars/Samand |
| Dena Plus Turbo MT | Bosch ME17 (turbo cal.) | CAN | REPORTED | REPORTED | Boost pressure may not be a standard PID |
| Dena Plus Turbo AT | Bosch ME17 | CAN | REPORTED | REPORTED | TCM separate |

## C. IKCO Samand family
| Version | Engine | ECU | Protocol | Confidence | Notes |
|---|---|---|---|---|---|
| LX/EL/SE (XU7) | XU7JP/L3 1761cc | SAGEM S2000-10 (1382–83, fan-unit cars), Bosch M7.4.4/ME7.4.4 (1389–93), Siemens | ISO 9141-2 / KWP2000 | DOCUMENTED | Early cars may lack full OBD-II Mode 01 despite 16-pin socket |
| EF7 petrol & dual-fuel | EF7 | Bosch ME7.4.9 (1389–94), Bosch ME17 (from ~1395, dual-fuel) | CAN / KWP | DOCUMENTED | On CNG, petrol fuel PIDs are not meaningful |

## D. Peugeot Pars family
| Version | Engine | ECU | Confidence | Notes |
|---|---|---|---|---|
| Pars XU7 | XU7 | SAGEM S2000, Bosch ME7.4.4/M7.4.4, Siemens (petrol/bi-fuel), Crouse EasyU2, Sazeh Pouyesh SSAT, AECS FC50, EZAM SB16, Bosch ME17, MAW | DOCUMENTED | Highest ECU diversity of all families; pre-~1389 cars are mostly K-Line |
| Pars TU5 (LX) | TU5JP4 | Bosch ME7.4.4, ME17, AECS FC50 | DOCUMENTED | ME7.4.4 exists in 4-wire and 6-wire pedal variants — not interchangeable |
| Pars ELX | XU7JP4/XUM, Zantia 1800 | Bosch MP7.3 (ELX Zantia, 1383–91) | REPORTED | ELX changed engine/ECU across years |
| Pars XU7P | XU7P | EZAM SB16 / AECS reported, unconfirmed | REPORTED | Exact ECU not confirmed in credible public docs |

## E. IKCO Soren family
| Version | Engine | ECU | Confidence | Notes |
|---|---|---|---|---|
| Soren / ELX | EF7 (petrol/dual-fuel), some XU7/TU5 historically | Bosch ME7.4.9 / ME17, Siemens | DOCUMENTED | Variant diversity across production runs |
| Soren Plus EF7 | EF7 | Bosch ME17 | REPORTED | |
| Soren Plus XU7P | XU7P | Not documented | UNKNOWN | Profile exists for vehicle selection only; no capability claimed |

## Global limitations
- Standard OBD-II (Modes 01/02/03/04/06/07/09/0A) applies to the **engine ECU only**, and only where the vehicle actually implements it.
- ABS/SRS/BCM/TCM/Cluster/EPS access is manufacturer-specific (KWP2000/UDS + specific addressing) and is **NOT implemented**; profiles mark it UNKNOWN.
- ECU identification from VIN (Mode 09) is attempted; if it fails, the app asks the user to confirm engine/trim and shows an uncertainty warning.
