package ro.akop.openflow.core.data

/**
 * Where a dictation is in the local → cloud pipeline.
 *
 * The UI renders this directly: a draft, a queued refinement, or a refined transcript.
 */
enum class SyncState {
    /** Transcribed on the device, not queued for the cloud (yet). */
    LOCAL_DRAFT,

    /** The policy decided the audio never leaves the phone. */
    LOCAL_ONLY,

    /** Audio is waiting in the upload queue. */
    QUEUED,

    UPLOADING,

    /** The cloud returned a better text; [Transcript.refinedText] is populated. */
    ENHANCED,

    /** The upload failed permanently; the draft stands and a manual retry is offered. */
    REMOTE_FAILED,
}
