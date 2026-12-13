package ro.akop.openflow.core.data

/**
 * A single dictation result: the on-device draft, and optionally the cloud refinement.
 *
 * Kept free of Android and framework types so it can be used from ViewModels,
 * unit tests and later on a remote tier without changes.
 */
data class Transcript(
    val id: String,
    /** The text produced on the device. Always present. */
    val text: String,
    /** Epoch millis. */
    val createdAt: Long,
    val durationMs: Long,
    val language: String? = null,
    val engineId: String = "unknown",
    val inferenceMs: Long? = null,
    /** Absolute path of the recorded WAV file, when the audio was kept. */
    val audioPath: String? = null,
    /** The cloud transcription, when one exists. */
    val refinedText: String? = null,
    val syncState: SyncState = SyncState.LOCAL_DRAFT,
    /** Why the policy chose this route, in words the user can read. */
    val policyReason: String? = null,
    val remoteEngine: String? = null,
    val remoteLatencyMs: Long? = null,
    val bytesUp: Long = 0,
    val bytesDown: Long = 0,
) {
    /** The text the user currently sees. */
    val displayText: String
        get() = refinedText ?: text
}
