package com.mesh2ride.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mesh2ride.model.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val channelNames by viewModel.channelNames.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(8.dp))

            // --- Theme Options ---
            SettingsSection(title = "Appearance") {
                ThemeSelector(
                    selectedTheme = settings.themeMode,
                    onSelect = { viewModel.setThemeMode(it) }
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Mão Dominante (Handedness)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                HandednessSelector(
                    isLeftHanded = settings.isLeftHanded,
                    onSelect = { viewModel.setIsLeftHanded(it) }
                )
            }

            Spacer(Modifier.height(12.dp))

            // --- Location Update Interval ---
            SettingsSection(title = "Location Updates") {
                val minutes = settings.updateIntervalSeconds / 60
                val seconds = settings.updateIntervalSeconds % 60
                val intervalLabel = if (minutes > 0 && seconds > 0) "${minutes}m ${seconds}s"
                    else if (minutes > 0) "${minutes}m"
                    else "${seconds}s"
                Text(
                    "Update Interval: $intervalLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    "Min 120s to avoid LoRa mesh congestion",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Slider(
                    value = settings.updateIntervalSeconds.toFloat(),
                    onValueChange = { viewModel.setUpdateInterval(it.toInt()) },
                    valueRange = AppSettings.MIN_INTERVAL_SECONDS.toFloat()..AppSettings.MAX_INTERVAL_SECONDS.toFloat(),
                    steps = ((AppSettings.MAX_INTERVAL_SECONDS - AppSettings.MIN_INTERVAL_SECONDS) / 30) - 1,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                ) {
                    Text("2 min", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("10 min", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(12.dp))

            // --- Stale Timeout ---
            SettingsSection(title = "Stale Rider Timeout") {
                Text(
                    "Remove after: ${settings.staleTimeoutMinutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    "Remove rider from map if no update received",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Slider(
                    value = settings.staleTimeoutMinutes.toFloat(),
                    onValueChange = { viewModel.setStaleTimeout(it.toInt()) },
                    valueRange = 1f..30f,
                    steps = 28,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                    ),
                )
            }

            Spacer(Modifier.height(12.dp))

            // --- Display Options ---
            SettingsSection(title = "Display") {
                SettingsSwitch(
                    title = "Show Speed",
                    subtitle = "Display speed label on rider markers",
                    checked = settings.showSpeed,
                    onCheckedChange = { viewModel.setShowSpeed(it) },
                )
                Spacer(Modifier.height(12.dp))
                SettingsSwitch(
                    title = "Show Heading",
                    subtitle = "Display direction on rider markers",
                    checked = settings.showHeading,
                    onCheckedChange = { viewModel.setShowHeading(it) },
                )
            }

            Spacer(Modifier.height(12.dp))

            // --- Meshtastic Channel Filter ---
            SettingsSection(title = "Meshtastic Channel") {
                Text(
                    "Name your channels (match your Meshtastic config)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))

                // Editable channel names
                (0..AppSettings.MAX_CHANNELS).forEach { idx ->
                    ChannelNameField(
                        index = idx,
                        name = settings.channelNames[idx] ?: "",
                        onNameChange = { viewModel.setChannelName(idx, it) },
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    "Filter: only show riders from",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                ChannelSelector(
                    selectedChannel = settings.channelIndex,
                    channelNames = settings.channelNames,
                    onSelect = { viewModel.setChannelIndex(it) },
                )
            }

            Spacer(Modifier.height(12.dp))

            // --- OsmAnd Selection ---
            SettingsSection(title = "OsmAnd") {
                OsmandPackageSelector(
                    selectedPackage = settings.osmandPackage,
                    onSelect = { viewModel.setOsmandPackage(it) },
                )
            }

            Spacer(Modifier.height(24.dp))

            // --- Info ---
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "ℹ️ About Mesh2Ride",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Connects to your LoRa device via Bluetooth (BLE) through the " +
                            "Meshtastic app, and displays group ride positions on OsmAnd. " +
                            "Riders must be on the same Meshtastic channel (shared key) " +
                            "and are identified by their 4-character node name. " +
                            "Minimum 120s update interval to prevent mesh congestion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSelector(
    selectedTheme: com.mesh2ride.model.ThemeMode,
    onSelect: (com.mesh2ride.model.ThemeMode) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        com.mesh2ride.model.ThemeMode.SYSTEM to "System Default",
        com.mesh2ride.model.ThemeMode.DARK_HIGH_CONTRAST to "Dark (High Contrast)",
        com.mesh2ride.model.ThemeMode.LIGHT_HIGH_CONTRAST to "Light (High Contrast)"
    )
    val selectedLabel = options.find { it.first == selectedTheme }?.second ?: "Unknown"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("App Theme") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (mode, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelect(mode)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OsmandPackageSelector(
    selectedPackage: String,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        AppSettings.OSMAND_PACKAGE to "OsmAnd (free)",
        AppSettings.OSMAND_PLUS_PACKAGE to "OsmAnd+",
    )
    val selectedLabel = options.find { it.first == selectedPackage }?.second ?: selectedPackage

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("OsmAnd Version") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (pkg, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelect(pkg)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelSelector(
    selectedChannel: Int,
    channelNames: Map<Int, String> = emptyMap(),
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(AppSettings.ALL_CHANNELS to "All Channels") +
        (0..AppSettings.MAX_CHANNELS).map { idx ->
            val name = channelNames[idx]
            if (name != null) idx to "$idx: $name" else idx to "Channel $idx"
        }
    val selectedLabel = options.find { it.first == selectedChannel }?.second ?: "Channel $selectedChannel"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("Meshtastic Channel") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (index, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ChannelNameField(
    index: Int,
    name: String,
    onNameChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text("Channel $index Name") },
        placeholder = { Text(if (index == 0) "Primary (e.g. LongFast)" else "Secondary") },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    )
}


@Composable
private fun HandednessSelector(
    isLeftHanded: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Right Handed (Destro) Card
        HandCard(
            text = "Destro",
            isSelected = !isLeftHanded,
            onClick = { onSelect(false) },
            modifier = Modifier.weight(1f),
            labelSide = "R"
        )
        // Left Handed (Esquerdino) Card
        HandCard(
            text = "Esquerdino",
            isSelected = isLeftHanded,
            onClick = { onSelect(true) },
            modifier = Modifier.weight(1f),
            labelSide = "L"
        )
    }
}

@Composable
private fun HandCard(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    labelSide: String
) {
    androidx.compose.material3.OutlinedCard(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) 
                            else Color.Transparent,
            contentColor = if (isSelected) MaterialTheme.colorScheme.primary 
                          else MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = androidx.compose.foundation.BorderStroke(
            2.dp, 
            if (isSelected) MaterialTheme.colorScheme.primary 
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = labelSide,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = text,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 14.sp
                )
            }
        }
    }
}
