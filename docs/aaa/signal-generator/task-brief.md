# Signal Generator — AAA task brief

Date: 2026-08-21
Preset: `maximum_rigor`
Prompt kit: 36/36 files, tree SHA-256 `8D07152453B1459BF34D7AE7C95864E9C2E1CDA74FBFE2C48EDA17A84B5E4220`

## Outcome

The Ao Vivo signal generator must emit real 48 kHz mono PCM for pink noise, white noise,
sine, logarithmic sweep, impulse and polarity, while the visible controls and status remain
identical to the audible configuration. It must fail safely on lifecycle, focus or route loss.

## Acceptance requirements

- SG-001: all six signal types render bounded, non-placeholder PCM at 48 kHz.
- SG-002: dBFS maps to linear gain; live gain changes do not reset waveform phase.
- SG-003: frequency, duration, repeat, interval and polarity controls match playback.
- SG-004: Idle, Starting, Running and Failed are truthful and actionable.
- SG-005: leaving/backgrounding/focus loss immediately mutes and releases playback.
- SG-006: the initial output is known and preferred; removal/rerouting fails closed.
- SG-007: rapid start/stop/update commands obey the latest user intent.
- SG-008: portrait, landscape, font scaling and accessibility semantics remain usable.
- SG-009: exact installed APK and real device execution are evidenced.
