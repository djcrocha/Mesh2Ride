package com.mesh2ride.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mesh2ride.data.SettingsRepository
import com.mesh2ride.model.AppSettings
import com.mesh2ride.service.MeshtasticServiceClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val meshtasticClient: MeshtasticServiceClient,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings(),
    )

    /** Channel names discovered from Meshtastic: index -> name */
    val channelNames: StateFlow<Map<Int, String>> = meshtasticClient.channels.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap(),
    )

    fun setUpdateInterval(seconds: Int) {
        viewModelScope.launch { settingsRepository.updateInterval(seconds) }
    }

    fun setStaleTimeout(minutes: Int) {
        viewModelScope.launch { settingsRepository.updateStaleTimeout(minutes) }
    }

    fun setShowSpeed(show: Boolean) {
        viewModelScope.launch { settingsRepository.updateShowSpeed(show) }
    }

    fun setShowHeading(show: Boolean) {
        viewModelScope.launch { settingsRepository.updateShowHeading(show) }
    }

    fun setThemeMode(mode: com.mesh2ride.model.ThemeMode) {
        viewModelScope.launch { settingsRepository.updateThemeMode(mode) }
    }

    fun setIsLeftHanded(isLeft: Boolean) {
        viewModelScope.launch { settingsRepository.updateIsLeftHanded(isLeft) }
    }

    fun setOsmandPackage(pkg: String) {
        viewModelScope.launch { settingsRepository.updateOsmandPackage(pkg) }
    }

    fun setChannelIndex(index: Int) {
        viewModelScope.launch { settingsRepository.updateChannelIndex(index) }
    }

    fun setChannelName(index: Int, name: String) {
        viewModelScope.launch { settingsRepository.updateChannelName(index, name) }
    }
}

