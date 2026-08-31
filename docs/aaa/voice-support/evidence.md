# Voice Support — evidence

## Final artifact

- APK: `app/build/outputs/apk/debug/app-debug.apk`
- SHA-256 local: `28B73A396950193435B5B70B0EA1DAEB83F4D508A836F5F43A11F989A9972FF3`
- SHA-256 installed on `192.168.0.100:38621`: identical
- Installation: `Success`

## Automated verification

- `testDebugUnitTest`: 73 tests, 0 failures, 0 errors.
- `VoiceSupportEvaluatorTest`: 20 tests, 0 failures, 0 errors.
- `lintDebug`: successful.
- `assembleDebug`: successful.
- `compileDebugAndroidTestKotlin`: successful.

Negative PCM coverage includes silence, stationary sine, white noise, pink noise, correlated amplitude-modulated fan noise, a 180 Hz blade-pass fan, variable-speed blade-pass fixtures with wobble/drift/spool, load-dependent 720 Hz harmonic modulation, and a load-modulated 180/720/1800/5040 Hz mechanical source. It also covers processed capture, insufficient confidence, clipping, stale/future/non-finite data, and pre-speech-floor contamination.

## Device verification

On Xiaomi `M2007J20CG`, the final APK captured the built-in route `#17` as `UNPROCESSED`. After the room-reference phase and explicit voice-only confirmation, a natural Portuguese phrase produced:

- READY / `VOZ PROVÁVEL AO VIVO`;
- READY with 10/59 live frames and 9.6 dB margin in `artifacts/voice-v20-confirmed-baseline.png`;
- a separate semantic snapshot in `artifacts/voice-v20-confirmed-baseline.xml` with current RMS/peak, non-zero admitted frames and non-zero measured bands;
- return to `Sem voz provável (0/59 frames vocais)` in `artifacts/voice-ready-v20-final.xml` after the voice stopped, proving that the result is not frozen;
- changing RMS/peak and band shares rather than constants.

The screenshot and semantic dump were captured from the exact installed APK whose hash is listed above; neither result is a saved fallback or demonstration constant.
