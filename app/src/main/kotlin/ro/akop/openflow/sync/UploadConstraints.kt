package ro.akop.openflow.sync

import androidx.work.Constraints
import androidx.work.NetworkType
import ro.akop.openflow.core.policy.UploadPolicy

/**
 * Turns the policy's decision into WorkManager constraints. This is the only place where the
 * two vocabularies meet.
 */
fun UploadPolicy.toConstraints(): Constraints = when (this) {
    UploadPolicy.NEVER -> Constraints.Builder().build()

    UploadPolicy.WHEN_UNMETERED -> Constraints.Builder()
        .setRequiredNetworkType(NetworkType.UNMETERED)
        .setRequiresBatteryNotLow(true)
        .build()

    UploadPolicy.WHEN_CHARGING -> Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .setRequiresCharging(true)
        .build()

    UploadPolicy.ANY_NETWORK -> Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
}
