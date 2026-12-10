package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.munaSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "muna_settings"
)

enum class LanguagePreference(val label: String, val instructionHint: String) {
    AUTO(
        label = "Auto (English / Hindi / Nepali)",
        instructionHint = "Automatically detect whether the user is speaking English, Hindi, or Nepali and respond naturally in that exact same language."
    ),
    ENGLISH(
        label = "English",
        instructionHint = "Prefer responding in natural, expressive English unless the user explicitly speaks another language."
    ),
    HINDI(
        label = "Hindi (हिन्दी)",
        instructionHint = "Prefer responding in natural, conversational Hindi unless the user explicitly switches languages."
    ),
    NEPALI(
        label = "Nepali (नेपाली)",
        instructionHint = "Prefer responding in natural, conversational Nepali unless the user explicitly switches languages."
    )
}

data class VoiceOption(
    val id: String,
    val label: String,
    val tone: String
)

val SUPPORTED_MUNA_VOICES = listOf(
    VoiceOption("Leda", "Leda", "Youthful & Expressive"),
    VoiceOption("Zephyr", "Zephyr", "Bright & Playful"),
    VoiceOption("Aoede", "Aoede", "Breezy & Natural"),
    VoiceOption("Sulafat", "Sulafat", "Warm & Friendly"),
    VoiceOption("Laomedeia", "Laomedeia", "Upbeat & Witty"),
    VoiceOption("Kore", "Kore", "Confident & Firm"),
    VoiceOption("Despina", "Despina", "Smooth & Calm"),
    VoiceOption("Autonoe", "Autonoe", "Crisp & Clear")
)

data class MunaSettings(
    val assistantName: String = "Muna",
    val voiceName: String = "Leda",
    val languagePreference: LanguagePreference = LanguagePreference.AUTO,
    val soundEffectsEnabled: Boolean = true,
    val autoReconnectEnabled: Boolean = true,
    val animationsEnabled: Boolean = true,
    val mediaControlAllowed: Boolean = true,
    val customAvatarUri: String? = null
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val LANGUAGE_PREF = stringPreferencesKey("language_pref")
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val ANIMATIONS = booleanPreferencesKey("animations")
        val MEDIA_CONTROL = booleanPreferencesKey("media_control")
        val CUSTOM_AVATAR_URI = stringPreferencesKey("custom_avatar_uri")
    }

    val settingsFlow: Flow<MunaSettings> = context.munaSettingsDataStore.data.map { prefs ->
        val voice = prefs[Keys.VOICE_NAME] ?: "Leda"
        val langName = prefs[Keys.LANGUAGE_PREF] ?: LanguagePreference.AUTO.name
        val lang = LanguagePreference.entries.find { it.name == langName } ?: LanguagePreference.AUTO

        MunaSettings(
            assistantName = "Muna",
            voiceName = if (SUPPORTED_MUNA_VOICES.any { it.id == voice }) voice else "Leda",
            languagePreference = lang,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS] ?: true,
            autoReconnectEnabled = prefs[Keys.AUTO_RECONNECT] ?: true,
            animationsEnabled = prefs[Keys.ANIMATIONS] ?: true,
            mediaControlAllowed = prefs[Keys.MEDIA_CONTROL] ?: true,
            customAvatarUri = prefs[Keys.CUSTOM_AVATAR_URI]
        )
    }

    suspend fun setVoiceName(voiceName: String) {
        context.munaSettingsDataStore.edit { it[Keys.VOICE_NAME] = voiceName }
    }

    suspend fun setLanguagePreference(pref: LanguagePreference) {
        context.munaSettingsDataStore.edit { it[Keys.LANGUAGE_PREF] = pref.name }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.munaSettingsDataStore.edit { it[Keys.SOUND_EFFECTS] = enabled }
    }

    suspend fun setAutoReconnectEnabled(enabled: Boolean) {
        context.munaSettingsDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.munaSettingsDataStore.edit { it[Keys.ANIMATIONS] = enabled }
    }

    suspend fun setMediaControlAllowed(allowed: Boolean) {
        context.munaSettingsDataStore.edit { it[Keys.MEDIA_CONTROL] = allowed }
    }

    suspend fun setCustomAvatarUri(uri: String?) {
        context.munaSettingsDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_AVATAR_URI)
            } else {
                prefs[Keys.CUSTOM_AVATAR_URI] = uri
            }
        }
    }
}
