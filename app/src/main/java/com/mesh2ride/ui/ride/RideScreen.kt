package com.mesh2ride.ui.ride

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellular4Bar
import androidx.compose.material.icons.filled.SignalCellularOff
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Satellite
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mesh2ride.model.ConnectionStep
import com.mesh2ride.model.RideSession
import com.mesh2ride.model.RideState
import com.mesh2ride.model.RiderPosition
import com.mesh2ride.model.StepStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideScreen(
    onNavigateToSettings: () -> Unit,
    viewModel: RideViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val showChannelPicker by viewModel.showChannelPicker.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    var channelInput by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var showStopConfirmDialog by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    // Runtime permission launcher for Bluetooth + Notifications
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.startRide()
    }

    val requiredPermissions = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    // Channel picker dialog — shown MID-sequence after Meshtastic connects
    if (showChannelPicker) {
        // Pre-select first channel if only one or first chip
        androidx.compose.runtime.LaunchedEffect(channels) {
            if (channelInput.isBlank() && channels.size == 1) {
                channelInput = channels.values.first()
            }
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { /* cannot dismiss — ride is in progress waiting for selection */ },
            title = null, // Removed title to save space
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    if (channels.isNotEmpty()) {
                        items(
                            items = channels.entries.sortedBy { it.key },
                            key = { it.key }
                        ) { (idx, name) ->
                            val selected = channelInput.equals(name, ignoreCase = true)
                            val containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = containerColor,
                                    contentColor = contentColor
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .height(76.dp)
                                    .clickable { channelInput = name }
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$name  ($idx)",
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            // Fallback to manual entry if channel list is not yet populated
                            Text(
                                "Manual Entry:",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            androidx.compose.material3.OutlinedTextField(
                                value = channelInput,
                                onValueChange = { channelInput = it },
                                label = { Text("Channel Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().height(60.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = { viewModel.onChannelSelected(channelInput) },
                    enabled = channelInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(68.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("START", fontSize = 24.sp, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = null,
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Mesh2Ride",
                            fontWeight = FontWeight.Black,
                        )
                        // Show own node name when connected
                        session.myNodeName?.let { name ->
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = 1.sp,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        ConnectionIndicators(session)
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
            // Status bar
            StatusBar(session)

            Spacer(Modifier.height(16.dp))

            when {
                session.state == RideState.ERROR -> {
                    ErrorState(
                        message = session.errorMessage ?: "Unknown error",
                        onDismiss = { viewModel.dismissError() },
                    )
                }
                session.state == RideState.IDLE -> {
                    EmptyState(modifier = Modifier.weight(1f))
                }
                session.state == RideState.CONNECTING -> {
                    ConnectionLog(steps = session.connectionSteps)
                }
                session.state == RideState.RECOVERING -> {
                    RecoveringState(
                        session = session,
                        onResume = { viewModel.resumeRide() },
                        onStop = { viewModel.stopRide() },
                    )
                }
                session.activeRiders.isEmpty() -> {
                    ConnectionLog(steps = session.connectionSteps)
                }
                else -> {
                    // Show connection log collapsed at top when active with riders
                    if (session.connectionSteps.isNotEmpty()) {
                        ConnectionLogCompact(steps = session.connectionSteps)
                        Spacer(Modifier.height(12.dp))
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 96.dp),
                    ) {
                        items(
                            items = session.activeRiders,
                            key = { it.nodeId },
                        ) { rider ->
                            RiderCard(rider)
                        }
                    }
                }
            }
            } // Close Column

            // Bottom Oversized Controls
            var showStopConfirmDialog by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

            if (session.state != RideState.RECOVERING) {
                val isActive = session.state == RideState.ACTIVE
                val isIdle = session.state == RideState.IDLE
                val isConnecting = session.state == RideState.CONNECTING
                val fabColor by animateColorAsState(
                    targetValue = if (isActive) MaterialTheme.colorScheme.error
                    else if (isConnecting) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.primary,
                    label = "fab_color",
                )
                
                val context = androidx.compose.ui.platform.LocalContext.current
                val isLeftHanded = settings.isLeftHanded
                val showMap = isActive && session.activeRiders.isNotEmpty()

                if (isIdle) {
                    // Special layout for IDLE: Start button full width at the bottom
                    androidx.compose.material3.Button(
                        onClick = {
                            val missingPermissions = requiredPermissions.filter {
                                androidx.core.content.ContextCompat.checkSelfPermission(context, it) != android.content.pm.PackageManager.PERMISSION_GRANTED
                            }
                            if (missingPermissions.isNotEmpty()) permissionLauncher.launch(missingPermissions.toTypedArray())
                            else viewModel.startRide()
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = fabColor),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("START", fontWeight = FontWeight.Black, fontSize = 24.sp)
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val startBtn: @Composable (Modifier) -> Unit = { paddingMod ->
                            androidx.compose.material3.Button(
                                onClick = {
                                    if (isActive) showStopConfirmDialog = true
                                    else {
                                        val missingPermissions = requiredPermissions.filter {
                                            androidx.core.content.ContextCompat.checkSelfPermission(context, it) != android.content.pm.PackageManager.PERMISSION_GRANTED
                                        }
                                        if (missingPermissions.isNotEmpty()) permissionLauncher.launch(missingPermissions.toTypedArray())
                                        else viewModel.startRide()
                                    }
                                },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = fabColor),
                                shape = RoundedCornerShape(16.dp),
                                modifier = paddingMod.height(80.dp)
                            ) {
                                Icon(
                                    if (isActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (isActive) "STOP" else "START", fontWeight = FontWeight.Black, fontSize = 20.sp)
                            }
                        }

                        val mapBtn: @Composable (Modifier) -> Unit = { paddingMod ->
                            AnimatedVisibility(
                                visible = showMap,
                                enter = fadeIn(), exit = fadeOut(),
                                modifier = paddingMod
                            ) {
                                androidx.compose.material3.Button(
                                    onClick = { viewModel.openInOsmAnd() },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.height(80.dp).fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Map, "Open in OsmAnd", modifier = Modifier.size(32.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("MAP", fontWeight = FontWeight.Black, fontSize = 20.sp)
                                }
                            }
                        }

                        val leftMod = Modifier.weight(1f).padding(end = 4.dp)
                        val rightMod = Modifier.weight(1f).padding(start = 4.dp)

                        if (isLeftHanded) {
                            if (isActive) {
                                mapBtn(leftMod)
                                startBtn(rightMod)
                            } else {
                                startBtn(leftMod)
                                Spacer(rightMod)
                            }
                        } else {
                            if (isActive) {
                                startBtn(leftMod)
                                mapBtn(rightMod)
                            } else {
                                Spacer(leftMod)
                                startBtn(rightMod)
                            }
                        }
                    }
                }
            }
            
            if (showStopConfirmDialog) {
                SlideToStopDialog(
                    isLeftHanded = settings.isLeftHanded,
                    onDismiss = { showStopConfirmDialog = false },
                    onConfirm = {
                        showStopConfirmDialog = false
                        viewModel.stopRide()
                    }
                )
            }
        }
    }
}

@Composable
private fun ConnectionIndicators(session: RideSession) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // Meshtastic indicator
        val meshColor = if (session.meshtasticConnected)
            Color(0xFF4ECDC4) else Color(0xFF666666)
        Icon(
            if (session.meshtasticConnected) Icons.Default.Bluetooth
            else Icons.Default.BluetoothDisabled,
            contentDescription = "LoRa State",
            tint = meshColor,
            modifier = Modifier.size(18.dp),
        )

        // OsmAnd indicator
        val osmColor = if (session.osmandConnected)
            Color(0xFF4ECDC4) else Color(0xFF666666)
        Icon(
            if (session.osmandConnected) Icons.Default.SignalCellular4Bar
            else Icons.Default.SignalCellularOff,
            contentDescription = "OsmAnd",
            tint = osmColor,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun StatusBar(session: RideSession) {
    val stateText = when (session.state) {
        RideState.IDLE -> "Ready to ride"
        RideState.CONNECTING -> "Connecting..."
        RideState.RECOVERING -> "Ride in progress..."
        RideState.ACTIVE -> "${session.riderCount} rider(s) on mesh"
        RideState.ERROR -> session.errorMessage ?: "Error"
    }
    val stateColor = when (session.state) {
        RideState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
        RideState.CONNECTING -> MaterialTheme.colorScheme.tertiary
        RideState.RECOVERING -> MaterialTheme.colorScheme.tertiary
        RideState.ACTIVE -> MaterialTheme.colorScheme.primary
        RideState.ERROR -> MaterialTheme.colorScheme.error
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(stateColor),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stateText,
                color = stateColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun RiderCard(rider: RiderPosition) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 4-char name badge
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(rider.color)),
                contentAlignment = Alignment.Center,
            ) {
                // Determine contrast color
                val r = (rider.color shr 16) and 0xFF
                val g = (rider.color shr 8) and 0xFF
                val b = rider.color and 0xFF
                val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255
                val textColor = if (luminance > 0.5) Color.Black else Color.White

                Text(
                    text = rider.shortName,
                    color = textColor,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    letterSpacing = 1.sp,
                )
            }

            Spacer(Modifier.width(14.dp))

            // Rider info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rider.longName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                if (rider.latitude != 0.0 && rider.longitude != 0.0) {
                    Text(
                        text = "%.5f, %.5f".format(rider.latitude, rider.longitude),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (rider.altitude > 0) {
                        Text(
                            text = "Alt: ${rider.altitude}m",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    
                    // Enhanced GPS Metrics Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        // Satellites
                        rider.satsInView?.let { sats ->
                            if (sats > 0) {
                                MetricSmall(icon = Icons.Default.Satellite, value = "$sats")
                            }
                        }
                        
                        // SNR
                        rider.snr?.let { snr ->
                            MetricSmall(icon = Icons.Default.SignalCellular4Bar, value = "%.1fdB".format(snr))
                        }
                        
                        // Accuracy/Precision
                        rider.precision?.let { prec ->
                            if (prec > 0) {
                                MetricSmall(icon = Icons.Default.MyLocation, value = "${prec}m")
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No GPS Location",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            // Speed & heading column
            Column(horizontalAlignment = Alignment.End) {
                if (rider.isValid) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Speed,
                            contentDescription = "Speed",
                            tint = Color(rider.color),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "%.0f km/h".format(rider.speedKmh),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (rider.isValid) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Navigation,
                            contentDescription = "Heading",
                            tint = Color(rider.color).copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${rider.heading}°",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                rider.batteryLevel?.let { bat ->
                    val batColor = when {
                        bat > 50 -> Color(0xFF4ECDC4)
                        bat > 20 -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.error
                    }
                    Text(
                        "🔋 $bat%",
                        style = MaterialTheme.typography.bodySmall,
                        color = batColor,
                    )
                }

                // Last seen
                val ageSeconds = (System.currentTimeMillis() - rider.lastSeen) / 1000
                val ageText = when {
                    ageSeconds < 60 -> "${ageSeconds}s"
                    ageSeconds < 3600 -> "${ageSeconds / 60}m"
                    else -> "${ageSeconds / 3600}h"
                }
                Text(
                    ageText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Unified High-Impact Dakar Hero Image (Bike, Car, Truck)
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id = com.mesh2ride.R.drawable.img_dakar_hero),
            contentDescription = "Mesh2Ride - Dakar Rally Raid",
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 16.dp)
                .clip(RoundedCornerShape(24.dp)),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
    }
}

@Composable
private fun WaitingForRiders() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("📡", fontSize = 48.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                "Waiting for riders...",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Listening on the LoRa Mesh network.\nRiders will appear as they broadcast position.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ErrorState(
    message: String,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("⚠️", fontSize = 48.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                message,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Please install the required app and try again.\nTap to dismiss.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RecoveringState(
    session: RideSession,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "🏍️",
                    fontSize = 48.sp,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Ride in Progress",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                if (session.activeRiders.isNotEmpty()) {
                    Text(
                        "${session.activeRiders.size} riders are currently broadcasting on your channel.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        "You have an active ride session running.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                
                Spacer(Modifier.height(24.dp))
                
                androidx.compose.material3.Button(
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Resume Ride", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                
                Spacer(Modifier.height(12.dp))
                
                androidx.compose.material3.OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Stop Ride", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        
        if (session.activeRiders.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
                "Riders nearby:",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                items(
                    items = session.activeRiders,
                    key = { it.nodeId },
                ) { rider ->
                    RiderCard(rider)
                }
            }
        }
    }
}

@Composable
private fun ConnectionLog(steps: List<ConnectionStep>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "🔗 Connection Status",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))

        steps.forEach { step ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val (icon, color) = when (step.status) {
                    StepStatus.PENDING -> "⏳" to MaterialTheme.colorScheme.onSurfaceVariant
                    StepStatus.IN_PROGRESS -> "⏳" to MaterialTheme.colorScheme.tertiary
                    StepStatus.SUCCESS -> "✅" to MaterialTheme.colorScheme.primary
                    StepStatus.FAILED -> "❌" to MaterialTheme.colorScheme.error
                }
                Text(icon, fontSize = 16.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    step.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = color,
                    fontWeight = if (step.status == StepStatus.IN_PROGRESS) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }

        if (steps.isEmpty()) {
            Text(
                "Starting...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ConnectionLogCompact(steps: List<ConnectionStep>) {
    val lastStep = steps.lastOrNull() ?: return
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        ),
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("📡", fontSize = 14.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                "${steps.count { it.status == StepStatus.SUCCESS }}/${steps.size} steps • ${lastStep.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun SlideToStopDialog(
    isLeftHanded: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "⚠️ Stop Ride?",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Slide to confirm. This will disconnect from the mesh network.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(32.dp))

                // Custom Slide-to-Stop mechanism
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = if (isLeftHanded) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    // Background Text
                    Text(
                        if (isLeftHanded) "🡨 Slide to Stop" else "Slide to Stop ➔",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                        fontWeight = FontWeight.Bold
                    )

                    // Mutable state for drag offset
                    var offsetX by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
                    val maxTravel = with(androidx.compose.ui.platform.LocalDensity.current) { 240.dp.toPx() } // Arbitrary max travel width

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.toInt(), 0) }
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .draggable(
                                orientation = Orientation.Horizontal,
                                state = rememberDraggableState { delta ->
                                    val newOffset = offsetX + delta
                                    offsetX = if (isLeftHanded) {
                                        newOffset.coerceIn(-maxTravel, 0f)
                                    } else {
                                        newOffset.coerceIn(0f, maxTravel)
                                    }
                                },
                                onDragStopped = {
                                    if (isLeftHanded) {
                                        if (offsetX <= -maxTravel * 0.9f) {
                                            onConfirm()
                                        } else {
                                            offsetX = 0f
                                        }
                                    } else {
                                        if (offsetX >= maxTravel * 0.9f) {
                                            onConfirm()
                                        } else {
                                            offsetX = 0f
                                        }
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Stop,
                            contentDescription = "Stop",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
                
                // Cancel button (easy way out)
                androidx.compose.material3.TextButton(onClick = onDismiss) {
                    Text("Cancel", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
@Composable
private fun MetricSmall(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
    }
}
