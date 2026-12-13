package ro.akop.openflow.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ro.akop.openflow.core.data.SyncState
import ro.akop.openflow.core.policy.UploadPolicy

/**
 * The only test that needs a device in this module: the SQL is real Android.
 * Repository mapping and policy stay on the JVM.
 */
@RunWith(AndroidJUnit4::class)
class OpenFlowDatabaseTest {

    private lateinit var database: OpenFlowDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, OpenFlowDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun roundTripsTranscriptAndAppliesRemoteText() = runTest {
        val dao = database.transcriptDao()
        dao.upsert(transcript(id = "t1", createdAt = 10))

        val stored = requireNotNull(dao.find("t1"))
        assertEquals("draft text", stored.textLocal)
        assertNull(stored.textRemote)
        assertEquals(SyncState.LOCAL_DRAFT, stored.syncState)

        dao.applyRemote(
            id = "t1",
            text = "refined text",
            engineId = "cloud-large",
            latencyMs = 840,
            bytesUp = 2_048,
            bytesDown = 512,
            state = SyncState.ENHANCED,
            syncedAt = 1_000,
        )

        val updated = requireNotNull(dao.find("t1"))
        assertEquals("draft text", updated.textLocal)
        assertEquals("refined text", updated.textRemote)
        assertEquals(SyncState.ENHANCED, updated.syncState)
        assertEquals(840L, updated.remoteLatencyMs)
        assertEquals(2_048L, updated.bytesUp)
    }

    @Test
    fun observesTranscriptsNewestFirst() = runTest {
        val dao = database.transcriptDao()
        dao.upsert(transcript(id = "older", createdAt = 1))
        dao.upsert(transcript(id = "newer", createdAt = 2))

        assertEquals(listOf("newer", "older"), dao.observeAll().first().map { it.id })
    }

    @Test
    fun deletingTranscriptCascadesToSyncJob() = runTest {
        val transcripts = database.transcriptDao()
        val jobs = database.syncJobDao()

        transcripts.upsert(transcript(id = "t1", createdAt = 1))
        jobs.upsert(
            SyncJobEntity(
                id = "job-1",
                transcriptId = "t1",
                enqueuedAt = 1,
                attempts = 0,
                lastError = null,
                uploadPolicy = UploadPolicy.WHEN_UNMETERED,
                state = SyncJobState.QUEUED,
            ),
        )

        assertEquals(1, jobs.forTranscript("t1").size)

        transcripts.deleteById("t1")

        assertTrue(jobs.forTranscript("t1").isEmpty())
    }

    @Test
    fun settingsSurviveAsKeyValueRows() = runTest {
        val dao = database.settingsDao()
        dao.upsert(SettingEntity(key = "engine", value = "ON_DEVICE"))
        dao.upsert(SettingEntity(key = "post_processing", value = "false"))

        assertEquals("ON_DEVICE", dao.get("engine"))
        assertEquals(2, dao.observeAll().first().size)
    }

    private fun transcript(id: String, createdAt: Long) = TranscriptEntity(
        id = id,
        textLocal = "draft text",
        textRemote = null,
        createdAt = createdAt,
        durationMs = 6_600,
        language = "ro",
        engineLocal = "whisper-tiny-int8",
        inferenceMs = 560,
        audioPath = "/data/user/0/ro.akop.openflow/files/recordings/$id.wav",
        syncState = SyncState.LOCAL_DRAFT,
        policyReason = "Waiting for Wi-Fi",
        remoteEngine = null,
        remoteLatencyMs = null,
        bytesUp = 0,
        bytesDown = 0,
        syncedAt = null,
    )
}
