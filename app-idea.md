# App idea — OpenFlow

## The basics

- **App name:** OpenFlow
- **One-line pitch:** Speak into the phone and get clean text — transcribed on the device, and
  refined in the cloud only when that is actually worth the battery, bandwidth and privacy.
- **The problem:** dictation on Android is either cloud-only (audio leaves the phone, dies without
  signal) or hidden inside a keyboard that gives you no control over the model, the language or the
  cost. There is no honest, visible answer to “where did my voice go?”.
- **Target users:** students, commuters and anyone taking notes on the go — often on a phone with
  poor connectivity, dictating in Romanian or English, who care that the audio does not quietly
  leave the device.

## The prototype scope

- **Core screens:**
  1. **Dictate** — one button, live level, stop, then the text appears.
  2. **Home** — the list of past dictations, newest first.
  3. **Detail** — the full text, the engine that produced it, duration, latency, copy/share/delete.
  4. **Settings** — engine choice, model download, text clean-up, privacy and the automatic-mode
     policy.
- **The main “thing” the app manages:** a **dictation** — one recording, its transcript, and the
  metadata that explains how it was produced.
- **A few fields of that thing:** id, text (on-device draft), refined text (cloud), created at,
  duration, language, engine, inference time, audio file, sync state, policy reason, bytes up/down.

## The data

- **What records does the app create or collect?** Dictations (audio + text), the queue of
  recordings waiting for cloud refinement, settings (engine, privacy, policy), and downloaded
  models.
- **Where does data come from?** The microphone (user speech), a speech model running on the device,
  and optionally an OpenAI-compatible transcription server.
- **Where does data need to go?** Transcripts stay local. Audio leaves the phone only when the
  policy allows it (privacy flag off, network/battery conditions met) and only to the configured
  server. Models are downloaded to the phone; they are never uploaded.

## Mobile-computing framing (required)

- **What must persist on the device (survive a restart)?** Transcripts, the pending-upload queue,
  settings, the recorded audio files, and the downloaded model files. From M2 this is a Room
  database plus app-private storage; nothing depends on the network to be readable.
- **What crosses the network (comes from or goes to a server or API)?** Audio and its metadata go to
  the cloud transcription tier when the policy permits; the refined text comes back. Whisper and the
  post-processing model are downloaded over HTTPS on first use. There is no account and no
  analytics.
- **What must still work with no signal, and how should it behave offline?** Everything except the
  refinement: recording, on-device transcription, history, detail, copy/share and settings. Uploads
  are queued and wait for the policy's constraints; the UI says “waiting for Wi-Fi” instead of
  failing. A model download shows an error with retry and never blocks the existing model.
- **The placement question.** Whisper tiny runs on the phone; a much larger model can run in the
  cloud. On-device gives low latency, no upload and offline use, but weaker accuracy — especially on
  Romanian — and it spends battery and heats the phone. The cloud gives better text for the same
  audio, but costs bandwidth, adds a round trip and means the audio leaves the device. The app places
  the computation deliberately with an **automatic mode**: a policy over network type, battery,
  charging, thermal state, recording length, language and a privacy flag. The comparison is measured,
  not assumed: word error rate on our own recordings, real-time factor, energy per minute and bytes
  sent.

## The placement decision, through the five questions

- **What binds?** Audio privacy, usability without signal, phone thermal and battery limits, model
  size, and a course deadline.
- **What will you do?** Always produce the on-device draft immediately; queue the audio and refine it
  in the cloud when the policy says the trade is worth it.
- **What are you giving up?** Accuracy on Romanian in the immediate draft, and simplicity: a queue, a
  worker and a policy are more moving parts than one engine.
- **What breaks?** No server → no refinement, the draft stands. No model → the app degrades to the
  demo engine instead of crashing. Long recordings → capped at two minutes. Hot phone → the policy
  can skip local inference and offload.
- **What would change your mind?** If a local base/small model reaches cloud-level WER on our corpus
  at a comfortable real-time factor, the cloud path stops earning its complexity and the policy
  collapses to “always local”.

## What comes next

M2 makes the data layer real: Room as the source of truth, a remote tier, WorkManager sync, and the
policy above. M3 adds dependency injection, tests/CI and the measured systems write-up.
