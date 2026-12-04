package com.aistudio.familygames.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Settings persistence (SPEC §4.6, §7.3). DataStore Preferences, file
 * `familygames_settings`. Mute PERSISTS across restart/update and is read
 * BEFORE any sound is first played after launch — never auto-unmutes (F12).
 * No music in v1 (coordinator decision): effects volume only.
 */
val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "familygames_settings"
)

data class AppSettings(
    val mute: Boolean = SettingsDefaults.MUTE_DEFAULT,
    val effectsVolume: Float = SettingsDefaults.EFFECTS_VOLUME_DEFAULT,
    val leftHanded: Boolean = SettingsDefaults.LEFT_HANDED_DEFAULT,
    val fontSize: String = SettingsDefaults.FONT_SIZE_DEFAULT
)

class SettingsStore(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            mute = prefs[booleanPreferencesKey(SettingsDefaults.KEY_MUTE)]
                ?: SettingsDefaults.MUTE_DEFAULT,
            effectsVolume = prefs[floatPreferencesKey(SettingsDefaults.KEY_EFFECTS_VOLUME)]
                ?: SettingsDefaults.EFFECTS_VOLUME_DEFAULT,
            leftHanded = prefs[booleanPreferencesKey(SettingsDefaults.KEY_LEFT_HANDED)]
                ?: SettingsDefaults.LEFT_HANDED_DEFAULT,
            fontSize = prefs[stringPreferencesKey(SettingsDefaults.KEY_FONT_SIZE)]
                ?: SettingsDefaults.FONT_SIZE_DEFAULT
        )
    }

    suspend fun setMute(mute: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[booleanPreferencesKey(SettingsDefaults.KEY_MUTE)] = mute
        }
    }

    suspend fun setEffectsVolume(volume: Float) {
        context.settingsDataStore.edit { prefs ->
            prefs[floatPreferencesKey(SettingsDefaults.KEY_EFFECTS_VOLUME)] =
                volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setLeftHanded(leftHanded: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[booleanPreferencesKey(SettingsDefaults.KEY_LEFT_HANDED)] = leftHanded
        }
    }

    suspend fun setFontSize(fontSize: String) {
        require(fontSize in listOf("small", "medium", "large"))
        context.settingsDataStore.edit { prefs ->
            prefs[stringPreferencesKey(SettingsDefaults.KEY_FONT_SIZE)] = fontSize
        }
    }

    suspend fun setHowToShown(gameName: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[booleanPreferencesKey(SettingsDefaults.keyHowToShown(gameName))] = true
        }
    }

    fun howToShown(gameName: String): Flow<Boolean> =
        context.settingsDataStore.data.map { prefs ->
            prefs[booleanPreferencesKey(SettingsDefaults.keyHowToShown(gameName))] ?: false
        }
}
