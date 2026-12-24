package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.tap.SpeedPreset
import com.example.core.tap.TapSafetyLimits
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mindTapDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mindtap_user_prefs"
)

data class AssistantSettings(
    val speedPreset: SpeedPreset = SpeedPreset.MEDIUM,
    val customIntervalMs: Long = SpeedPreset.CUSTOM.defaultIntervalMs,
    val activeIntervalMs: Long = SpeedPreset.MEDIUM.defaultIntervalMs,
    val disclosureAccepted: Boolean = false,
    val targetXFraction: Float = 0.85f,
    val targetYFraction: Float = 0.65f,
    val cachedDisplayName: String? = null
)

class UserPreferences(private val context: Context) {
    val settings: Flow<AssistantSettings> = context.mindTapDataStore.data.map { prefs ->
        val preset = SpeedPreset.fromId(prefs[KEY_PRESET] ?: SpeedPreset.MEDIUM.id)
        val customMs = TapSafetyLimits.clampInterval(
            prefs[KEY_CUSTOM_INTERVAL] ?: SpeedPreset.CUSTOM.defaultIntervalMs
        )
        val activeMs = if (preset == SpeedPreset.CUSTOM) customMs else preset.defaultIntervalMs
        AssistantSettings(
            speedPreset = preset,
            customIntervalMs = customMs,
            activeIntervalMs = activeMs,
            disclosureAccepted = prefs[KEY_DISCLOSURE_ACCEPTED] ?: false,
            targetXFraction = (prefs[KEY_TARGET_X] ?: 0.85f).coerceIn(0.08f, 0.92f),
            targetYFraction = (prefs[KEY_TARGET_Y] ?: 0.65f).coerceIn(0.12f, 0.90f),
            cachedDisplayName = prefs[KEY_CACHED_NAME]
        )
    }

    suspend fun setSpeedPreset(preset: SpeedPreset) {
        context.mindTapDataStore.edit { it[KEY_PRESET] = preset.id }
    }

    suspend fun setCustomInterval(intervalMs: Long) {
        val clamped = TapSafetyLimits.clampInterval(intervalMs)
        context.mindTapDataStore.edit {
            it[KEY_PRESET] = SpeedPreset.CUSTOM.id
            it[KEY_CUSTOM_INTERVAL] = clamped
        }
    }

    suspend fun setDisclosureAccepted(accepted: Boolean) {
        context.mindTapDataStore.edit { it[KEY_DISCLOSURE_ACCEPTED] = accepted }
    }

    suspend fun setTargetPosition(xFraction: Float, yFraction: Float) {
        context.mindTapDataStore.edit {
            it[KEY_TARGET_X] = xFraction.coerceIn(0.08f, 0.92f)
            it[KEY_TARGET_Y] = yFraction.coerceIn(0.12f, 0.90f)
        }
    }

    suspend fun setCachedDisplayName(name: String?) {
        context.mindTapDataStore.edit {
            if (name.isNullOrBlank()) it.remove(KEY_CACHED_NAME) else it[KEY_CACHED_NAME] = name
        }
    }

    companion object {
        private val KEY_PRESET = stringPreferencesKey("speed_preset")
        private val KEY_CUSTOM_INTERVAL = longPreferencesKey("custom_interval_ms")
        private val KEY_DISCLOSURE_ACCEPTED = booleanPreferencesKey("disclosure_accepted")
        private val KEY_TARGET_X = floatPreferencesKey("target_x_fraction")
        private val KEY_TARGET_Y = floatPreferencesKey("target_y_fraction")
        private val KEY_CACHED_NAME = stringPreferencesKey("cached_display_name")
    }
}
