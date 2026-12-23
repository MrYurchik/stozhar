package ua.stozhar.core.device

/**
 * Source of raw device measurements.
 *
 * Production code uses [AndroidDeviceProbe]; unit tests replace it with a fake
 * that returns deterministic [DeviceReadings].
 */
fun interface DeviceProbe {
    /** Reads the device characteristics. The call blocks on system queries. */
    fun read(): DeviceReadings
}
