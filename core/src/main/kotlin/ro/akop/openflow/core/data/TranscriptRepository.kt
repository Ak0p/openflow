package ro.akop.openflow.core.data

import kotlinx.coroutines.flow.Flow

interface TranscriptRepository {
    /** The single source of truth the UI observes. Never a network result directly. */
    val transcripts: Flow<List<Transcript>>

    fun observe(id: String): Flow<Transcript?>

    suspend fun add(transcript: Transcript)

    /** The sync layer moves a transcript between QUEUED / UPLOADING / FAILED. */
    suspend fun markState(id: String, state: SyncState)

    /** Called by the sync layer when the cloud returns a better text. */
    suspend fun applyRemote(
        id: String,
        text: String,
        engineId: String,
        latencyMs: Long,
        bytesUp: Long,
        bytesDown: Long,
    )

    suspend fun delete(id: String)
}
