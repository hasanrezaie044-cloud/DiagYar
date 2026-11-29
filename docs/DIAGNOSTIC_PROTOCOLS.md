# Diagnostic Protocols

| Protocol | Where | Status in DiagYar |
|---|---|---|
| ELM327 AT command set (ATZ/ATI/ATE0/ATL0/ATS0/ATH0/ATSP0/ATDP/ATDPN) | All ELM327 adapters | Implemented; per-command support probed (clones may fail individual commands) |
| SAE J1979 Mode 01 (live PIDs) | Engine ECU | Implemented with runtime PID discovery |
| Mode 02 Freeze Frame | Engine ECU | Implemented (best effort) |
| Mode 03 / 07 / 0A (stored/pending/permanent DTCs) | Engine ECU | Implemented |
| Mode 04 (clear DTCs) | Engine ECU | Implemented, explicit user confirmation, with warning |
| Mode 09 (VIN etc.) | Engine ECU | VIN implemented; other IIDs best effort |
| Mode 06 (on-board monitoring) | Engine ECU | Not yet implemented (data interpretation is ECU-specific; research gap) |
| ISO 15765-4 CAN (11/29-bit, 250/500k) | Newer IKCO (Tara, Dena Plus, ME17/KESENS) | Via ELM327 ATSP0 auto-detection |
| ISO 9141-2 / ISO 14230-4 KWP2000 (K-Line) | Older XU7 cars (SAGEM/Siemens/Bosch ME7.4.4) | Via ELM327; clone-adapter stability caveat documented |
| SAE J1850 PWM/VPW | Not used by IKCO domestic cars | Not targeted (ELM may still report it) |
| KWP2000 enhanced / UDS (ISO 14229) manufacturer diagnostics | ABS/SRS/BCM/TCM/Cluster/EPS | NOT implemented — addressing/services unverified; read-only-only policy for any future work |
| ISO-TP multi-frame | CAN diagnostics | Handled by ELM327 internally for standard OBD; raw ISO-TP not exposed |

Connection state machine: BT disconnected → BT connected → ELM responding → ECU detected (0100 answered) → session ready (PID discovery done). A Bluetooth link alone is never shown as a vehicle connection.
