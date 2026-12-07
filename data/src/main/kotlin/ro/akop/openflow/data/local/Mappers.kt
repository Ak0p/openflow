package ro.akop.openflow.data.local

import ro.akop.openflow.core.data.Transcript

internal fun TranscriptEntity.toDomain(): Transcript = Transcript(
    id = id,
    text = textLocal,
    createdAt = createdAt,
    durationMs = durationMs,
    language = language,
    engineId = engineLocal,
    inferenceMs = inferenceMs,
    audioPath = audioPath,
    refinedText = textRemote,
    syncState = syncState,
    policyReason = policyReason,
    remoteEngine = remoteEngine,
    remoteLatencyMs = remoteLatencyMs,
    bytesUp = bytesUp,
    bytesDown = bytesDown,
)

internal fun Transcript.toEntity(): TranscriptEntity = TranscriptEntity(
    id = id,
    textLocal = text,
    textRemote = refinedText,
    createdAt = createdAt,
    durationMs = durationMs,
    language = language,
    engineLocal = engineId,
    inferenceMs = inferenceMs,
    audioPath = audioPath,
    syncState = syncState,
    policyReason = policyReason,
    remoteEngine = remoteEngine,
    remoteLatencyMs = remoteLatencyMs,
    bytesUp = bytesUp,
    bytesDown = bytesDown,
    // Set by the sync layer when the cloud answers, not at insert time.
    syncedAt = null,
)
