package ro.akop.openflow.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import ro.akop.openflow.AppContainer
import ro.akop.openflow.core.data.SyncState
import ro.akop.openflow.core.stt.remote.RemoteFailure
import ro.akop.openflow.data.local.SyncJobState
import java.io.File

/**
 * Uploads one recording to the cloud tier and writes the result back through the repository.
 *
 * Retry policy: network and 5xx failures are retried with exponential backoff (up to
 * [MAX_ATTEMPTS]); auth and 4xx failures are terminal because retrying them cannot succeed.
 */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
    private val container: AppContainer,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val transcriptId = inputData.getString(KEY_TRANSCRIPT_ID) ?: return Result.failure()

        val transcript = container.transcripts.observe(transcriptId).first()
            ?: return Result.success() // deleted while queued; nothing to upload

        val audio = transcript.audioPath?.let(::File)
        if (audio == null || !audio.isFile) {
            return finish(transcriptId, "The recording is no longer on the device")
        }

        container.transcripts.markState(transcriptId, SyncState.UPLOADING)
        markJob(transcriptId, SyncJobState.RUNNING, lastError = null)

        val result = container.remoteTranscriber.transcribe(audio, transcript.language)
        val remote = result.getOrNull()

        if (remote != null) {
            if (remote.text.isBlank()) {
                return finish(transcriptId, "The server returned an empty transcript")
            }

            container.transcripts.applyRemote(
                id = transcriptId,
                text = remote.text,
                engineId = remote.engineId,
                latencyMs = remote.latencyMs,
                bytesUp = remote.bytesUp,
                bytesDown = remote.bytesDown,
            )
            container.syncJobs.deleteFor(transcriptId)
            container.notifier.refinementReady(remote.text)
            return Result.success()
        }

        val failure = result.exceptionOrNull()
        val retryable = failure is RemoteFailure.Network || failure is RemoteFailure.ServerError

        if (retryable && runAttemptCount < MAX_ATTEMPTS) {
            container.transcripts.markState(transcriptId, SyncState.QUEUED)
            markJob(transcriptId, SyncJobState.QUEUED, failure?.message)
            return Result.retry()
        }

        return finish(transcriptId, failure?.message ?: "Refinement failed")
    }

    private suspend fun finish(transcriptId: String, error: String): Result {
        container.transcripts.markState(transcriptId, SyncState.REMOTE_FAILED)
        markJob(transcriptId, SyncJobState.FAILED, error)
        return Result.failure()
    }

    private suspend fun markJob(transcriptId: String, state: SyncJobState, lastError: String?) {
        val job = container.syncJobs.forTranscript(transcriptId).firstOrNull() ?: return
        container.syncJobs.upsert(
            job.copy(
                state = state,
                attempts = job.attempts + 1,
                lastError = lastError,
            ),
        )
    }

    companion object {
        const val KEY_TRANSCRIPT_ID = "transcript_id"
        private const val MAX_ATTEMPTS = 3
    }
}
