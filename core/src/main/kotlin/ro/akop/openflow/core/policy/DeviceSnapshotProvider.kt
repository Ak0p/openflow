package ro.akop.openflow.core.policy

/** Supplies the state the policy reads. An interface so tests can replay a snapshot. */
fun interface DeviceSnapshotProvider {
    fun snapshot(): DeviceSnapshot
}
