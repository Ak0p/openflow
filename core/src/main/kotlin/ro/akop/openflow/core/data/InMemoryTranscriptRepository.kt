package ro.akop.openflow.core.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory implementation used by tests and by the JVM-side flow tests.
 * The app itself uses the Room implementation in :data.
 */
class InMemoryTranscriptRepository : TranscriptRepository {

    private val state = MutableStateFlow<List<Transcript>>(emptyList())

    override val transcripts: Flow<List<Transcript>> = state.asStateFlow()

    override fun observe(id: String): Flow<Transcript?> =
        state.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun add(transcript: Transcript) {
        state.update { current ->
            (current + transcript).sortedByDescending(Transcript::createdAt)
        }
    }

    override suspend fun markState(id: String, state: SyncState) {
        this.state.update { current ->
            current.map { transcript ->
                if (transcript.id == id) transcript.copy(syncState = state) else transcript
            }
        }
    }

    override suspend fun applyRemote(
        id: String,
        text: String,
        engineId: String,
        latencyMs: Long,
        bytesUp: Long,
        bytesDown: Long,
    ) {
        state.update { current ->
            current.map { transcript ->
                if (transcript.id != id) {
                    transcript
                } else {
                    transcript.copy(
                        refinedText = text,
                        remoteEngine = engineId,
                        remoteLatencyMs = latencyMs,
                        bytesUp = bytesUp,
                        bytesDown = bytesDown,
                        syncState = SyncState.ENHANCED,
                    )
                }
            }
        }
    }

    override suspend fun delete(id: String) {
        state.update { current -> current.filterNot { it.id == id } }
    }
}
