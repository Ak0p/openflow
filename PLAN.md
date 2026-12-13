# OpenFlow — plan

Android dictation in the spirit of Wispr Flow: Whisper runs on the phone, the draft appears
immediately, a cloud model refines it later when that is worth the battery, bandwidth and privacy.

Course: Mobile Computing (MSc PDCS 2026–27). Repo: `github.com/Ak0p/openflow`.
M1 is submitted (PR #1, tag on `main`). This file covers M2.

## Decisions

| Topic | Decision |
|---|---|
| Course constraints | **They apply.** Kotlin + Compose + Material 3, MVVM + UDF, type-safe Navigation, coroutines/Flow, Room, Retrofit, WorkManager, Hilt (M3), Coil only when there is an image to load. CI green on PRs. |
| Schedule | M2 deadline moved to **2026-12-13**. Work is committed locally; nothing is pushed until the team agrees to publish. |
| Repo and identity | One public repo in the course org. Every member commits under their own git identity; authorship is read from the history. |
| Cloud tier | A local OpenAI-compatible server (faster-whisper behind `/v1/audio/transcriptions`). Base URL comes from an environment variable / Gradle property, so it can point at Tailscale or the home server; no API key in git. |
| Draft vs refined | Keep both texts. The detail screen toggles “On-device draft” / “Cloud refined” and shows engine, latency and bytes. |
| Local LLM | Download + `TextPostProcessor` seam only in M2. Inference is M3. |
| Voice IME | Product idea, not part of M2. Not built. |
| Team split | Andrei: architecture, policy, persistence, sync, measurements, UI. Colleague: documentation, JVM tests for policy/persistence, PR review. She should own at least the policy truth-table tests so she has code to defend. |

## M2 definition of done

1. Room is the source of truth: transcripts, pending uploads and settings. The UI observes DAO
   flows; nothing reads the network directly.
2. Remote tier behind `RemoteTranscriber`, called through the repository.
3. Offline-first sync: local draft immediately, audio queued, `WorkManager` uploads when the
   policy's constraints are met, retries with backoff, survives process death and Doze.
4. `POST_NOTIFICATIONS` runtime permission with rationale, graceful denial and a re-request path;
   the sync worker posts a notification when the refinement lands.
5. Automatic-mode policy as a pure function with a stored decision and reason, covered by tests.
6. Measurements on the Pixel: WER (Romanian first), RTF, energy per minute, bytes sent.
7. Local LLM downloaded by `WorkManager` over Wi-Fi with progress and checksum.
8. Admin: `app-idea.md`, `reflection.md`, dated `AI_USE_LOG.md`, this plan, CI, per-member commits.
9. `SYSTEMS.md`: policy table, numbers, screenshots.

## Architecture

```
:core    domain: Transcript, SyncState, RoutePolicy, TranscriptionEngine, TextPostProcessor
:data    Room (transcripts, sync_jobs, settings), Retrofit, repositories, workers
:app     Compose UI, ViewModels, AppContainer
```

`:core` has no `android.*` imports outside the audio/engine implementations. `:data` depends on
`:core`. `:app` depends on both. Hilt arrives in M3 and replaces `AppContainer` only.

### Room schema v1

```
transcripts(id PK, text_local, text_remote?, created_at, duration_ms, language?,
            engine_local, inference_ms, audio_path?, audio_bytes?, state,
            policy_reason, remote_engine?, remote_latency_ms?, bytes_up, bytes_down, synced_at?)
sync_jobs(id PK, transcript_id FK, enqueued_at, attempts, last_error?, upload_policy, state)
settings(key PK, value)
```

- Index on `created_at`, `state`.
- Enums via converters; schema exported to `schemas/` and checked in CI.
- v1 is the first persisted schema — the M1 store was in memory, so there is no migration.
- Settings live in Room because the milestone feedback asks for it, even though DataStore would
  be the usual choice.

### Sync state machine

```
LOCAL_DRAFT ──policy says never──→ LOCAL_ONLY
     │
     └──→ QUEUED ──→ UPLOADING ──→ ENHANCED
                        │
                        └── 4xx / gave up ──→ REMOTE_FAILED ──(tap retry)──→ QUEUED
```

- Unique work `sync-<transcriptId>`, `ExistingWorkPolicy.KEEP`.
- Backoff: exponential, 30 s base. `5xx`/IO → `Result.retry()`; `4xx`/auth → terminal.
- Constraints come from the policy: `UNMETERED` or `CONNECTED`, plus `BATTERY_NOT_LOW`.
- Audio is deleted only after `ENHANCED` and the retention window in Settings.

## Automatic mode (integrated concept)

`decide(snapshot, recording) → Decision(runLocal, upload, reason)`. First match wins; the reason
is stored on the transcript and shown in the UI.

| # | Condition | Local | Upload | Reason |
|---|---|---|---|---|
| 1 | Privacy mode | yes | never | “Never upload is on” |
| 2 | Battery < 15% and not charging | yes | when charging | “Low battery” |
| 3 | Thermal ≥ SEVERE and Wi-Fi | **no** | any network | “Device is hot — offloaded” |
| 4 | Language in `cloud-preferred` (ro) and Wi-Fi + charging | yes | any network | “Best quality on Wi-Fi and power” |
| 5 | Duration > 45 s and Wi-Fi | yes | any network | “Long dictation” |
| 6 | Cellular | yes | when charging | “Mobile data is metered” |
| 7 | Default | yes | Wi-Fi only | “Waiting for Wi-Fi” |

Row 3 is the only branch that skips local inference, and it needs a fallback: if the cloud fails
terminally, run the local engine and downgrade to `LOCAL_ONLY`. Row 4 is where Romanian lives.

## Work plan

| Phase | Output | Est. |
|---|---|---|
| P0 | `PLAN.md` aligned; `app-idea.md`; `reflection.md`; dated `AI_USE_LOG.md`; CI workflow; both identities in history | 0.5 d |
| P1 | `:core` domain + `RoutePolicy` + truth tables; `:data` module, entities, DAOs, migrations; repository switch | 1.5 d |
| P2 | Retrofit client + `RemoteTranscriber` + MockWebServer tests; policy and engine in Settings | 1.5 d |
| P3 | `SyncWorker`, constraints, backoff, `POST_NOTIFICATIONS`; sync-state UI with draft/refined toggle and retry | 1.5 d |
| P4 | LLM download worker (unmetered, charging, foreground progress, checksum) | 0.5 d |
| P5 | Benchmark harness, Pixel runs, `SYSTEMS.md`, demo script, PRs and review | 1 d |

Cut line for a late submission: P2 and P3 first (Room → remote → sync → policy). P4 drops before
P5, and the agent stretch goal is not in M2 at all.

## Measurements

| Metric | Method | Output |
|---|---|---|
| WER | 20 Romanian + 10 English clips, 5–20 s, recorded on the Pixel; instrumented benchmark reads a manifest and writes per-clip results. Script and references: `measurements/recording-script.md`, `measurements/manifest.csv` | `measurements/wer-<date>.csv` |
| RTF | `inferenceMs / audioMs` per run, already logged | aggregate table |
| Energy | `adb shell dumpsys batterystats --reset`, 10 min × (idle, local, cloud) | mAh and %/min |
| Data | OkHttp counting interceptor → `sync_jobs.bytes_up/down` | bytes per minute of audio |

Romanian is measured first: if tiny is unusable there, policy row 4 is the whole argument.

## Risks

1. A key in a student repo is the fastest way to lose points or money. Local server by default,
   key in `local.properties → BuildConfig`, MockWebServer in CI.
2. Two-person history is a process risk: the colleague must author her own commits before the
   deadline, not have them rewritten later.
3. Doze and WorkManager demos fail silently on bad Wi-Fi; keep a recorded fallback and test with
   `adb shell dumpsys deviceidle force-idle`.
4. Policy scope creep: seven rules is already a lot; each needs a test and a sentence at the defense.
5. The LLM downloader can eat a day and show nothing if inference is M3.

## M1 gaps being closed here

- `app-idea.md` — name, pitch, problem, users, screens, the managed “thing” (a transcript), fields,
  and the four framing answers: what persists locally, what crosses the network, what works
  offline, and the placement question.
- `reflection.md` — the five stress checks and the gap → lab map (L4 architecture, L5 networking,
  L6 persistence, L7 offline/sync, L8 DI, L9 tests/CI, L10 concept).
- `AI_USE_LOG.md` — dated rows, per interaction: task, model/tool, what was accepted, what was
  rejected, why.
- `PLAN.md` — this file; the “course constraints do not apply” line is gone.
- CI on PRs, and commits from both members.

## Appendix — M1 verification

Whisper tiny int8 + Silero VAD on a Pixel emulator: 6.6 s of audio in 0.56 s (RTF 0.08); silence is
rejected before inference so there is no hallucination. Full app path verified: record → engine →
clean-up → detail.

## Progress

- **P0 done** (2026-12-07): `app-idea.md`, `reflection.md`, dated `AI_USE_LOG.md`, CI workflow, WER
  recording script, plan aligned to the course.
- **P1 done** (2026-12-07): `:data` module, Room v1 (transcripts, sync_jobs, settings), schema
  exported, `RoomTranscriptRepository`, Room-backed `AppSettings`, `AutomaticMode` + 11 truth-table
  tests, and a DAO test on the device. Verified on the emulator: a transcript and the engine choice
  survive `force-stop`.
- **P2 started** (2026-12-07): Retrofit + OkHttp client for the OpenAI-compatible endpoint,
  `RemoteTranscriber` with typed failures (network / unauthorized / rejected / server), base URL and
  key injected through `OPENFLOW_REMOTE_BASE_URL` and `OPENFLOW_REMOTE_API_KEY`, and five
  MockWebServer tests. The sync worker and the draft/refined UI are next.
- **P3 done** (2026-12-08): the recording flow calls `AutomaticMode` with a real device snapshot,
  stores the decision and reason, and queues the audio; `SyncWorker` uploads under the policy's
  constraints with exponential backoff and terminal/retryable failure classification;
  `POST_NOTIFICATIONS` has a rationale/denial path and the worker posts when a refinement lands; the
  detail screen toggles draft vs refined and the list shows the sync state.
- **Next**: P4 LLM downloader, then P5 measurements on the Pixel and `SYSTEMS.md`.

