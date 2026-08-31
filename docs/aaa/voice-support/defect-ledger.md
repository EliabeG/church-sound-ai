# Voice Support — defect ledger

| ID | Severity | Defect | Resolution |
|---|---|---|---|
| IV-DET-001 | High | Global 18–28 Hz rumble vetoed real speech | Removed global-dominant veto; voice evidence is evaluated in its own ranges |
| IV-DET-002 | High | Continuous speech became its own noise floor | Added frozen P20 pre-speech baseline and post-confirmation epoch |
| IV-DET-003 | High | Single FFT-frame heuristic rejected natural harmonic voice | Added four 20 ms temporal slices and PCM end-to-end regression |
| IV-FP-001 | High | Correlated/pink noise could resemble voice | Required coherent temporal pitch evidence and added negative PCM fixtures |
| IV-FP-002 | High | Tonal fan/HVAC could accumulate false voice frames | Added octave-aware inter-frame pitch or phoneme-envelope movement gate and 180 Hz blade-pass regression |
| IV-FP-003 | High | A variable-speed fan could satisfy the pitch-movement alternative | Removed pitch-only release; added wobble/drift/spool PCM regressions and require phoneme-envelope movement |
| IV-FP-004 | High | A fan with load-dependent harmonics could satisfy two broad envelope transitions | Required distributed fine-band movement across low, definition and high regions; added modulated-harmonic/load PCM regressions |
| IV-FP-005 | High | A multi-harmonic mechanical source could move all broad spectral regions | Required octave-invariant natural pitch movement together with distributed articulation; added 180/720/1800/5040 Hz load regressions |
| IV-EVID-001 | High | Tests/screenshots referred to older APK revisions | Rebuilt, reinstalled, re-proved READY and reconciled exact local/installed hash |

Open blocker/high defects: none at the time of the final gate.
