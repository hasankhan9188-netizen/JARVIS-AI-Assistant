package com.example.jarvis.data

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

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val SPEECH_VOLUME = floatPreferencesKey("speech_volume")
        val PREFERRED_VOICE = stringPreferencesKey("preferred_voice")
        val WEB_SEARCH = booleanPreferencesKey("web_search")
        val HANDS_FREE = booleanPreferencesKey("hands_free")
    }

    val settings: Flow<VoiceSettings> = context.jarvisDataStore.data.map { prefs ->
        val modeCode = prefs[Keys.LANGUAGE_MODE] ?: VoiceLanguageMode.HINDI.code
        val mode = VoiceLanguageMode.entries.firstOrNull { it.code == modeCode }
            ?: VoiceLanguageMode.HINDI
        VoiceSettings(
            languageMode = mode,
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: true,
            isMuted = prefs[Keys.IS_MUTED] ?: false,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 0.96f).coerceIn(0.6f, 1.4f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 0.90f).coerceIn(0.65f, 1.3f),
            speechVolume = (prefs[Keys.SPEECH_VOLUME] ?: 1.0f).coerceIn(0.0f, 1.0f),
            preferredVoiceName = prefs[Keys.PREFERRED_VOICE] ?: "",
            webSearchEnabled = prefs[Keys.WEB_SEARCH] ?: true,
            handsFreeLoop = prefs[Keys.HANDS_FREE] ?: false
        )
    }

    suspend fun updateLanguageMode(mode: VoiceLanguageMode) {
        context.jarvisDataStore.edit { it[Keys.LANGUAGE_MODE] = mode.code }
    }

    suspend fun updateAutoSpeak(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun updateMuted(muted: Boolean) {
        context.jarvisDataStore.edit { it[Keys.IS_MUTED] = muted }
    }

    suspend fun updateSpeechRate(rate: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.4f) }
    }

    suspend fun updateSpeechPitch(pitch: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.65f, 1.3f) }
    }

    suspend fun updateSpeechVolume(volume: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_VOLUME] = volume.coerceIn(0.0f, 1.0f) }
    }

    suspend fun updatePreferredVoice(name: String) {
        context.jarvisDataStore.edit { it[Keys.PREFERRED_VOICE] = name }
    }

    suspend fun updateWebSearchEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WEB_SEARCH] = enabled }
    }

    suspend fun updateHandsFreeLoop(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.HANDS_FREE] = enabled }
    }

    private val guestPrefs =
        context.applicationContext.getSharedPreferences("jarvis_guest_prefs", Context.MODE_PRIVATE)

    fun isGuestModeStarted(): Boolean = guestPrefs.getBoolean("guest_mode_started", false)

    fun setGuestModeStarted(started: Boolean) {
        guestPrefs.edit().putBoolean("guest_mode_started", started).commit()
    }

    fun isWakeWordPreferenceEnabled(): Boolean = guestPrefs.getBoolean("wake_word_enabled", false)

    fun setWakeWordPreferenceEnabled(enabled: Boolean) {
        guestPrefs.edit().putBoolean("wake_word_enabled", enabled).commit()
    }

    fun isSafeBrowsingPreferenceEnabled(): Boolean = guestPrefs.getBoolean("safe_browsing_enabled", false)

    fun setSafeBrowsingPreferenceEnabled(enabled: Boolean) {
        guestPrefs.edit().putBoolean("safe_browsing_enabled", enabled).commit()
    }
}
