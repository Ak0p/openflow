# Prototype reflection: where AI stopped

Written from the M1 prototype as it actually shipped. Where a check was not re-run on a device, it
says so instead of pretending.

## What AI did well

- Produced the whole Compose shell in one pass: four screens, type-safe navigation, a permission flow
  with rationale and a settings fallback, and a theme that does not look like a template.
- Got the hard native details right after being pushed: sherpa-onnx behind an interface, 16 kHz
  capture, and the discovery that the VAD has to be fed 512-sample windows rather than the whole clip.
- Wrote the tests that made the flow checkable without a device: a fake recorder, a fake engine, and
  a record-flow test that asserts what lands in the repository.

## What broke when you stressed it

- **Rotate the device:** state survives. The UI state lives in ViewModels and the capture start is a
  no-op while a recording or transcription is in flight, so a recreated composition does not restart
  the microphone. Not re-measured by hand after the last change; the mechanism is the ViewModel, not
  `remember`.
- **Kill and reopen the app:** everything the user dictated is gone. Transcripts live in an in-memory
  repository; only settings and the downloaded model survive. Worse, the WAV files are already on
  disk, so a restart leaves orphaned audio that nothing can reach — an index that is memory-only and
  files that are not.
- **Airplane mode:** on-device dictation still works, because the model is local. The model download
  fails into a visible error with Retry. The cloud path does not exist yet, so the app cannot show the
  degradation it will have in M2 — that is the point of the sync queue.
- **500 items in a list:** `LazyColumn` is keyed and recycles, so scrolling should hold. Not measured
  beyond a handful of items. Two real problems are visible in the code: every insert copies the whole
  list (fine at 500, quadratic at thousands), and every card formats its timestamp during composition.
- **Two people editing the same data:** nothing exists. No accounts, no server-side state, no
  conflict handling; two phones simply diverge.

## What is missing for production

| Gap in the prototype | Lab that fixes it |
|---|---|
| No separation of UI and logic; state resets | Lab 4 (architecture) — **done in M1**: ViewModel + immutable state + events |
| No data from a real server | Lab 5 (networking) |
| Nothing is saved on the device | Lab 6 (persistence) |
| Does not work offline with a server; no background sync | Lab 7 (offline-first, WorkManager) |
| Dependencies wired by hand | Lab 8 (dependency injection) |
| No CI; nothing stops a broken change | Lab 9 (testing, CI) |
| No mobile-computing concept beyond a local model | Lab 10 (integrated concept) |

App-specific gaps that the table does not cover:

- **Audio orphans:** recordings are written before the transcript is indexed, and nothing deletes
  them when the session dies. The database has to own both the row and the file.
- **No comparison:** the local/cloud trade-off is argued in prose, not measured. No WER corpus, no
  energy numbers, no bytes sent.
- **The policy is a plan, not code:** automatic mode does not exist yet, so every dictation is local.
- **One engine choice is a setting, not a decision:** the user picks an engine; nothing reacts to
  battery, heat, network or language.
- **The model download has no checksum and no retry policy:** a truncated file is detected only by the
  native loader failing.

## One sentence

AI gave me a convincing interface and a surprisingly good native integration; what it did not give me
is the part that makes the app survivable — a database that owns its files, a queue that survives the
process, and a measured reason to choose one engine over the other — because those are decisions about
this app's constraints, not patterns it can copy.

## Update after M2 (2026-12-07)

The “kill and reopen” row above describes the M1 prototype. M2 replaced the in-memory repository with
Room, and the check was re-run on the emulator: a dictation survived `force-stop` and a relaunch, and
so did the engine choice, which now lives in the same database. The orphaned-audio problem is still
open until the sync layer owns audio deletion rather than the screen that created the file.

