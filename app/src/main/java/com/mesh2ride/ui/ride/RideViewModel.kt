package com.mesh2ride.ui.ride

import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mesh2ride.data.SettingsRepository
import com.mesh2ride.model.AppSettings
import com.mesh2ride.model.ConnectionStep
import com.mesh2ride.model.RideSession
import com.mesh2ride.model.RideState
import com.mesh2ride.model.StepStatus
import com.mesh2ride.osmand.OsmAndBridge
import com.mesh2ride.service.MeshtasticServiceClient
import com.mesh2ride.service.RideTrackingService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RideViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val meshtasticClient: MeshtasticServiceClient,
    private val osmAndBridge: OsmAndBridge,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    companion object {
        private const val MESHTASTIC_PACKAGE = "com.geeksville.mesh"
    }

    private val _rideState = MutableStateFlow(RideState.IDLE)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _connectionSteps = MutableStateFlow<List<ConnectionStep>>(emptyList())

    val settings: StateFlow<com.mesh2ride.model.AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = com.mesh2ride.model.AppSettings()
    )

    init {
        checkPersistentState()
    }

    private fun checkPersistentState() {
        viewModelScope.launch {
            val currentSettings = settingsRepository.settings.first()
            if (currentSettings.isRideActive) {
                _rideState.value = RideState.RECOVERING
                
                // If it's active, we should reconnect Meshtastic just to show who's around while they decide
                if (currentSettings.activeChannelIndex != null) {
                    meshtasticClient.activeChannelIndex = currentSettings.activeChannelIndex
                }
                meshtasticClient.connect()

                // Also start the background service to keep OsmAnd updated
                val intent = Intent(context, RideTrackingService::class.java).apply {
                    action = RideTrackingService.ACTION_START
                }
                context.startForegroundService(intent)
            }
        }
    }

    val session: StateFlow<RideSession> = combine(
        _rideState,
        meshtasticClient.riders,
        meshtasticClient.isConnected,
        osmAndBridge.isConnected,
        meshtasticClient.myNodeName,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        RideSession(
            state = values[0] as RideState,
            riders = values[1] as Map<String, com.mesh2ride.model.RiderPosition>,
            meshtasticConnected = values[2] as Boolean,
            osmandConnected = values[3] as Boolean,
            myNodeName = values[4] as? String,
            errorMessage = _errorMessage.value,
            connectionSteps = _connectionSteps.value,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RideSession(),
    )


    /** Available channels discovered from Meshtastic: index → name */
    val channels: StateFlow<Map<Int, String>> = meshtasticClient.channels

    /** Emits true when the sequence has connected to Meshtastic and is waiting for channel selection */
    private val _showChannelPicker = MutableStateFlow(false)
    val showChannelPicker: StateFlow<Boolean> = _showChannelPicker

    /** Deferred that is completed by onChannelSelected() to resume the ride-start coroutine */
    private var channelDeferred: kotlinx.coroutines.CompletableDeferred<String>? = null

    /** Called by the UI when the user taps a channel in the picker dialog */
    fun onChannelSelected(channelName: String) {
        channelDeferred?.complete(channelName)
    }

    fun startRide() {
        viewModelScope.launch {
            _errorMessage.value = null
            _rideState.value = RideState.CONNECTING
            _connectionSteps.value = emptyList()

            // Step 1: Check Meshtastic app installed
            updateStep(0, "Checking Meshtastic app...", StepStatus.IN_PROGRESS)
            delay(400)
            if (!isPackageInstalled(MESHTASTIC_PACKAGE)) {
                updateStep(0, "Meshtastic app not installed", StepStatus.FAILED)
                _rideState.value = RideState.ERROR
                _errorMessage.value = "Meshtastic app not installed"
                return@launch
            }
            updateStep(0, "Meshtastic app found ✓", StepStatus.SUCCESS)

            // Step 2: Check OsmAnd installed
            updateStep(1, "Checking OsmAnd app...", StepStatus.IN_PROGRESS)
            delay(300)
            val osmandPkg = settingsRepository.settings.first().osmandPackage
            val osmandName = if (osmandPkg == AppSettings.OSMAND_PLUS_PACKAGE) "OsmAnd+" else "OsmAnd"
            if (!isPackageInstalled(osmandPkg)) {
                updateStep(1, "$osmandName app not installed", StepStatus.FAILED)
                _rideState.value = RideState.ERROR
                _errorMessage.value = "$osmandName not installed"
                return@launch
            }
            updateStep(1, "$osmandName found ✓", StepStatus.SUCCESS)

            // Step 3: Connect to Meshtastic to read channel list
            updateStep(2, "Connecting to Meshtastic...", StepStatus.IN_PROGRESS)
            meshtasticClient.connect()

            // Wait up to 5s for connection (bind may already be established)
            for (i in 1..10) {
                if (meshtasticClient.isConnected.value) break
                delay(500)
            }

            if (meshtasticClient.isConnected.value) {
                updateStep(2, "Meshtastic connected ✓", StepStatus.SUCCESS)
            } else {
                updateStep(2, "Meshtastic: waiting for device...", StepStatus.SUCCESS)
            }

            // Explicitly fetch channels now — even if already connected, onServiceConnected
            // may have fired before startRide() was called so we must call it explicitly.
            meshtasticClient.queryChannels()

            // Wait up to 2s for channels to populate
            for (i in 1..4) {
                if (meshtasticClient.channels.value.isNotEmpty()) break
                delay(500)
            }

            // Step 4: Ask user to pick a channel (suspend until they do)
            updateStep(3, "Select your channel...", StepStatus.IN_PROGRESS)
            val deferred = kotlinx.coroutines.CompletableDeferred<String>()
            channelDeferred = deferred
            _showChannelPicker.value = true

            val channelName = deferred.await()  // ← coroutine pauses here until user picks
            _showChannelPicker.value = false

            // Resolve channel name → local index
            val channelIndex = meshtasticClient.channels.value
                .entries
                .firstOrNull { it.value.equals(channelName.trim(), ignoreCase = true) }
                ?.key ?: -1

            meshtasticClient.activeChannelIndex = channelIndex
            settingsRepository.updateChannelIndex(channelIndex)
            settingsRepository.updateActiveRideState(isActive = true, activeChannelIndex = channelIndex)

            val channelLabel = if (channelIndex < 0) channelName
                else "$channelName (slot $channelIndex)"
            updateStep(3, "Channel: $channelLabel ✓", StepStatus.SUCCESS)

            // Step 5: Start background service (already connected, just promotes to foreground)
            updateStep(4, "Starting ride service...", StepStatus.IN_PROGRESS)
            val intent = Intent(context, RideTrackingService::class.java).apply {
                action = RideTrackingService.ACTION_START
            }
            context.startForegroundService(intent)
            delay(300)
            updateStep(4, "Service running ✓", StepStatus.SUCCESS)

            // Step 6: Get node name
            updateStep(5, "Getting LoRa device name...", StepStatus.IN_PROGRESS)
            delay(300)
            for (i in 1..4) {
                if (meshtasticClient.myNodeName.value != null) break
                delay(500)
            }
            val nodeName = meshtasticClient.myNodeName.value
            updateStep(5, if (nodeName != null) "Device: $nodeName ✓" else "Device name pending...", StepStatus.SUCCESS)

            // Step 7: Listening
            updateStep(6, "Listening for riders on mesh...", StepStatus.IN_PROGRESS)
            delay(300)
            updateStep(6, "Waiting for position broadcasts... 📡", StepStatus.SUCCESS)

            _rideState.value = RideState.ACTIVE
        }
    }

    fun stopRide() {
        viewModelScope.launch {
            settingsRepository.updateActiveRideState(isActive = false)
            val intent = Intent(context, RideTrackingService::class.java).apply {
                action = RideTrackingService.ACTION_STOP
            }
            context.startService(intent)
            _rideState.value = RideState.IDLE
            _errorMessage.value = null
            _connectionSteps.value = emptyList()
        }
    }

    fun resumeRide() {
        viewModelScope.launch {
            val currentSettings = settingsRepository.settings.first()
            _rideState.value = RideState.CONNECTING
            _connectionSteps.value = emptyList()
            updateStep(0, "Resuming ride...", StepStatus.IN_PROGRESS)
            
            // Re-apply the saved channel (if any) and start the service
            if (currentSettings.activeChannelIndex != null) {
                 meshtasticClient.activeChannelIndex = currentSettings.activeChannelIndex
            }
            
            // Reconnect OsmAnd (meshtastic might already be connected from checkPersistentState)
            osmAndBridge.connect(currentSettings.osmandPackage)
            
            val intent = Intent(context, RideTrackingService::class.java).apply {
                action = RideTrackingService.ACTION_START
            }
            context.startForegroundService(intent)
            
            delay(500)
            updateStep(0, "Ride resumed ✓", StepStatus.SUCCESS)
            _rideState.value = RideState.ACTIVE
        }
    }

    fun dismissError() {
        _rideState.value = RideState.IDLE
        _errorMessage.value = null
        _connectionSteps.value = emptyList()
    }

    fun openInOsmAnd() {
        val riders = session.value.activeRiders
        if (riders.isNotEmpty()) {
            val avgLat = riders.map { it.latitude }.average()
            val avgLon = riders.map { it.longitude }.average()
            osmAndBridge.showMap(avgLat, avgLon)
        }
    }

    private fun updateStep(index: Int, label: String, status: StepStatus) {
        val steps = _connectionSteps.value.toMutableList()
        val step = ConnectionStep(label = label, status = status)
        if (index < steps.size) {
            steps[index] = step
        } else {
            // Fill gaps if needed
            while (steps.size < index) {
                steps.add(ConnectionStep("", StepStatus.PENDING))
            }
            steps.add(step)
        }
        _connectionSteps.value = steps
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
