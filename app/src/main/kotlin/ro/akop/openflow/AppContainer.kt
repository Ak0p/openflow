package ro.akop.openflow

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import ro.akop.openflow.core.audio.AudioRecorder
import ro.akop.openflow.core.data.TranscriptRepository
import ro.akop.openflow.core.post.NoOpTextPostProcessor
import ro.akop.openflow.core.post.RuleBasedTextPostProcessor
import ro.akop.openflow.core.post.TextPostProcessor
import ro.akop.openflow.core.stt.FakeEngine
import ro.akop.openflow.core.stt.TranscriptionEngine
import ro.akop.openflow.core.stt.remote.RemoteTranscriber
import ro.akop.openflow.core.stt.whisper.ModelStore
import ro.akop.openflow.core.stt.whisper.WhisperEngine
import ro.akop.openflow.core.stt.whisper.WhisperTiny
import ro.akop.openflow.data.AppSettings
import ro.akop.openflow.data.EngineChoice
import ro.akop.openflow.data.local.OpenFlowDatabase
import ro.akop.openflow.data.remote.RemoteTier
import ro.akop.openflow.data.repository.RoomTranscriptRepository
import ro.akop.openflow.device.AndroidDeviceSnapshot
import ro.akop.openflow.sync.SyncNotifier
import ro.akop.openflow.sync.SyncScheduler
import java.io.File

/**
 * Manual dependency container. Small on purpose: the demo has one screen graph and
 * no need for a DI framework yet (Hilt lands in M3).
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val database = OpenFlowDatabase.create(appContext)

    val settings = AppSettings(database.settingsDao(), appScope)

    val transcripts: TranscriptRepository = RoomTranscriptRepository(database.transcriptDao())

    val syncJobs = database.syncJobDao()

    val notifier = SyncNotifier(appContext)

    val deviceState = AndroidDeviceSnapshot(appContext)

    val syncScheduler by lazy { SyncScheduler(appContext, transcripts, syncJobs) }

    val demoEngine: TranscriptionEngine = FakeEngine()

    val modelStore = ModelStore(File(appContext.filesDir, "models"))

    /** Real on-device engine; reports `isReady() == false` until the model is downloaded. */
    val localEngine: TranscriptionEngine =
        WhisperEngine(modelDir = modelStore.directoryFor(WhisperTiny.model))

    val recorder = AudioRecorder()

    /** Cloud tier. The base URL comes from `OPENFLOW_REMOTE_BASE_URL` at build time. */
    val remoteTranscriber: RemoteTranscriber =
        RemoteTier.create(BuildConfig.REMOTE_BASE_URL, BuildConfig.REMOTE_API_KEY)

    val recordingsDir: File = File(appContext.filesDir, "recordings")

    private val ruleBasedPostProcessor = RuleBasedTextPostProcessor()
    private val noOpPostProcessor = NoOpTextPostProcessor()

    fun engine(choice: EngineChoice = settings.engineChoice.value): TranscriptionEngine =
        when (choice) {
            EngineChoice.DEMO -> demoEngine
            EngineChoice.ON_DEVICE -> localEngine
        }

    fun isEngineAvailable(choice: EngineChoice): Boolean = when (choice) {
        EngineChoice.DEMO -> true
        EngineChoice.ON_DEVICE -> modelStore.isComplete(WhisperTiny.model)
    }

    fun postProcessor(): TextPostProcessor =
        if (settings.postProcessing.value) ruleBasedPostProcessor else noOpPostProcessor
}
