package ro.akop.openflow.device

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import ro.akop.openflow.core.policy.DeviceSnapshot
import ro.akop.openflow.core.policy.DeviceSnapshotProvider
import ro.akop.openflow.core.policy.NetworkKind
import ro.akop.openflow.core.policy.ThermalLevel

/**
 * Reads the phone's state once per dictation. Kept behind a small class so the policy stays pure
 * and the snapshot can be replayed from stored values when explaining a decision.
 */
class AndroidDeviceSnapshot(private val context: Context) : DeviceSnapshotProvider {

    override fun snapshot(): DeviceSnapshot {
        val battery = context.getSystemService(BatteryManager::class.java)
        val percent = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1

        return DeviceSnapshot(
            network = networkKind(),
            batteryPercent = if (percent in 0..100) percent else 50,
            charging = battery?.isCharging ?: false,
            thermal = thermalLevel(),
        )
    }

    private fun networkKind(): NetworkKind {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return NetworkKind.NONE
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return NetworkKind.NONE

        return when {
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> NetworkKind.NONE
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) -> NetworkKind.WIFI
            else -> NetworkKind.CELLULAR
        }
    }

    private fun thermalLevel(): ThermalLevel {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return ThermalLevel.NOMINAL

        val power = context.getSystemService(PowerManager::class.java) ?: return ThermalLevel.NOMINAL
        return when (power.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NOMINAL
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
            PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
            else -> ThermalLevel.CRITICAL
        }
    }
}
