package ro.akop.openflow.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ro.akop.openflow.core.data.SyncState

@Dao
interface TranscriptDao {

    @Query("SELECT * FROM transcripts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TranscriptEntity>>

    @Query("SELECT * FROM transcripts WHERE id = :id")
    fun observe(id: String): Flow<TranscriptEntity?>

    @Query("SELECT * FROM transcripts WHERE id = :id")
    suspend fun find(id: String): TranscriptEntity?

    @Upsert
    suspend fun upsert(transcript: TranscriptEntity)

    @Query("UPDATE transcripts SET syncState = :state WHERE id = :id")
    suspend fun updateState(id: String, state: SyncState)

    @Query(
        """
        UPDATE transcripts
        SET textRemote = :text,
            remoteEngine = :engineId,
            remoteLatencyMs = :latencyMs,
            bytesUp = :bytesUp,
            bytesDown = :bytesDown,
            syncState = :state,
            syncedAt = :syncedAt
        WHERE id = :id
        """,
    )
    suspend fun applyRemote(
        id: String,
        text: String,
        engineId: String,
        latencyMs: Long,
        bytesUp: Long,
        bytesDown: Long,
        state: SyncState,
        syncedAt: Long,
    )

    @Query("DELETE FROM transcripts WHERE id = :id")
    suspend fun deleteById(id: String)
}
