package com.mesh2ride.model

/**
 * A step in the connection startup sequence, shown to the user as verbose feedback.
 */
data class ConnectionStep(
    val label: String,
    val status: StepStatus = StepStatus.PENDING,
)

enum class StepStatus {
    PENDING,
    IN_PROGRESS,
    SUCCESS,
    FAILED,
}
