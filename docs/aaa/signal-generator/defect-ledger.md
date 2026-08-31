# Signal Generator — defect ledger

All high-severity findings raised by the Requirements/UX, Architecture and Adversarial roles
were closed before device proof.

| Finding | Severity | Resolution |
|---|---:|---|
| Nyquist sine could render silence | High | Product maximum set to 20 kHz; tested |
| Finite sweep wrote a trailing tone | High | Renderer returns exact valid-frame count |
| Failed state could leave audio playing | High | Fail-fast mute/pause/flush/stop and owned cleanup |
| Focus duck/loss could continue playback | High | Dedicated callback handles every negative focus change |
| Route callback depended on UI looper | High | Dedicated safety HandlerThread plus per-block route check |
| Initial/changed route was not pinned | High | Silent pre-roll, mandatory route and `setPreferredDevice` |
| Level/state could revert or lie | High | Atomic active configuration/state publication |
| Downward gain ramp was too slow | High | Reductions immediate; increases ramped |
| Old start could stop or outlive latest intent | High | Command mutex/revision and synchronous quiesce |
| Focus could race final Running publication | High | Revision check, Running and job handoff share one lock |
| Level update could resurrect Running after failure | High | Atomic update with revision/state/track revalidation |
| Large-font landscape could hide controls | High | Real LazyColumn fallback above font scale 1.3 |

Residual platform statement: Android's public routing API cannot mathematically guarantee zero
speaker samples during arbitrary hardware failure. The app applies the strongest available
fail-closed controls and never claims stronger hardware isolation than the platform provides.
