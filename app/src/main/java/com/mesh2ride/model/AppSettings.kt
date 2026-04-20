package com.mesh2ride.model

enum class ThemeMode {
    SYSTEM,
    LIGHT_HIGH_CONTRAST,
    DARK_HIGH_CONTRAST
}


/**
 * App settings persisted via DataStore.
 *
 * Note: The minimum update interval is 120 seconds to avoid
 * congesting the Meshtastic LoRa mesh network.
 */
data class AppSettings(
    val updateIntervalSeconds: Int = DEFAULT_INTERVAL_SECONDS,
    val staleTimeoutMinutes: Int = 5,
    val showSpeed: Boolean = true,
    val showHeading: Boolean = true,
    val osmandPackage: String = OSMAND_PACKAGE,
    val channelIndex: Int = ALL_CHANNELS,
    /** User-defined names for channels 0–7 */
    val channelNames: Map<Int, String> = emptyMap(),
    val isRideActive: Boolean = false,
    val activeChannelIndex: Int? = null,
    val confirmedGroupMembers: Set<String> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.DARK_HIGH_CONTRAST,
    val isLeftHanded: Boolean = false,
) {
    val updateIntervalMs: Long get() = updateIntervalSeconds * 1000L
    val staleTimeoutMs: Long get() = staleTimeoutMinutes * 60 * 1000L

    /** Get display label for a channel index */
    fun channelLabel(index: Int): String {
        val name = channelNames[index]
        return if (!name.isNullOrBlank()) "$index: $name" else "Channel $index"
    }

    companion object {
        const val OSMAND_PACKAGE = "net.osmand"
        const val OSMAND_PLUS_PACKAGE = "net.osmand.plus"

        /** Minimum 15s to prevent mesh congestion but allow debugging */
        const val MIN_INTERVAL_SECONDS = 15
        const val MAX_INTERVAL_SECONDS = 600
        const val DEFAULT_INTERVAL_SECONDS = 30
        const val DEFAULT_STALE_TIMEOUT_MINUTES = 30

        /** Channel filter: -1 = all channels, 0–7 = specific channel */
        const val ALL_CHANNELS = -1
        const val MAX_CHANNELS = 7

        val RIDER_COLORS = listOf(
            0xFFFF6B35.toInt(), // Orange
            0xFF4ECDC4.toInt(), // Teal
            0xFFFF1744.toInt(), // Red
            0xFF00E676.toInt(), // Green
            0xFF448AFF.toInt(), // Blue
            0xFFE040FB.toInt(), // Purple
            0xFFFFD600.toInt(), // Yellow
            0xFF00BCD4.toInt(), // Cyan
        )

        fun getColorForNodeId(nodeId: String): Int {
            if (nodeId.isBlank()) return RIDER_COLORS[0]
            val hash = nodeId.uppercase().hashCode()
            return RIDER_COLORS[kotlin.math.abs(hash) % RIDER_COLORS.size]
        }
    }
}

