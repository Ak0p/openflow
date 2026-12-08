# AI-use log

One row per meaningful interaction. The point is not to prove AI was used, but that what it produced
was read, judged, and either kept or thrown away.

| Date | What you were trying to do | What you prompted (short) | What the model produced | What you accepted or rejected, and WHY |
|---|---|---|---|---|
| 2026-11-01 | Turn the course notes into a demo scope | “Read Proiect.md fully, then propose the M1 demo, not the whole app.” | `PLAN.md`: phases, engine options, fallback chain, risks | **Accepted:** the `TranscriptionEngine` seam with a fake, VAD segmentation, model download instead of bundling, notes UI. **Rejected:** an IME (the course notes explicitly exclude it), Room/Retrofit/Hilt in M1 (they are M2/M3), committing a model binary. |
| 2026-11-01 | Scaffold the app | “Implement phases 0–1 of the plan: Compose shell, navigation, permission flow, tests.” | Four screens, type-safe routes, `AudioRecorder`, `RecordViewModel`, unit tests | **Accepted:** the structure, the ViewModel/UDF split, the tests with fakes. **Changed:** `compileSdk 35` with the cached AGP/Kotlin instead of chasing SDK 37. **Rejected:** XML layouts and Java — the stack is fixed. |
| 2026-11-01 | Wire the real speech engine | “Put sherpa-onnx behind the interface, download the model at first run, measure RTF on a real clip.” | `WhisperEngine`, `ModelStore`, JitPack dependency | **Accepted:** sherpa via JitPack, 512-sample VAD windows, empty language string for auto-detect. **Rejected:** vendoring a 48 MB AAR in git. Both corrections came from running it, not from reading the code: whole-clip VAD detected 0.26 s of a 6.6 s clip, and `language = "auto"` aborted the native process. |
| 2026-11-01 | Verify the claim | “Run the instrumented test on the sample and give me the transcript and the real-time factor.” | The expected sentence, RTF 0.08, and a silence guard | **Accepted:** the numbers once they reproduced. **Rejected:** saying “it works” before there was a transcript from real audio. Also removed a hallucinated `2/3/3/3/…` on silence by rejecting silent clips before inference. |
| 2026-12-07 | Plan M2 from the milestone-1 feedback | “Read the feedback, propose the M2 plan, ask me the implementation questions you cannot answer.” | `PLAN.md` M2 section, Room schema, policy table, work plan | **Accepted:** automatic-mode policy, local OpenAI-compatible server, draft/refined toggle, LLM download only. **Rejected:** an agent action inside M2, Hilt this milestone, pushing to the remote before the deadline. |
| 2026-12-07 | Write the missing Lab 3 deliverables | “Fill app-idea, reflection and this log from the real history, not from generic templates.” | `app-idea.md`, `reflection.md`, this log | **Accepted:** the lab templates and the five stress checks as the structure. **Rejected:** invented stress-test results — the reflection marks which checks were not re-run on a device. |
| 2026-12-08 | Turn the policy and the HTTP client into a real offline-first flow | “Wire automatic mode into recording, add the WorkManager queue, notifications and the draft/refined UI.” | `SyncWorker`, `SyncScheduler`, device snapshot, queue UI | **Accepted:** unique work per transcript, policy→constraints mapping, retry only for network/5xx, notification on completion. **Rejected:** uploading without constraints, and a retry button that reuses terminal 4xx failures. **Changed:** the worker takes interfaces (`DeviceSnapshotProvider`, `SyncQueue`) so the record flow stays JVM-testable. |
| 2026-12-08 | Make placement visible instead of an engine picker | “The demo engine shouldn’t look like a peer of automatic mode; I expected automatic and cloud modes.” | `Placement` enum and a redesigned Settings screen | **Accepted:** Automatic / On-device only / Cloud only, with the demo engine as a fallback when no model is installed. **Rejected:** keeping the engine radio beside the placement (two overlapping choices). **Changed:** the `neverUpload` boolean became a placement, and cloud-only falls back to local when offline. |

## Prompts worth remembering

- “Read the file fully before doing anything; then answer every field of the template.” — without
  this the framing section gets skipped, and the framing is what makes it a mobile-computing project.
- “Run it on a real clip and give me the transcript and the RTF; don’t tell me it works until it
  does.” — this is what surfaced the VAD and language bugs; both were invisible in review.
- “Before coding, list the decisions you need from me and stop.” — cheaper than building the wrong
  Room schema and reverting it.
