package ro.akop.openflow.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [TranscriptEntity::class, SyncJobEntity::class, SettingEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(OpenFlowConverters::class)
abstract class OpenFlowDatabase : RoomDatabase() {

    abstract fun transcriptDao(): TranscriptDao

    abstract fun syncJobDao(): SyncJobDao

    abstract fun settingsDao(): SettingsDao

    companion object {
        const val NAME = "openflow.db"

        fun create(context: Context): OpenFlowDatabase =
            Room.databaseBuilder(context, OpenFlowDatabase::class.java, NAME).build()
    }
}
