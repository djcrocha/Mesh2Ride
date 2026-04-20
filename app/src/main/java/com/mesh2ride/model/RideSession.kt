package com.mesh2ride.model

/**
 * Represents the state of a ride session.
 */
data class RideSession(
    val state: RideState = RideState.IDLE,
    val riders: Map<String, RiderPosition> = emptyMap(),
    val startTime: Long? = null,
    val meshtasticConnected: Boolean = false,
    val osmandConnected: Boolean = false,
    val errorMessage: String? = null,
    val myNodeName: String? = null,
    val connectionSteps: List<ConnectionStep> = emptyList(),
) {
    val riderCount: Int get() = activeRiders.size
    val activeRiders: List<RiderPosition>
        get() = riders.values.filter { it.isOnActiveChannel }.sortedBy { it.shortName }

    val durationMs: Long
        get() = if (startTime != null) System.currentTimeMillis() - startTime else 0L
}

enum class RideState {
    IDLE,
    CONNECTING,
    RECOVERING,
    ACTIVE,
    ERROR
}
