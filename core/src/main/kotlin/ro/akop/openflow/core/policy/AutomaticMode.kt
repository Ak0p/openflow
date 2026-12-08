package ro.akop.openflow.core.policy

enum class NetworkKind {
    NONE,
    CELLULAR,
    WIFI,
}

enum class ThermalLevel {
    NOMINAL,
    LIGHT,
    MODERATE,
    SEVERE,
    CRITICAL,
}

/**
 * The WorkManager constraint the policy asks for.
 *
 * - [NEVER] the audio is not queued at all.
 * - [WHEN_UNMETERED] Wi-Fi (unmetered) and the battery is not low.
 * - [WHEN_CHARGING] any connection, but only while charging.
 * - [ANY_NETWORK] any connection; used when the trade is already decided (hot phone, long clip,
 *   or the user is on Wi-Fi and power).
 */
enum class UploadPolicy {
    NEVER,
    WHEN_UNMETERED,
    WHEN_CHARGING,
    ANY_NETWORK,
}

data class DeviceSnapshot(
    val network: NetworkKind,
    val batteryPercent: Int,
    val charging: Boolean,
    val thermal: ThermalLevel,
)

data class RecordingFacts(
    val durationMs: Long,
    val language: String?,
)

data class RoutingDecision(
    val runLocal: Boolean,
    val upload: UploadPolicy,
    val reason: String,
)

/**
 * Automatic mode: the rule table that decides whether a dictation is refined in the cloud.
 *
 * Pure Kotlin on purpose — every row is a unit test, and the same decision can be replayed from a
 * stored snapshot when explaining the app at the defence.
 */
object AutomaticMode {

    const val LOW_BATTERY_PERCENT = 15
    const val LONG_RECORDING_MS = 45_000L

    /** Whisper tiny is weak on these; the cloud earns its latency and bandwidth. */
    val CLOUD_PREFERRED_LANGUAGES = setOf("ro")

    fun decide(
        device: DeviceSnapshot,
        recording: RecordingFacts,
        placement: Placement,
    ): RoutingDecision {
        if (placement == Placement.LOCAL_ONLY) {
            return RoutingDecision(
                runLocal = true,
                upload = UploadPolicy.NEVER,
                reason = "On-device only",
            )
        }

        if (placement == Placement.CLOUD_ONLY) {
            return if (device.network == NetworkKind.NONE) {
                RoutingDecision(
                    runLocal = true,
                    upload = UploadPolicy.WHEN_UNMETERED,
                    reason = "Cloud only, but offline — local draft, upload when connected",
                )
            } else {
                RoutingDecision(
                    runLocal = false,
                    upload = UploadPolicy.ANY_NETWORK,
                    reason = "Cloud only",
                )
            }
        }

        if (device.network == NetworkKind.NONE) {
            return RoutingDecision(
                runLocal = true,
                upload = UploadPolicy.WHEN_UNMETERED,
                reason = "Offline — the upload waits for Wi-Fi",
            )
        }

        if (device.batteryPercent < LOW_BATTERY_PERCENT && !device.charging) {
            return RoutingDecision(
                runLocal = true,
                upload = UploadPolicy.WHEN_CHARGING,
                reason = "Low battery — upload while charging",
            )
        }

        if (device.thermal >= ThermalLevel.SEVERE && device.network == NetworkKind.WIFI) {
            return RoutingDecision(
                runLocal = false,
                upload = UploadPolicy.ANY_NETWORK,
                reason = "Device is hot — offloaded to the cloud",
            )
        }

        val cloudPreferredLanguage = recording.language in CLOUD_PREFERRED_LANGUAGES
        if (cloudPreferredLanguage && device.network == NetworkKind.WIFI && device.charging) {
            return RoutingDecision(
                runLocal = true,
                upload = UploadPolicy.ANY_NETWORK,
                reason = "Best quality on Wi-Fi and power",
            )
        }

        if (recording.durationMs > LONG_RECORDING_MS && device.network == NetworkKind.WIFI) {
            return RoutingDecision(
                runLocal = true,
                upload = UploadPolicy.ANY_NETWORK,
                reason = "Long dictation — refinement queued",
            )
        }

        if (device.network == NetworkKind.CELLULAR) {
            return RoutingDecision(
                runLocal = true,
                upload = UploadPolicy.WHEN_CHARGING,
                reason = "Mobile data is metered — upload while charging",
            )
        }

        return RoutingDecision(
            runLocal = true,
            upload = UploadPolicy.WHEN_UNMETERED,
            reason = "Waiting for Wi-Fi",
        )
    }
}
