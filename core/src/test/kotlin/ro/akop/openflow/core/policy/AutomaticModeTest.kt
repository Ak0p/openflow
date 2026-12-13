package ro.akop.openflow.core.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticModeTest {

    @Test
    fun `local only wins over every other condition`() {
        val decision = AutomaticMode.decide(
            device = device(network = NetworkKind.WIFI, charging = true),
            recording = recording(language = "ro"),
            placement = Placement.LOCAL_ONLY,
        )

        assertTrue(decision.runLocal)
        assertEquals(UploadPolicy.NEVER, decision.upload)
    }

    @Test
    fun `offline keeps the draft and waits for wi-fi`() {
        val decision = AutomaticMode.decide(
            device = device(network = NetworkKind.NONE),
            recording = recording(),
            placement = Placement.AUTOMATIC,
        )

        assertTrue(decision.runLocal)
        assertEquals(UploadPolicy.WHEN_UNMETERED, decision.upload)
        assertTrue(decision.reason.contains("Offline"))
    }

    @Test
    fun `low battery defers the upload until charging`() {
        val decision = AutomaticMode.decide(
            device = device(battery = 9, charging = false),
            recording = recording(),
            placement = Placement.AUTOMATIC,
        )

        assertTrue(decision.runLocal)
        assertEquals(UploadPolicy.WHEN_CHARGING, decision.upload)
    }

    @Test
    fun `low battery while charging falls through to the default`() {
        val decision = AutomaticMode.decide(
            device = device(battery = 9, charging = true),
            recording = recording(),
            placement = Placement.AUTOMATIC,
        )

        assertEquals(UploadPolicy.WHEN_UNMETERED, decision.upload)
    }

    @Test
    fun `hot phone on wi-fi skips local inference`() {
        val decision = AutomaticMode.decide(
            device = device(thermal = ThermalLevel.SEVERE, network = NetworkKind.WIFI),
            recording = recording(),
            placement = Placement.AUTOMATIC,
        )

        assertFalse(decision.runLocal)
        assertEquals(UploadPolicy.ANY_NETWORK, decision.upload)
    }

    @Test
    fun `hot phone on cellular still transcribes locally`() {
        val decision = AutomaticMode.decide(
            device = device(thermal = ThermalLevel.SEVERE, network = NetworkKind.CELLULAR),
            recording = recording(),
            placement = Placement.AUTOMATIC,
        )

        assertTrue(decision.runLocal)
        assertEquals(UploadPolicy.WHEN_CHARGING, decision.upload)
    }

    @Test
    fun `romanian on wi-fi and power is refined immediately`() {
        val decision = AutomaticMode.decide(
            device = device(network = NetworkKind.WIFI, charging = true),
            recording = recording(language = "ro"),
            placement = Placement.AUTOMATIC,
        )

        assertTrue(decision.runLocal)
        assertEquals(UploadPolicy.ANY_NETWORK, decision.upload)
        assertTrue(decision.reason.contains("quality"))
    }

    @Test
    fun `romanian without charging waits for wi-fi`() {
        val decision = AutomaticMode.decide(
            device = device(network = NetworkKind.WIFI, charging = false),
            recording = recording(language = "ro"),
            placement = Placement.AUTOMATIC,
        )

        assertEquals(UploadPolicy.WHEN_UNMETERED, decision.upload)
    }

    @Test
    fun `long dictation on wi-fi is refined`() {
        val decision = AutomaticMode.decide(
            device = device(network = NetworkKind.WIFI, charging = false),
            recording = recording(durationMs = AutomaticMode.LONG_RECORDING_MS + 1),
            placement = Placement.AUTOMATIC,
        )

        assertEquals(UploadPolicy.ANY_NETWORK, decision.upload)
    }

    @Test
    fun `cellular defers the upload`() {
        val decision = AutomaticMode.decide(
            device = device(network = NetworkKind.CELLULAR),
            recording = recording(),
            placement = Placement.AUTOMATIC,
        )

        assertEquals(UploadPolicy.WHEN_CHARGING, decision.upload)
    }

    @Test
    fun `a plain wi-fi dictation waits for an unmetered network`() {
        val decision = AutomaticMode.decide(
            device = device(network = NetworkKind.WIFI, charging = false),
            recording = recording(language = "en", durationMs = 4_000),
            placement = Placement.AUTOMATIC,
        )

        assertTrue(decision.runLocal)
        assertEquals(UploadPolicy.WHEN_UNMETERED, decision.upload)
    }

    @Test
    fun `cloud only skips local inference when online`() {
        val decision = AutomaticMode.decide(
            device = device(network = NetworkKind.WIFI),
            recording = recording(),
            placement = Placement.CLOUD_ONLY,
        )

        assertFalse(decision.runLocal)
        assertEquals(UploadPolicy.ANY_NETWORK, decision.upload)
    }

    @Test
    fun `cloud only falls back to a local draft while offline`() {
        val decision = AutomaticMode.decide(
            device = device(network = NetworkKind.NONE),
            recording = recording(),
            placement = Placement.CLOUD_ONLY,
        )

        assertTrue(decision.runLocal)
        assertEquals(UploadPolicy.WHEN_UNMETERED, decision.upload)
        assertTrue(decision.reason.contains("offline"))
    }

    private fun device(
        network: NetworkKind = NetworkKind.WIFI,
        battery: Int = 80,
        charging: Boolean = true,
        thermal: ThermalLevel = ThermalLevel.NOMINAL,
    ) = DeviceSnapshot(
        network = network,
        batteryPercent = battery,
        charging = charging,
        thermal = thermal,
    )

    private fun recording(
        durationMs: Long = 5_000,
        language: String? = "en",
    ) = RecordingFacts(durationMs = durationMs, language = language)
}
