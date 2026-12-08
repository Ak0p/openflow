package ro.akop.openflow

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager
import ro.akop.openflow.sync.OpenFlowWorkerFactory

class OpenFlowApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // The default initializer is removed in the manifest, so WorkManager is created here,
        // after the container exists, and workers can be built with real dependencies.
        runCatching {
            WorkManager.initialize(
                this,
                Configuration.Builder()
                    .setWorkerFactory(OpenFlowWorkerFactory(container))
                    .build(),
            )
        }
    }
}
