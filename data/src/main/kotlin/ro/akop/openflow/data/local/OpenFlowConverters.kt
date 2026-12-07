package ro.akop.openflow.data.local

import androidx.room.TypeConverter
import ro.akop.openflow.core.data.SyncState
import ro.akop.openflow.core.policy.UploadPolicy

/**
 * Stored as names, not ordinals: a reordered enum must never silently change the meaning of
 * rows that are already on disk.
 */
class OpenFlowConverters {

    @TypeConverter
    fun fromSyncState(value: SyncState): String = value.name

    @TypeConverter
    fun toSyncState(value: String): SyncState = SyncState.valueOf(value)

    @TypeConverter
    fun fromSyncJobState(value: SyncJobState): String = value.name

    @TypeConverter
    fun toSyncJobState(value: String): SyncJobState = SyncJobState.valueOf(value)

    @TypeConverter
    fun fromUploadPolicy(value: UploadPolicy): String = value.name

    @TypeConverter
    fun toUploadPolicy(value: String): UploadPolicy = UploadPolicy.valueOf(value)
}
