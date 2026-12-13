package ro.akop.openflow.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ro.akop.openflow.core.data.SyncState
import ro.akop.openflow.core.policy.UploadPolicy

@Entity(
    tableName = "transcripts",
    indices = [Index("createdAt"), Index("syncState")],
)
data class TranscriptEntity(
    @PrimaryKey val id: String,
    val textLocal: String,
    val textRemote: String?,
    val createdAt: Long,
    val durationMs: Long,
    val language: String?,
    val engineLocal: String,
    val inferenceMs: Long?,
    val audioPath: String?,
    val syncState: SyncState,
    val policyReason: String?,
    val remoteEngine: String?,
    val remoteLatencyMs: Long?,
    val bytesUp: Long,
    val bytesDown: Long,
    val syncedAt: Long?,
)

enum class SyncJobState {
    QUEUED,
    RUNNING,
    FAILED,
    DONE,
}

@Entity(
    tableName = "sync_jobs",
    foreignKeys = [
        ForeignKey(
            entity = TranscriptEntity::class,
            parentColumns = ["id"],
            childColumns = ["transcriptId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("transcriptId"), Index("state")],
)
data class SyncJobEntity(
    @PrimaryKey val id: String,
    val transcriptId: String,
    val enqueuedAt: Long,
    val attempts: Int,
    val lastError: String?,
    val uploadPolicy: UploadPolicy,
    val state: SyncJobState,
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)
