package ro.akop.openflow.core.policy

/**
 * The user-facing placement choice. It replaces "pick an engine": the local engine is always
 * Whisper (or the demo fallback when no model is installed), and this is the trade-off.
 */
enum class Placement {
    /** Local draft always, cloud refinement when the policy says it is worth it. */
    AUTOMATIC,

    /** Audio never leaves the phone. */
    LOCAL_ONLY,

    /** Skip local inference and send every dictation to the cloud. Falls back to local offline. */
    CLOUD_ONLY,
}
