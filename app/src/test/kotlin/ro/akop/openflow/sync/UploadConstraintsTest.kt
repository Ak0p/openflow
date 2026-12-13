package ro.akop.openflow.sync

import androidx.work.NetworkType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.akop.openflow.core.policy.UploadPolicy

class UploadConstraintsTest {

    @Test
    fun `unmetered waits for wi-fi and a healthy battery`() {
        val constraints = UploadPolicy.WHEN_UNMETERED.toConstraints()

        assertEquals(NetworkType.UNMETERED, constraints.requiredNetworkType)
        assertTrue(constraints.requiresBatteryNotLow())
        assertFalse(constraints.requiresCharging())
    }

    @Test
    fun `charging needs a network and power`() {
        val constraints = UploadPolicy.WHEN_CHARGING.toConstraints()

        assertEquals(NetworkType.CONNECTED, constraints.requiredNetworkType)
        assertTrue(constraints.requiresCharging())
    }

    @Test
    fun `any network has no extra requirements`() {
        val constraints = UploadPolicy.ANY_NETWORK.toConstraints()

        assertEquals(NetworkType.CONNECTED, constraints.requiredNetworkType)
        assertFalse(constraints.requiresCharging())
        assertFalse(constraints.requiresBatteryNotLow())
    }
}
