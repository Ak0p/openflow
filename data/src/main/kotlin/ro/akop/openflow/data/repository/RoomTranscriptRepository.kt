package ro.akop.openflow.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ro.akop.openflow.core.data.SyncState
import ro.akop.openflow.core.data.Transcript
import ro.akop.openflow.core.data.TranscriptRepository
import ro.akop.openflow.data.local.TranscriptDao
import ro.akop.openflow.data.local.toDomain
import ro.akop.openflow.data.local.toEntity

class RoomTranscriptRepository(
    private val dao: TranscriptDao,
) : TranscriptRepository {

    override val transcripts: Flow<List<Transcript>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observe(id: String): Flow<Transcript?> =
        dao.observe(id).map { row -> row?.toDomain() }

    override suspend fun add(transcript: Transcript) {
        dao.upsert(transcript.toEntity())
    }

    override suspend fun markState(id: String, state: SyncState) {
        dao.updateState(id, state)
    }

    override suspend fun applyRemote(
        id: String,
        text: String,
        engineId: String,
        latencyMs: Long,
        bytesUp: Long,
        bytesDown: Long,
    ) {
        dao.applyRemote(
            id = id,
            text = text,
            engineId = engineId,
            latencyMs = latencyMs,
            bytesUp = bytesUp,
            bytesDown = bytesDown,
            state = SyncState.ENHANCED,
            syncedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun delete(id: String) {
        // The foreign key cascade removes the transcript's queued job.
        dao.deleteById(id)
    }
}
