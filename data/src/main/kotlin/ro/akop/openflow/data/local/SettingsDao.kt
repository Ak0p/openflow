package ro.akop.openflow.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {

    @Query("SELECT * FROM settings")
    fun observeAll(): Flow<List<SettingEntity>>

    @Query("SELECT value FROM settings WHERE key = :key")
    suspend fun get(key: String): String?

    @Upsert
    suspend fun upsert(setting: SettingEntity)
}

@Dao
interface SyncJobDao {

    @Upsert
    suspend fun upsert(job: SyncJobEntity)

    @Query("SELECT * FROM sync_jobs ORDER BY enqueuedAt")
    suspend fun all(): List<SyncJobEntity>

    @Query("SELECT * FROM sync_jobs WHERE transcriptId = :transcriptId")
    suspend fun forTranscript(transcriptId: String): List<SyncJobEntity>

    @Query("DELETE FROM sync_jobs WHERE transcriptId = :transcriptId")
    suspend fun deleteFor(transcriptId: String)
}
