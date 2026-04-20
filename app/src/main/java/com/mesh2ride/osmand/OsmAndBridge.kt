package com.mesh2ride.osmand

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import com.mesh2ride.model.AppSettings
import com.mesh2ride.model.RiderPosition
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import net.osmand.aidlapi.IOsmAndAidlInterface
import net.osmand.aidlapi.maplayer.AMapLayer
import net.osmand.aidlapi.maplayer.AddMapLayerParams
import net.osmand.aidlapi.maplayer.RemoveMapLayerParams
import net.osmand.aidlapi.maplayer.point.AMapPoint
import net.osmand.aidlapi.maplayer.point.RemoveMapPointParams
import net.osmand.aidlapi.maplayer.point.UpdateMapPointParams
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import net.osmand.aidlapi.map.ALatLon
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bridge between Mesh2Ride and OsmAnd.
 * Uses OsmAnd AIDL API to manage a map layer showing rider positions.
 */
@Singleton
class OsmAndBridge @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        private const val TAG = "Mesh2Ride:OsmAnd"
        private const val LAYER_ID = "mesh2ride_riders_v5"
        private const val LAYER_NAME = "Mesh2Ride Riders"
        private const val LAYER_DESCRIPTION = "Group ride positions via Meshtastic"
        private const val MAP_LAYER_Z_ORDER = 5.5f
    }

    private var osmAndApi: IOsmAndAidlInterface? = null
    private var isBound = false
    private var currentPackage: String = AppSettings.OSMAND_PLUS_PACKAGE

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    /**
     * Colors for rider markers. Cycles through these for different riders.
     */
    private val riderColors = listOf(
        0xFFFF6B35.toInt(), // Orange
        0xFF4ECDC4.toInt(), // Teal
        0xFFFF1744.toInt(), // Red
        0xFF00E676.toInt(), // Green
        0xFF448AFF.toInt(), // Blue
        0xFFE040FB.toInt(), // Purple
        0xFFFFD600.toInt(), // Yellow
        0xFF00BCD4.toInt(), // Cyan
    )

    private val riderColorMap = mutableMapOf<String, Int>()
    private var colorIndex = 0

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.i(TAG, "Bound to OsmAnd service")
            osmAndApi = IOsmAndAidlInterface.Stub.asInterface(service)
            isBound = true
            _isConnected.value = true
            // Always remove and recreate to ensure settings (like isImagePoints) take effect
            try {
                osmAndApi?.removeMapLayer(RemoveMapLayerParams(LAYER_ID))
            } catch (_: Exception) {}
            createMapLayer()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.w(TAG, "OsmAnd service disconnected")
            osmAndApi = null
            isBound = false
            _isConnected.value = false
        }
    }

    /**
     * Connect to OsmAnd AIDL service.
     */
    fun connect(osmandPackage: String = AppSettings.OSMAND_PLUS_PACKAGE) {
        currentPackage = osmandPackage
        Log.i(TAG, "Connecting to OsmAnd ($osmandPackage)...")

        // Use V2 as primary, then fallback to V1 if needed. 
        // V3 doesn't seem to be exported by the app yet despite the library naming.
        val intent = Intent("net.osmand.aidl.OsmandAidlServiceV2").apply {
            setPackage(osmandPackage)
        }

        try {
            var bound = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            if (!bound) {
                Log.w(TAG, "Failed V2 bind, trying V1 fallback...")
                intent.action = "net.osmand.aidl.OsmandAidlService"
                bound = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            }
            
            if (!bound) {
                Log.e(TAG, "Failed to bind to OsmAnd (V1 and V2 failed).")
                _isConnected.value = false
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Cannot bind to OsmAnd service", e)
            _isConnected.value = false
        }
    }

    /**
     * Disconnect from OsmAnd and remove the map layer.
     */
    fun disconnect() {
        Log.i(TAG, "Disconnecting from OsmAnd")
        removeMapLayer()

        if (isBound) {
            try {
                context.unbindService(serviceConnection)
            } catch (_: IllegalArgumentException) {
                // Not bound
            }
            isBound = false
        }

        osmAndApi = null
        _isConnected.value = false
        riderColorMap.clear()
        activeLayerNodes.clear()
        colorIndex = 0
    }

    /**
     * Create the map layer for displaying rider positions.
     */
    private fun createMapLayer() {
        try {
            val layer = AMapLayer(LAYER_ID, "LoRa Rider Status", MAP_LAYER_Z_ORDER, null)
            layer.isImagePoints = true // Enable "New Style" bubbles to allow images inside
            osmAndApi?.addMapLayer(AddMapLayerParams(layer))
            Log.i(TAG, "Created map layer: $LAYER_NAME")
        } catch (e: Exception) {
            Log.e(TAG, "Error creating map layer", e)
        }
    }

    /**
     * Remove the map layer.
     */
    private fun removeMapLayer() {
        try {
            osmAndApi?.removeMapLayer(RemoveMapLayerParams(LAYER_ID))
            Log.i(TAG, "Removed map layer: $LAYER_NAME")
        } catch (e: Exception) {
            Log.e(TAG, "Error removing map layer", e)
        }
    }

    /**
     * Keep track of node IDs currently on the map so we can remove ghosts.
     */
    private val activeLayerNodes = mutableSetOf<String>()

    /**
     * Update all rider positions on the OsmAnd map.
     */
    fun updateRiders(riders: Map<String, RiderPosition>, showSpeed: Boolean, showHeading: Boolean) {
        val api = osmAndApi ?: return
        
        // Find nodes that are on the map but no longer in the service's riders list
        val currentKeys = riders.keys
        val ghosts = activeLayerNodes.filter { it !in currentKeys }
        for (ghost in ghosts) {
            removeRider(ghost)
        }

        for ((nodeId, rider) in riders) {
            // Remove riders from the map ONLY if they are not on the active channel
            // or if they have absolutely no GPS coordinates to place them anywhere.
            if (!rider.isOnActiveChannel || (!rider.isValid && rider.latitude == 0.0 && rider.longitude == 0.0)) {
                removeRider(nodeId)
                continue
            }

            // Riders without valid current GPS data but who have previous coordinates (latitude != 0)
            // will just stay where they were last seen.
            val isOffline = rider.isStale(30 * 60 * 1000L) // 30 minutes threshold
            
            // Build a dynamic display name for the map label
            val nameParts = mutableListOf(rider.shortName)
            if (showSpeed) {
                nameParts.add("%.0f km/h".format(rider.speedKmh))
            }
            if (showHeading) {
                nameParts.add("${rider.heading}°")
            }
            if (isOffline) {
                nameParts.add("(Off)")
            }
            val displayName = nameParts.joinToString(" | ")

            val details = buildRiderDetails(rider)
            val avatarUri = generateAvatarUri(rider)

            // Construct MapPoint parameters including native Speed and Bearing
            val pointParams = mutableMapOf<String, String>()
            if (avatarUri != null) {
                pointParams["point_image_uri_param"] = avatarUri.toString()
            }
            if (showSpeed && rider.isValid) {
                pointParams["point_speed_param"] = rider.speed.toString() // Pass m/s natively
            }
            if (showHeading && rider.isValid) {
                pointParams["point_bearing_param"] = rider.heading.toString() // Pass degrees natively
            }

            try {
                val point = AMapPoint(
                    nodeId,
                    displayName,
                    "Piloto: ${rider.longName}",
                    "transport", // Using transport for better visibility of names
                    LAYER_ID,
                    rider.color,
                    ALatLon(rider.latitude, rider.longitude),
                    details,
                    pointParams
                )
                api.updateMapPoint(UpdateMapPointParams(LAYER_ID, point, false))
                activeLayerNodes.add(nodeId)
            } catch (e: Exception) {
                Log.e(TAG, "Error updating rider $nodeId on map", e)
            }
        }
    }

    /**
     * Remove a rider from the map.
     */
    fun removeRider(nodeId: String) {
        try {
            osmAndApi?.removeMapPoint(RemoveMapPointParams(LAYER_ID, nodeId))
            activeLayerNodes.remove(nodeId)
        } catch (e: Exception) {
            Log.e(TAG, "Error removing rider $nodeId from map", e)
        }
    }

    /**
     * Launch OsmAnd and center on a specific position.
     */
    fun navigateToPosition(lat: Double, lon: Double, zoom: Int = 15) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setPackage(currentPackage)
            data = android.net.Uri.parse(
                "osmand.api://navigate?lat=$lat&lon=$lon&z=$zoom&profile=motorcycle"
            )
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error launching OsmAnd", e)
        }
    }

    /**
     * Show the OsmAnd map centered on a position.
     */
    fun showMap(lat: Double, lon: Double, zoom: Int = 14) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setPackage(currentPackage)
            data = android.net.Uri.parse(
                "osmand.api://show_location?lat=$lat&lon=$lon&z=$zoom"
            )
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error showing OsmAnd map", e)
        }
    }

    private fun generateAvatarUri(rider: RiderPosition): Uri? {
        try {
            val size = 100
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            
            // Draw circle background
            paint.color = 0xFF000000.toInt() or (0xFFFFFF and rider.color) // Ensure full alpha
            paint.style = Paint.Style.FILL
            canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2f, paint)

            // Draw white border
            paint.color = 0xFFFFFFFF.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 4f
            canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2f, paint)

            // Draw initials (up to 4 characters)
            val initials = rider.shortName.take(4).uppercase()
            paint.style = Paint.Style.FILL
            paint.typeface = Typeface.DEFAULT_BOLD
            
            // Adjust text size based on length
            paint.textSize = if (initials.length <= 2) 40f else 30f
            
            paint.textAlign = Paint.Align.CENTER
            
            val textBounds = Rect()
            paint.getTextBounds(initials, 0, initials.length, textBounds)
            val yPos = (canvas.height / 2f) - ((paint.descent() + paint.ascent()) / 2f)
            canvas.drawText(initials, size / 2f, yPos, paint)

            // Save to cache
            val avatarsDir = File(context.cacheDir, "avatars")
            if (!avatarsDir.exists()) {
                avatarsDir.mkdirs()
            }
            val imageFile = File(avatarsDir, "rider_${rider.nodeId}.png")
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            // Get content URI
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, imageFile)
            
            // Grant read permission to OsmAnd
            context.grantUriPermission(currentPackage, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            return uri
            
        } catch (e: Exception) {
            Log.e(TAG, "Error generating avatar for ${rider.nodeId}", e)
            return null
        }
    }

    private fun buildRiderDetails(rider: RiderPosition): List<String> {
        val details = mutableListOf<String>()
        details.add("📡 LO-RA DATA") // Custom header inside the details list

        rider.batteryLevel?.let {
            details.add("Battery: $it%")
        }

        rider.altitude.let {
            if (it > 0) details.add("Altitude: ${it}m")
        }

        rider.snr?.let {
            details.add("SNR: %.1f dB".format(it))
        }

        rider.satsInView?.let {
            if (it > 0) details.add("Satellites: $it")
        }

        rider.precision?.let {
            if (it > 0) details.add("Precision: ${it}m")
        }

        val ageSeconds = (System.currentTimeMillis() - rider.lastSeen) / 1000
        when {
            ageSeconds < 60 -> details.add("Last seen: ${ageSeconds}s ago")
            ageSeconds < 3600 -> details.add("Last seen: ${ageSeconds / 60}m ago")
            else -> details.add("Last seen: ${ageSeconds / 3600}h ago")
        }

        return details
    }
}
