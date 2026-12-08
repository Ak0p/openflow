package ro.akop.openflow.ui

import ro.akop.openflow.core.data.SyncState
import java.util.concurrent.TimeUnit

fun formatDuration(durationMs: Long): String {
    val clamped = durationMs.coerceAtLeast(0)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(clamped)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(clamped) % 60
    return if (minutes > 0) "%d:%02d".format(minutes, seconds) else "%ds".format(seconds)
}

fun formatElapsed(durationMs: Long): String {
    val clamped = durationMs.coerceAtLeast(0)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(clamped)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(clamped) % 60
    return "%02d:%02d".format(minutes, seconds)
}

fun engineLabel(engineId: String): String = when (engineId) {
    "fake" -> "Demo"
    "whisper-tiny-int8" -> "Whisper tiny · on-device"
    "cloud-pending" -> "Cloud · pending"
    else -> engineId
}

fun syncLabel(state: SyncState, engineId: String): String = when (state) {
    SyncState.QUEUED -> "Queued for refinement"
    SyncState.UPLOADING -> "Refining…"
    SyncState.ENHANCED -> "Refined in the cloud"
    SyncState.REMOTE_FAILED -> "Refinement failed"
    SyncState.LOCAL_ONLY -> "Local only"
    SyncState.LOCAL_DRAFT -> engineLabel(engineId)
}
