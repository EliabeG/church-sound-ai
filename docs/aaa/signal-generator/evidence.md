# Signal Generator — evidence

## Build and tests

- `:app:testDebugUnitTest`: PASS.
- `:app:lintDebug`: PASS (0 errors).
- `:app:assembleDebug`: PASS.
- `:app:compileDebugAndroidTestKotlin`: PASS.
- `:app:assembleRelease`: PASS.
- Signal-generator numerical suite: 11/11 tests, 0 skipped/failures/errors.
- Debug APK SHA-256: `fcc4816873ec711ecf1e15d03d5f05811ce46cb55705b2d626d0c23c6df1fb4a`.
- Unsigned release APK SHA-256: `ec7c12fba55fcb6193d3d04496cbd498a882c643fcd93dad109c40515925ac92`.
- Installed base APK SHA-256 on Xiaomi M2007J20CG: identical.

## Device proof

- ADB serial: `192.168.0.100:38621`.
- Screenshot: `artifacts/signal-generator-final-running.png`.
- Semantics: `artifacts/signal-generator-final-running.xml`.
- Running UI visibly reported pink noise, target `-57 dBFS`, route `M2007J20CG`, media `7%`
  and elapsed time on the same unclipped landscape status line.
- `dumpsys audio` reported the exact installed app's `AudioTrack` (`piid:1055`) as
  `state:started`, routed to device 3, with `GAIN_TRANSIENT_EXCLUSIVE` focus and
  `PAUSES_ON_DUCKABLE_LOSS`.
- Background test at safe level: focus request at `15:57:07.891`, abandon at `15:57:09.037`,
  and `active_after_home=False`.
- Unit tests quantitatively cover all six waveform families, frequency, spectrum, exact sweep
  duration, phase continuity, gain, route classification and every focus-loss code.

## Independent reviews

- Requirements/UX: PASS SG-001..008, fully satisfied for device gate.
- Architecture: PASS SG-001..008, no static blocker.
- Adversarial critic: PASS SG-001..008, no BLOCKER/CRITICAL/HIGH residual.
