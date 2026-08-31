# Voice Support — traceability

| Requirement | Implementation | Evidence |
|---|---|---|
| Real selected PCM | `RealtimeAudioAnalyzer`, `FftProcessor` | Xiaomi input `M2007J20CG #17`, `UNPROCESSED`, 48 kHz / FFT 4096 |
| Pre-speech reference and confirmation epoch | `VoiceIntelligibilityScreen` in `MainActivity.kt` | `voice-v20-confirmed-baseline.png`, `voice-v20-confirmed-baseline.xml` |
| Temporal and spectral VAD | `VoiceTemporalFeatures`, `VoiceSupportEvaluator` | `VoiceSupportEvaluatorTest` 20/20 |
| Fail closed for invalid sources | `VoiceSupportEvaluator.evaluate` states | silence, white, pink, tone, processed, clipping, stale and non-finite unit cases |
| Mechanical-noise rejection | distributed inter-frame phoneme-envelope movement plus octave-invariant pitch gate | correlated-fan, stationary/variable-speed blade-pass and single/multi-harmonic load-modulated PCM regressions |
| Honest live UI | voice status/gauge/bands/provenance cards | current APK reached READY with 10/59 live frames, then returned to 0/59 after voice stopped |
| Regression/build integrity | Gradle verification | 73/73 unit tests; lint, debug APK and androidTest compile successful |
| Installed artifact identity | APK SHA-256 comparison | local = installed = `28B73A396950193435B5B70B0EA1DAEB83F4D508A836F5F43A11F989A9972FF3` |
