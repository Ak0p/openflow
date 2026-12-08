package ro.akop.openflow.sync

import ro.akop.openflow.core.policy.UploadPolicy

/**
 * What the recording flow needs from the sync layer. The WorkManager implementation is
 * [SyncScheduler]; tests use a fake that records what would have been queued.
 */
interface SyncQueue {
    suspend fun enqueue(transcriptId: String, policy: UploadPolicy)

    suspend fun retry(transcriptId: String)

    fun cancel(transcriptId: String)
}
