package ro.akop.openflow.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.first
import ro.akop.openflow.core.data.SyncState
import ro.akop.openflow.core.data.TranscriptRepository
import ro.akop.openflow.core.policy.UploadPolicy
import ro.akop.openflow.data.local.SyncJobDao
import ro.akop.openflow.data.local.SyncJobEntity
import ro.akop.openflow.data.local.SyncJobState
import java.util.concurrent.TimeUnit

/**
 * Puts a transcript in the upload queue and asks WorkManager to run it when the policy's
 * constraints are satisfied. Unique work per transcript, so a retry cannot double-upload.
 */
class SyncScheduler(
    private val context: Context,
    private val transcripts: TranscriptRepository,
    private val jobs: SyncJobDao,
) : SyncQueue {

    override suspend fun enqueue(transcriptId: String, policy: UploadPolicy) {
        jobs.upsert(
            SyncJobEntity(
                id = "job-$transcriptId",
                transcriptId = transcriptId,
                enqueuedAt = System.currentTimeMillis(),
                attempts = 0,
                lastError = null,
                uploadPolicy = policy,
                state = SyncJobState.QUEUED,
            ),
        )
        transcripts.markState(transcriptId, SyncState.QUEUED)

        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(policy.toConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInputData(workDataOf(SyncWorker.KEY_TRANSCRIPT_ID to transcriptId))
            .addTag(TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName(transcriptId),
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    override suspend fun retry(transcriptId: String) {
        val job = jobs.forTranscript(transcriptId).firstOrNull()
        enqueue(transcriptId, job?.uploadPolicy ?: UploadPolicy.WHEN_UNMETERED)
    }

    override fun cancel(transcriptId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueName(transcriptId))
    }

    private fun uniqueName(transcriptId: String) = "sync-$transcriptId"

    private companion object {
        const val TAG = "openflow-sync"
    }
}
