# OpenFlow

On-device speech to text for Android — a working demo in the spirit of Wispr Flow.

> Architecture, data-layer and defence notes for the team: [GUIDE.md](GUIDE.md).

Tap **Dictate**, speak, and the transcript lands in the app: copy it, share it, keep it.
Recording and on-device inference happen on the phone; audio leaves it only when the placement
allows a cloud refinement. No account.

## Status

Working end to end:

- Compose + Material 3 UI: home list, dictation screen, transcript detail, settings.
- 16 kHz mono capture (`AudioRecord`, `VOICE_RECOGNITION` source) with level metering.
- Two engines behind one interface: a deterministic demo engine and **Whisper tiny
  (multilingual, int8) via sherpa-onnx**, with Silero VAD cutting the utterance into decodes.
- Model downloaded on first use (~99 MB, progress + resumable per file), stored app-private.
- Rule-based clean-up: capitalisation, punctuation, filler words, spoken commands
  ("comma", "new line", "punct").
- Runtime permission flow with rationale, graceful denial and a path to app settings.
- Unit tests for the state/formatting layer and an instrumented test that runs real inference.

Not built yet: cloud refinement (the remote tier and the sync worker), the voice keyboard, LLM
post-processing.

M2 in progress: Room is the source of truth for transcripts and settings; the automatic-mode policy is
implemented and unit tested; recording now decides the route, stores the reason, and queues the audio;
a WorkManager worker uploads it under the policy's constraints and notifies when the refinement lands.
Next: the LLM download worker and the measurements on the Pixel.

## Progress (M1)

Eu și colega mea am lucrat de pe laptop-ul meu pentru această etapă.

## Build

Requirements: JDK 17+ (built with 21), Android SDK 35, a device or emulator on API 26+.

```bash
./gradlew :app:installDebug
```

Then, on the device: **Settings → Model → Download**. When the download finishes the app
switches to the on-device engine automatically. The first transcription loads the model,
so expect a short delay on the very first run.

## Tests

```bash
./gradlew test                 # JVM: post-processing, repository, record flow with fakes
./scripts/push-test-model.sh   # pushes the model + a sample clip to /data/local/tmp
./gradlew :core:connectedDebugAndroidTest
```

The instrumented test runs Whisper on a real clip and asserts a non-empty transcript, logging
the real-time factor. It is skipped when the model has not been pushed.

## Measured (Pixel emulator, arm64, API 37)

| Path | Audio | Inference | RTF |
|---|---|---|---|
| Silero VAD + Whisper tiny int8 | 6.6 s | 0.56 s | 0.08 |
| Whisper tiny int8, whole clip | 6.6 s | 0.60 s | 0.09 |

Whisper hallucinates on silence, so the engine drops clips where VAD finds no speech and
rejects near-silent audio before touching the model.

## Architecture

```
:core   audio capture · VAD · TranscriptionEngine · model download · domain · post-processing
:app    Compose UI · navigation · ViewModels · manual DI container
```

```kotlin
interface TranscriptionEngine {
    val id: String
    suspend fun isReady(): Boolean
    fun transcribe(audio: PcmAudio, language: String?): Flow<SttEvent>   // Partial/Segment/Done/Failed
}
```

Implementations: `FakeEngine` (tests, UI before any model exists) and `WhisperEngine`
(sherpa-onnx + Silero VAD). A remote tier or an LLM post-processor slots in behind the same
seam — that is the point of the interface.

Data flow for one dictation: `AudioRecorder` → `PcmAudio` → engine → `Flow<SttEvent>` →
`RecordViewModel` collects segments, applies `TextPostProcessor`, writes the WAV, adds a
`Transcript` to the repository, and navigates to its detail screen.

## Cloud tier (client ready, worker next)

The remote client speaks the OpenAI-compatible transcription endpoint
(`POST /v1/audio/transcriptions`, multipart). It works against a local faster-whisper server or
against OpenAI itself. The base URL and key are injected at build time, never committed:

```bash
./gradlew :app:installDebug -Popenflow.remoteBaseUrl=http://100.x.y.z:8000/
# or: OPENFLOW_REMOTE_BASE_URL=... OPENFLOW_REMOTE_API_KEY=... ./gradlew :app:installDebug
```

The default is `http://10.0.2.2:8000/` (the development machine, as seen from the emulator). On a
physical phone set the Mac's Tailscale address. Debug builds allow cleartext HTTP; release builds
require HTTPS.

## Known limits

- Transcripts are in memory: they survive configuration changes, not process death. Room is
  the next step.
- Long dictations are capped at two minutes by the recorder.
- The emulator microphone is noisy; measure latency and quality on a physical phone.
- `sherpa-onnx` requires an empty language string for auto-detect — "auto" makes the native
  layer exit.
