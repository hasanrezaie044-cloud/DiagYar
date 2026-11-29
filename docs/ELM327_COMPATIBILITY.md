# ELM327 Compatibility Notes

- Target adapter: ELM327 Mini V2.1 Bluetooth (SPP/RFCOMM, UUID 00001101-0000-1000-8000-00805F9B34FB). Channel-1 fallback socket is attempted for stubborn clones.
- Genuine ELM327 chips are rare; most "V2.1" minis are clones with partial AT-command support (commonly broken: ATAL, some flow-control and K-Line timings). DiagYar's Adapter Test probes ATZ/ATI/ATE0/ATL0/ATS0/ATH0/ATSP0/ATDP individually and reports unsupported commands instead of assuming.
- K-Line vehicles (older Pars/Samand/405 with SAGEM/Siemens/ME7.4.4) are the highest-risk combination with V2.1 clones: expect NO DATA / UNABLE TO CONNECT on some clones even when the car is healthy. A V1.5-class (PIC18F25K80) adapter is generally more reliable on K-Line — stated as community-reported (REPORTED), not hardware-verified by this project yet.
- All commands are serialized (mutex) — ELM327 is half-duplex; concurrent requests corrupt responses.
- Every request has a timeout; partial responses without the `>` prompt are treated as failures, never as data.
- Response-time and stability metrics in the Adapter Test come from 5 repeated PID 010C requests.
