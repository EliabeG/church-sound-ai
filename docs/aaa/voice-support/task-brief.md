# Voice Support — task brief

## Objective

Provide a live, fail-closed indication of probable human voice activity and its measured spectral distribution from the selected Android audio input. This feature is explicitly heuristic: it is not STI/STIPA, word-comprehension percentage, calibrated SPL, or automatic console control.

## Acceptance contract

- Use only current-session PCM captured at 48 kHz from the selected input.
- Require an unprocessed route, a frozen pre-speech room reference, an operator confirmation that music/test tones are paused, and a post-confirmation analysis epoch.
- Publish no score for silence, clipping, stale/invalid data, processed capture, insufficient confidence, stationary tones, white/pink noise, correlated fan noise, or stationary/variable-speed/load-modulated blade-pass fan noise.
- Require a rolling window of at least 30 frames and 2.5 seconds, at least six admitted frames and 10% activity, at least 2 dB above the frozen reference, and confidence of at least 0.55.
- Treat the displayed percentage literally as the proportion of frames admitted as probable voice, never as comprehension.
- Stop/invalidate capture on pause, route loss, retry, or session replacement.

## Current algorithm

`voice-support-1.3` combines FFT-band evidence with four 20 ms temporal slices per frame (RMS, zero-crossing rate, normalized autocorrelation, and pitch candidate). Inter-frame admission requires both distributed, scale-independent spectral-envelope movement across low, definition and high-frequency regions and natural vocal-pitch movement compared in a canonical octave. Fundamental/octave aliases such as 90/180 Hz therefore cannot masquerade as vocal inflection. Neither pitch drift alone nor stationary or load-modulated mechanical harmonics can release a result.
