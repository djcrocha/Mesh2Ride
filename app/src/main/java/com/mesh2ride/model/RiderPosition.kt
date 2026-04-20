package com.mesh2ride.model

/**
 * Represents a rider's position received from the Meshtastic mesh network.
 */
data class RiderPosition(
    val nodeId: String,
    val shortName: String,
    val longName: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Int = 0,
    val speed: Float = 0f,
    val heading: Int = 0,
    val lastSeen: Long = System.currentTimeMillis(),
    val batteryLevel: Int? = null,
    val snr: Float? = null,
    val satsInView: Int? = null,
    val precision: Int? = null, // HDOP/accuracy
    val timestamp: Long? = null,
    val isOnActiveChannel: Boolean = true,
    val color: Int = 0xFFFF6B35.toInt(), // Default to theme orange
) {
    val isValid: Boolean
        get() = nodeId.isNotBlank() && (latitude != 0.0 || longitude != 0.0)

    /**
     * Check if position is stale (no update within timeout).
     */
    fun isStale(timeoutMs: Long): Boolean {
        return System.currentTimeMillis() - lastSeen > timeoutMs
    }

    /**
     * Speed in km/h (Meshtastic provides m/s).
     */
    val speedKmh: Float
        get() = speed * 3.6f
}
