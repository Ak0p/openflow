# OpenFlow — M2 handoff guide

For the teammate joining the submission and the defence. It explains what exists, where it lives,
how the pieces fit, and what to be able to answer.

Read the **60-second version**, then the section for the area you own. Everything else is context.

---

## 1. The 60-second version

OpenFlow is a dictation app. You tap **Dictate**, speak, and a transcript appears. The speech model
(Whisper tiny) runs **on the phone**. A cloud model can later produce a better text for the same
audio — but only when the placement and the policy say it is worth it.

Three things are deliberately separate:

| Layer | What it is | Where it lives |
|---|---|---|
| Local engine | Whisper tiny int8 + Silero VAD, or the demo engine until the model is downloaded | `:core` (`stt/`) |
| Cloud tier | An OpenAI-compatible `/v1/audio/transcriptions` server | `:data` (`remote/`) |
| Placement + policy | The user's choice (Automatic / On-device only / Cloud only) and the per-recording rule table | `:core` (`policy/`) + `:app` (`sync/`) |

Room is the single source of truth. The UI observes Room, never the network.

Implemented in M2: Room schema v1 (transcripts, sync jobs, settings), the placement policy, the
retrofit client, the WorkManager queue, notifications, the draft/refined toggle, and tests.
Not implemented: the WER/energy measurements, the LLM downloader, and the system-wide text hook.

---

## 2. Module map

```
:core      domain + policy + engines + audio    (no UI, no Room, no Retrofit)
:data      Room (entities, DAOs, schema) + Retrofit client + AppSettings
:app       Compose UI + ViewModels + WorkManager worker + device snapshot + manual DI
```

Dependency direction: `:app → :data → :core`. `:core` knows nothing about Android storage or HTTP.

Key packages:

```
core/  data/{Transcript, SyncState, TranscriptRepository}
       policy/{Placement, AutomaticMode, DeviceSnapshot, RoutingDecision}
       stt/{TranscriptionEngine, FakeEngine, whisper/*}
       audio/{Recorder, AudioRecorder, WavWriter}
       post/{TextPostProcessor, RuleBasedTextPostProcessor}

data/  local/{Entities, *Dao, OpenFlowDatabase, OpenFlowConverters, Mappers}
       repository/RoomTranscriptRepository
       remote/{TranscriptionApi, OpenAiRemoteTranscriber, RemoteTier}
       AppSettings

app/   AppContainer, OpenFlowApp (WorkManager init)
       device/AndroidDeviceSnapshot
       sync/{SyncScheduler, SyncWorker, SyncQueue, UploadConstraints, SyncNotifier, OpenFlowWorkerFactory}
       feature/{home, record, detail, settings}
```

Manual DI for now: `AppContainer` is created in `OpenFlowApp.onCreate` and handed to ViewModels and
to the WorkManager factory. Hilt is M3.

---

## 3. One dictation, end to end

1. **Record** — `AudioRecorder` captures 16 kHz mono PCM (`AudioRecord`, `VOICE_RECOGNITION`),
   exposes level + elapsed through a `StateFlow`.
2. **Stop** — `RecordViewModel` asks `AndroidDeviceSnapshot` for network/battery/charging/thermal,
   then calls `AutomaticMode.decide(device, recording, placement)`.
3. **Policy** — returns `RoutingDecision(runLocal, upload, reason)`.
   The reason is stored on the transcript and shown as “Automatic mode: …”.
4. **Local draft** — if `runLocal`, the engine is transcribed; the text is cleaned by
   `RuleBasedTextPostProcessor`.
5. **Persist** — a `Transcript` row is written to Room with `syncState = QUEUED` (or `LOCAL_ONLY`
   when the policy says never upload) and the audio path.
6. **Enqueue** — `SyncScheduler.enqueue(id, uploadPolicy)` creates a `sync_jobs` row and unique
   WorkManager work `sync-<id>` with constraints derived from the upload policy.
7. **Worker** — `SyncWorker` runs when constraints are met, uploads the WAV, and writes
   `textRemote` back through the repository (`syncState = ENHANCED`), then notifies.
8. **UI** — Home observes `transcripts` (Flow from Room). Detail observes one transcript, toggles
   between the on-device draft and the cloud-refined text.

Everything after step 5 is allowed to fail, be delayed, or run after the process dies. The user
always has the local draft.

---

## 4. Placement and the policy

`Placement` is the user's setting (`data/AppSettings.kt`) and is stored in Room:

| Placement | Behaviour |
|---|---|
| **Automatic** | Local draft first; cloud refinement when the policy allows it |
| **On-device only** | `UploadPolicy.NEVER`; nothing is queued, audio never leaves |
| **Cloud only** | Skips local inference and uploads now; **falls back to a local draft when offline** |

For Automatic, `AutomaticMode.decide` applies this rule table (first match wins):

| # | Condition | Local | Upload | Reason shown |
|---|---|---|---|---|
| 1 | No network | yes | when Wi-Fi | Offline — the upload waits for Wi-Fi |
| 2 | Battery < 15% and not charging | yes | when charging | Low battery — upload while charging |
| 3 | Thermal ≥ SEVERE and Wi-Fi | **no** | any network | Device is hot — offloaded to the cloud |
| 4 | Language `ro` + Wi-Fi + charging | yes | any network | Best quality on Wi-Fi and power |
| 5 | Duration > 45 s + Wi-Fi | yes | any network | Long dictation — refinement queued |
| 6 | Cellular | yes | when charging | Mobile data is metered |
| 7 | Default | yes | Wi-Fi only | Waiting for Wi-Fi |

Why it is a pure Kotlin object: every row is a unit test, the decision can be replayed from a stored
snapshot, and it has no Android dependency. `DeviceSnapshotProvider` is the seam; the real
implementation reads `BatteryManager`, `ConnectivityManager` and `PowerManager`.

If no model is installed, `AppContainer.engine()` returns `FakeEngine`; its drafts are forced to
`LOCAL_ONLY` (“Demo engine — model not installed, nothing uploaded”). A fake draft is never uploaded.

---

## 5. Persistence (the area to own)

### Tables

```
transcripts(id PK, textLocal, textRemote?, createdAt, durationMs, language?, engineLocal,
            inferenceMs?, audioPath?, syncState, policyReason?, remoteEngine?, remoteLatencyMs?,
            bytesUp, bytesDown, syncedAt?)

sync_jobs(id PK, transcriptId FK → transcripts.id ON DELETE CASCADE, enqueuedAt, attempts,
          lastError?, uploadPolicy, state)

settings(key PK, value)
```

- `syncState`: `LOCAL_DRAFT`, `LOCAL_ONLY`, `QUEUED`, `UPLOADING`, `ENHANCED`, `REMOTE_FAILED`.
- Enums are stored as **names**, via `OpenFlowConverters` — not ordinals, so reordering the enum
  cannot silently reinterpret rows.
- Schema is exported to `data/schemas/ro.akop.openflow.data.local.OpenFlowDatabase/1.json`.
  It is committed; a v2 needs a migration.
- The repository maps entities to the domain model (`local/Mappers.kt`). The UI never sees an
  entity.

### What the teammate should be able to answer

- **Why does the UI observe the database instead of the network result?**
  Room is the single source of truth: the list works offline, survives process death, and shows
  the latest known state. The network only writes into it.
- **Why is `sync_jobs` a separate table from `transcripts`?**
  A transcript is user data; a job is transient scheduling state (attempts, last error, policy).
  It also cascades away when the transcript is deleted.
- **Why a `Flow` for reads and `suspend` for writes?**
  Reads are observed continuously and re-emitted when the row changes; writes are one-shot and
  must not run on the main thread.
- **What happens on delete?**
  `TranscriptDao.deleteById` removes the row; the foreign key cascades to `sync_jobs`; the detail
  screen also cancels unique work and deletes the WAV.

Reading order (≈15 min): `Entities.kt` → `TranscriptDao.kt` → `OpenFlowDatabase.kt` →
`RoomTranscriptRepository.kt` → `OpenFlowDatabaseTest.kt`.

Run the DAO test (needs a device):

```bash
./gradlew :data:connectedDebugAndroidTest
```

---

## 6. Networking

- One call: `POST /v1/audio/transcriptions`, multipart with `file`, `model`, `response_format=json`,
  and `language` only when known (omitting it means “detect”).
- Works against OpenAI and against a local faster-whisper server exposing the same API.
- Base URL is injected at build time, never hard-coded:
  `OPENFLOW_REMOTE_BASE_URL` or `-Popenflow.remoteBaseUrl=…`; default `http://10.0.2.2:8000/`.
  The key is `OPENFLOW_REMOTE_API_KEY`, sent as a Bearer header when non-blank.
- Debug builds allow cleartext HTTP; release builds require HTTPS.
- Failures are classified in `RemoteFailure`: `Network`, `ServerError` (retry), `Rejected` (4xx),
  `Unauthorized` (terminal). The worker uses that classification.

Unit tests use MockWebServer: request shape, language omission, and 401/400/503 mapping.

---

## 7. Offline-first sync

- `SyncScheduler.enqueue` writes a `sync_jobs` row and schedules **unique work** `sync-<id>` with
  `ExistingWorkPolicy.KEEP` — a retry cannot double-upload.
- `UploadPolicy.toConstraints()` is the only place where policy vocabulary meets WorkManager:
  `WHEN_UNMETERED` → unmetered + battery not low; `WHEN_CHARGING` → connected + charging;
  `ANY_NETWORK` → connected.
- Backoff is exponential from 30 s. `SyncWorker` retries network/5xx up to 3 attempts; 4xx and
  auth are terminal and set `REMOTE_FAILED` with a “Retry refinement” button in the UI.
- On success the worker writes the refined text through the repository, deletes the job and posts
  a notification (only if `POST_NOTIFICATIONS` is granted).
- WorkManager is initialised in `OpenFlowApp.onCreate` with `OpenFlowWorkerFactory`, which builds
  the worker from the same `AppContainer`. The manifest removes the default initializer.

Doze check (if asked):

```bash
adb shell dumpsys deviceidle force-idle
# enqueue a job, wait, then
adb shell dumpsys deviceidle unforce
```

---

## 8. UI

| Screen | Shows |
|---|---|
| Home | Transcript list (newest first), status label per item (Queued / Refining / Refined / Failed / Local only), Dictate FAB |
| Record | Timer, level meter, live preview, engine/placement chip, stop, transcribing state, policy errors |
| Detail | Draft/refined toggle when a refinement exists, sync status, policy reason, latency, copy/share/delete, retry on failure |
| Settings | Placement (3 modes), model download/removal, clean-up toggle, language (Auto/RO/EN), notification permission, privacy copy |

State is in ViewModels (`StateFlow`), screens are stateless where possible, navigation is type-safe
(`ui/nav/Routes.kt`). Room survives process death, so the list and settings come back after a kill.

---

## 9. Tests

| Test | What it proves | Needs a device? |
|---|---|---|
| `AutomaticModeTest` | 13 policy cases incl. cloud-only offline fallback | no |
| `InMemoryTranscriptRepositoryTest` | ordering, delete, remote merge | no |
| `RuleBasedTextPostProcessorTest` | punctuation, fillers, spoken commands | no |
| `RecordViewModelTest` | draft → queue / local-only; too-short rejection | no |
| `UploadConstraintsTest` | policy → WorkManager constraints | no |
| `OpenAiRemoteTranscriberTest` | multipart shape, error mapping | no |
| `OpenFlowDatabaseTest` | DAO round trip, ordering, cascade delete, settings | **yes** |
| `WhisperEngineInstrumentedTest` | real inference on a sample WAV | **yes** (model pushed) |

```bash
./gradlew :core:testDebugUnitTest :data:testDebugUnitTest :app:testDebugUnitTest
./gradlew :data:connectedDebugAndroidTest
```

---

## 10. Five-minute demo

1. **Home** — three real dictations, all “Whisper tiny · on-device”. Say: the model is local, the
   list comes from Room, nothing here needs the network.
2. **Settings** — Placement: Automatic / On-device only / Cloud only. Model installed. Language.
   Say: placement is the user's choice; the policy decides per recording.
3. **Dictate (Automatic)** — speak a sentence. Detail shows the draft, “Automatic mode: waiting for
   Wi-Fi”, and the queue state. Say: the draft is already saved; the upload is deferrable.
4. **(If the server is up)** — switch to Wi-Fi + charging, wait for the worker, show the
   “Cloud refined” toggle and the notification.
5. **Airplane mode** — dictate again: local still works, the queue waits. Say: that is the
   offline-first part; WorkManager holds the job until the constraint is met.
6. **Kill and reopen** — the transcripts and the placement survive. Say: Room is the source of truth.

---

## 11. Likely questions

- **Why not always use the cloud?** Privacy, bandwidth, offline use, and latency. The policy makes
  the trade explicit per recording instead of hiding it.
- **Why WorkManager and not a coroutine?** It survives process death and reboot, respects
  constraints, and runs under Doze. A coroutine dies with the process.
- **Why is 4xx terminal?** Retrying a malformed request or a bad key wastes battery and cannot
  succeed; only network and 5xx failures are transient.
- **Why unique work per transcript?** So a retry or a second enqueue cannot upload the same audio
  twice; `KEEP` keeps the first.
- **What breaks if the server is down?** Nothing user-visible: the draft stands, the job retries,
  then shows “Refinement failed” with a manual retry.
- **Why keep the demo engine?** The model is a 99 MB download. Before it exists the app still needs
  to work and the UI tests need an engine; its output is never uploaded.
- **Why a pure policy function?** It is a truth table you can test and defend, and the stored
  reason lets you replay why a specific dictation was routed the way it was.
- **What would change your mind about the placement?** If a larger local model reached cloud-level
  WER on our Romanian corpus at a comfortable RTF, the cloud path would stop earning its complexity.

The course's five-question frame, applied to the placement decision: *what binds* (privacy,
offline, battery/thermal), *what we do* (local draft + policy-driven refinement), *what we give up*
(some accuracy and simplicity), *what breaks* (no server → the draft stands), *what would change
our mind* (a local model with cloud-level WER).

---

## 12. Known gaps (say them before they are found)

- No migration for settings: the M1 SharedPreferences values were not imported into Room, so the
  first launch after the upgrade starts at the default placement.
- The model download has no checksum and no cross-session resume of a half file (it resumes at
  file granularity).
- The WER / energy / bytes measurement harness is not built yet; the recording script and manifest
  are ready in `measurements/`.
- The hot-phone branch skips local inference; it is testable only on a hot device.
- Audio files are not pruned automatically after a refinement.
- Transcripts created before the policy existed show `LOCAL_DRAFT` and no reason.

---

## 13. File map (the short list)

```
core/.../policy/AutomaticMode.kt        the rule table
core/.../policy/Placement.kt            the three modes
data/.../local/Entities.kt              the schema
data/.../local/TranscriptDao.kt         queries + remote update
data/.../local/OpenFlowDatabase.kt      database + schema export
data/.../repository/RoomTranscriptRepository.kt
data/.../remote/OpenAiRemoteTranscriber.kt
app/.../AppContainer.kt                 manual DI
app/.../sync/SyncScheduler.kt           queue + unique work
app/.../sync/SyncWorker.kt              upload + state transitions
app/.../device/AndroidDeviceSnapshot.kt the policy's inputs
app/.../feature/*/*Screen.kt            UI
```
