package com.mesh2ride.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mesh2ride.model.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mesh2ride_settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val UPDATE_INTERVAL = intPreferencesKey("update_interval_seconds")
        val STALE_TIMEOUT = intPreferencesKey("stale_timeout_minutes")
        val SHOW_SPEED = booleanPreferencesKey("show_speed")
        val SHOW_HEADING = booleanPreferencesKey("show_heading")
        val OSMAND_PACKAGE = stringPreferencesKey("osmand_package")
        val CHANNEL_INDEX = intPreferencesKey("channel_index")
        val CHANNEL_NAMES = stringPreferencesKey("channel_names")
        val ACTIVE_CHANNEL_INDEX = intPreferencesKey("active_channel_index")
        val IS_RIDE_ACTIVE = booleanPreferencesKey("is_ride_active")
        val CONFIRMED_GROUP_MEMBERS = stringSetPreferencesKey("confirmed_group_members")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val IS_LEFT_HANDED = booleanPreferencesKey("is_left_handed")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            updateIntervalSeconds = (prefs[Keys.UPDATE_INTERVAL] ?: AppSettings.DEFAULT_INTERVAL_SECONDS)
                .coerceIn(AppSettings.MIN_INTERVAL_SECONDS, AppSettings.MAX_INTERVAL_SECONDS),
            staleTimeoutMinutes = prefs[Keys.STALE_TIMEOUT] ?: AppSettings.DEFAULT_STALE_TIMEOUT_MINUTES,
            showSpeed = prefs[Keys.SHOW_SPEED] ?: true,
            showHeading = prefs[Keys.SHOW_HEADING] ?: true,
            osmandPackage = prefs[Keys.OSMAND_PACKAGE] ?: AppSettings.OSMAND_PACKAGE,
            channelIndex = prefs[Keys.CHANNEL_INDEX] ?: AppSettings.ALL_CHANNELS,
            channelNames = parseChannelNames(prefs[Keys.CHANNEL_NAMES]),
            activeChannelIndex = prefs[Keys.ACTIVE_CHANNEL_INDEX],
            isRideActive = prefs[Keys.IS_RIDE_ACTIVE] ?: false,
            confirmedGroupMembers = prefs[Keys.CONFIRMED_GROUP_MEMBERS] ?: emptySet(),
            themeMode = try {
                com.mesh2ride.model.ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: com.mesh2ride.model.ThemeMode.DARK_HIGH_CONTRAST.name)
            } catch (e: Exception) {
                com.mesh2ride.model.ThemeMode.DARK_HIGH_CONTRAST
            },
            isLeftHanded = prefs[Keys.IS_LEFT_HANDED] ?: false,
        )
    }

    suspend fun updateInterval(seconds: Int) {
        context.dataStore.edit { it[Keys.UPDATE_INTERVAL] = seconds }
    }

    suspend fun updateStaleTimeout(minutes: Int) {
        context.dataStore.edit { it[Keys.STALE_TIMEOUT] = minutes }
    }

    suspend fun updateShowSpeed(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_SPEED] = show }
    }

    suspend fun updateShowHeading(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HEADING] = show }
    }

    suspend fun updateOsmandPackage(pkg: String) {
        context.dataStore.edit { it[Keys.OSMAND_PACKAGE] = pkg }
    }

    suspend fun updateThemeMode(mode: com.mesh2ride.model.ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateIsLeftHanded(isLeft: Boolean) {
        context.dataStore.edit { it[Keys.IS_LEFT_HANDED] = isLeft }
    }

    suspend fun updateChannelIndex(index: Int) {
        context.dataStore.edit { it[Keys.CHANNEL_INDEX] = index }
    }
    suspend fun updateActiveRideState(isActive: Boolean, activeChannelIndex: Int? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_RIDE_ACTIVE] = isActive
            if (activeChannelIndex != null) {
                prefs[Keys.ACTIVE_CHANNEL_INDEX] = activeChannelIndex
            } else if (!isActive) {
                prefs.remove(Keys.ACTIVE_CHANNEL_INDEX)
                prefs.remove(Keys.CONFIRMED_GROUP_MEMBERS)
            }
        }
    }

    suspend fun addConfirmedGroupMember(nodeId: String) {
        context.dataStore.edit { prefs ->
            val set = prefs[Keys.CONFIRMED_GROUP_MEMBERS]?.toMutableSet() ?: mutableSetOf()
            set.add(nodeId)
            prefs[Keys.CONFIRMED_GROUP_MEMBERS] = set
        }
    }

    suspend fun clearConfirmedGroupMembers() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.CONFIRMED_GROUP_MEMBERS)
        }
    }

    /** Save a single channel name (index 0–7) */
    suspend fun updateChannelName(index: Int, name: String) {
        context.dataStore.edit { prefs ->
            val current = parseChannelNames(prefs[Keys.CHANNEL_NAMES]).toMutableMap()
            if (name.isBlank()) current.remove(index) else current[index] = name.trim()
            prefs[Keys.CHANNEL_NAMES] = serializeChannelNames(current)
        }
    }

    /** Format: "0:RideGP|2:Comms|5:Emergency" */
    private fun parseChannelNames(raw: String?): Map<Int, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split("|").mapNotNull { entry ->
            val parts = entry.split(":", limit = 2)
            if (parts.size == 2) parts[0].toIntOrNull()?.let { it to parts[1] } else null
        }.toMap()
    }

    private fun serializeChannelNames(map: Map<Int, String>): String {
        return map.entries.sortedBy { it.key }.joinToString("|") { "${it.key}:${it.value}" }
    }
}

