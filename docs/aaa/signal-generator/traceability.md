# Signal Generator — traceability

| Requirement | Implementation/evidence | Result |
|---|---|---|
| SG-001 | `RealtimeSignalGenerator.SignalRenderer`; numerical unit tests for six signals | PASS |
| SG-002 | `levelDbFsToLinear`, `safeNextGain`, persistent renderer/phase | PASS |
| SG-003 | `SignalGeneratorScreen` signal-specific controls and `SignalGeneratorConfig` validation | PASS |
| SG-004 | `SignalGeneratorState` plus atomic state publication under session revision | PASS |
| SG-005 | dedicated focus handler, synchronous quiesce, Activity `onStop`, screen lifecycle | PASS |
| SG-006 | silent pre-roll, `setPreferredDevice`, device/routing callbacks, 512-frame polling | PASS |
| SG-007 | ViewModel command mutex/revision plus backend session revision/atomic handoff | PASS |
| SG-008 | selectable/toggleable semantics, portrait `LazyColumn`, scaled-font fallback | PASS |
| SG-009 | installed hash equality, running screenshot/XML, AudioTrack/focus and background-stop proof | PASS |
