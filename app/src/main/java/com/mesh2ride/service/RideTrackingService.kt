package com.mesh2ride.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.mesh2ride.R
import com.mesh2ride.data.SettingsRepository
import com.mesh2ride.osmand.OsmAndBridge
import com.mesh2ride.ui.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service that keeps the Meshtastic → OsmAnd bridge alive
 * even when the app is in the background.
 */
@AndroidEntryPoint
class RideTrackingService : LifecycleService() {

    companion object {
        private const val TAG = "Mesh2Ride:Service"
        private const val CHANNEL_ID = "mesh2ride_ride"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.mesh2ride.action.START"
        const val ACTION_STOP = "com.mesh2ride.action.STOP"
    }

    @Inject lateinit var meshtasticClient: MeshtasticServiceClient
    @Inject lateinit var osmAndBridge: OsmAndBridge
    @Inject lateinit var settingsRepository: SettingsRepository

    private var updateJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        when (intent?.action) {
            ACTION_START -> startRide()
            ACTION_STOP -> stopRide()
        }

        return START_STICKY
    }

    private fun startRide() {
        Log.i(TAG, "ACTION_START received - initializing service")
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification("Connecting..."),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification("Connecting..."))
        }

        lifecycleScope.launch {
            try {
                val settings = settingsRepository.settings.first()
                Log.d(TAG, "Service: connecting to Meshtastic & OsmAnd ($settings)")

                // Apply channel filter and connect to both services
                meshtasticClient.activeChannelIndex = settings.activeChannelIndex ?: settings.channelIndex
                meshtasticClient.connect()
                osmAndBridge.connect(settings.osmandPackage)

                // Start periodic update loop
                updateJob?.cancel()
                updateJob = launch {
                    Log.i(TAG, "Update loop started")
                    while (true) {
                        var interval = 10000L
                        try {
                            val currentSettings = settingsRepository.settings.first()
                            interval = currentSettings.updateIntervalMs
                            
                            // Prune stale riders
                            meshtasticClient.pruneStaleRiders(currentSettings.staleTimeoutMs)

                            // Push positions to OsmAnd map layer
                            val riders = meshtasticClient.riders.value
                            Log.v(TAG, "Update loop: sync ${riders.size} riders")
                            if (riders.isNotEmpty()) {
                                osmAndBridge.updateRiders(
                                    riders = riders,
                                    showSpeed = true, // Force true to resolve user report
                                    showHeading = true, // Force true to resolve user report
                                )
                                
                                val activeRidersCount = riders.values.count { it.isOnActiveChannel }
                                updateNotification("$activeRidersCount rider(s) active")
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error in update loop", e)
                        }
                        delay(interval)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error starting service", e)
            }
        }
    }

    private fun stopRide() {
        Log.i(TAG, "Stopping ride tracking service")
        updateJob?.cancel()
        updateJob = null

        meshtasticClient.disconnect()
        osmAndBridge.disconnect()

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        updateJob?.cancel()
        meshtasticClient.disconnect()
        osmAndBridge.disconnect()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Ride Tracking",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Active ride tracking via Meshtastic mesh"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Mesh2Ride")
            .setContentText(text)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }
}
