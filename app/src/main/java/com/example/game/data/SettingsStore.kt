package com.example.game.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.model.GraphicsQuality
import com.example.game.model.PlayerSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "realm_hunters_prefs")

class SettingsStore(private val context: Context) {
    private object Keys {
        val GRAPHICS = stringPreferencesKey("graphics_quality")
        val SENSITIVITY = floatPreferencesKey("camera_sensitivity")
        val CONTROL_SCALE = floatPreferencesKey("control_scale")
        val MUSIC_VOL = floatPreferencesKey("music_volume")
        val SFX_VOL = floatPreferencesKey("sfx_volume")
        val VOICE_VOL = floatPreferencesKey("voice_volume")
        val PTT = booleanPreferencesKey("push_to_talk")
        val COLOR = intPreferencesKey("preferred_color")
    }

    val settingsFlow: Flow<PlayerSettings> = context.settingsDataStore.data.map { prefs ->
        PlayerSettings(
            graphicsQuality = GraphicsQuality.fromRaw(prefs[Keys.GRAPHICS]),
            cameraSensitivity = (prefs[Keys.SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.2f),
            controlScale = (prefs[Keys.CONTROL_SCALE] ?: 1.0f).coerceIn(0.75f, 1.35f),
            musicVolume = (prefs[Keys.MUSIC_VOL] ?: 0.40f).coerceIn(0f, 1f),
            sfxVolume = (prefs[Keys.SFX_VOL] ?: 0.85f).coerceIn(0f, 1f),
            voiceVolume = (prefs[Keys.VOICE_VOL] ?: 0.9f).coerceIn(0f, 1f),
            pushToTalkEnabled = prefs[Keys.PTT] ?: false,
            preferredColorIndex = (prefs[Keys.COLOR] ?: 7).coerceIn(0, 11),
        )
    }

    suspend fun save(settings: PlayerSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.GRAPHICS] = settings.graphicsQuality.name
            prefs[Keys.SENSITIVITY] = settings.cameraSensitivity
            prefs[Keys.CONTROL_SCALE] = settings.controlScale
            prefs[Keys.MUSIC_VOL] = settings.musicVolume
            prefs[Keys.SFX_VOL] = settings.sfxVolume
            prefs[Keys.VOICE_VOL] = settings.voiceVolume
            prefs[Keys.PTT] = settings.pushToTalkEnabled
            prefs[Keys.COLOR] = settings.preferredColorIndex
        }
    }
}
