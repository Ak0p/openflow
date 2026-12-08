package ro.akop.openflow.feature.record

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ro.akop.openflow.core.data.InMemoryTranscriptRepository
import ro.akop.openflow.core.data.SyncState
import ro.akop.openflow.core.policy.DeviceSnapshot
import ro.akop.openflow.core.policy.DeviceSnapshotProvider
import ro.akop.openflow.core.policy.NetworkKind
import ro.akop.openflow.core.policy.Placement
import ro.akop.openflow.core.policy.ThermalLevel
import ro.akop.openflow.core.policy.UploadPolicy
import ro.akop.openflow.core.post.RuleBasedTextPostProcessor
import ro.akop.openflow.core.stt.FakeEngine
import ro.akop.openflow.core.stt.PcmAudio
import ro.akop.openflow.sync.SyncQueue
import ro.akop.openflow.testing.MainDispatcherRule
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class RecordViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val oneSecondOfAudio = PcmAudio(ShortArray(16_000) { 1_200 }, 16_000)

    private val syncQueue = FakeSyncQueue()

    private val wifiAndPower = DeviceSnapshotProvider {
        DeviceSnapshot(
            network = NetworkKind.WIFI,
            batteryPercent = 80,
            charging = true,
            thermal = ThermalLevel.NOMINAL,
        )
    }

    @Test
    fun `saves a transcript and queues the refinement`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = InMemoryTranscriptRepository()
        val viewModel = viewModel(repository, oneSecondOfAudio)

        viewModel.start()
        advanceUntilIdle()
        assertEquals(RecordPhase.Recording, viewModel.state.value.phase)

        viewModel.stop()
        advanceUntilIdle()

        assertEquals("transcript-1", viewModel.saved.first())
        val transcript = repository.transcripts.first().single()
        assertEquals("Hello world.", transcript.text)
        assertEquals(1_000L, transcript.durationMs)
        assertEquals("fake", transcript.engineId)
        assertEquals(SyncState.QUEUED, transcript.syncState)
        assertNull(transcript.refinedText)
        assertNotNull(transcript.audioPath)
        assertTrue(File(transcript.audioPath!!).exists())
        assertEquals(listOf("transcript-1"), syncQueue.enqueued.map { it.first })
        assertEquals(UploadPolicy.WHEN_UNMETERED, syncQueue.enqueued.single().second)
    }

    @Test
    fun `on-device only keeps the transcript local and queues nothing`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = InMemoryTranscriptRepository()
            val viewModel = viewModel(repository, oneSecondOfAudio, Placement.LOCAL_ONLY)

            viewModel.start()
            advanceUntilIdle()
            viewModel.stop()
            advanceUntilIdle()

            val transcript = repository.transcripts.first().single()
            assertEquals(SyncState.LOCAL_ONLY, transcript.syncState)
            assertTrue(syncQueue.enqueued.isEmpty())
        }

    @Test
    fun `rejects recordings that are too short`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = InMemoryTranscriptRepository()
        val viewModel = viewModel(repository, PcmAudio(ShortArray(64), 16_000))

        viewModel.start()
        advanceUntilIdle()
        viewModel.stop()
        advanceUntilIdle()

        assertEquals(RecordPhase.Failed, viewModel.state.value.phase)
        assertTrue(repository.transcripts.first().isEmpty())
        assertTrue(syncQueue.enqueued.isEmpty())
    }

    private fun viewModel(
        repository: InMemoryTranscriptRepository,
        audio: PcmAudio,
        placement: Placement = Placement.AUTOMATIC,
    ): RecordViewModel {
        val recordingsDir = Files.createTempDirectory("openflow-recordings").toFile()
        return RecordViewModel(
            recorder = FakeRecorder(audio),
            engine = FakeEngine(response = "hello world", latencyMs = 0),
            repository = repository,
            postProcessor = RuleBasedTextPostProcessor(),
            recordingsDir = recordingsDir,
            deviceState = wifiAndPower,
            syncScheduler = syncQueue,
            placement = placement,
            localEngineIsDemo = false,
            language = "en",
            ioDispatcher = mainDispatcherRule.dispatcher,
            clock = { 1_000L },
            newId = { "transcript-1" },
        )
    }
}

private class FakeSyncQueue : SyncQueue {
    val enqueued = mutableListOf<Pair<String, UploadPolicy>>()
    val retried = mutableListOf<String>()

    override suspend fun enqueue(transcriptId: String, policy: UploadPolicy) {
        enqueued += transcriptId to policy
    }

    override suspend fun retry(transcriptId: String) {
        retried += transcriptId
    }

    override fun cancel(transcriptId: String) = Unit
}
