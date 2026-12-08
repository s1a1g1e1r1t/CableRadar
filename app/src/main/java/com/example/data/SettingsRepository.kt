package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cable_radar_prefs")

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    UKRAINIAN("uk"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return entries.firstOrNull { it.code == code } ?: SYSTEM
        }
    }
}

data class ScannerSettings(
    val acFrequencyHz: Int = 50,
    val thresholdMicroTesla: Float = 18f,
    val noiseThresholdMicroTesla: Float = 4.0f,
    val sensitivity: Float = 1.0f,
    val darkTheme: Boolean = true,
    val soundEnabled: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val autoBaseline: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val AC_FREQUENCY_HZ = intPreferencesKey("ac_frequency_hz")
        val THRESHOLD_UT = floatPreferencesKey("threshold_ut")
        val NOISE_THRESHOLD_UT = floatPreferencesKey("noise_threshold_ut")
        val SENSITIVITY = floatPreferencesKey("sensitivity")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val AUTO_BASELINE = booleanPreferencesKey("auto_baseline")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val settingsFlow: Flow<ScannerSettings> = context.dataStore.data.map { prefs ->
        ScannerSettings(
            acFrequencyHz = prefs[Keys.AC_FREQUENCY_HZ] ?: 50,
            thresholdMicroTesla = prefs[Keys.THRESHOLD_UT] ?: 18f,
            noiseThresholdMicroTesla = prefs[Keys.NOISE_THRESHOLD_UT] ?: 4.0f,
            sensitivity = prefs[Keys.SENSITIVITY] ?: 1.0f,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: false,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            autoBaseline = prefs[Keys.AUTO_BASELINE] ?: false,
            appLanguage = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE])
        )
    }

    suspend fun setAcFrequency(hz: Int) {
        context.dataStore.edit { it[Keys.AC_FREQUENCY_HZ] = hz }
    }

    suspend fun setThreshold(threshold: Float) {
        context.dataStore.edit { it[Keys.THRESHOLD_UT] = threshold.coerceIn(5f, 60f) }
    }

    suspend fun setNoiseThreshold(noiseThreshold: Float) {
        context.dataStore.edit { it[Keys.NOISE_THRESHOLD_UT] = noiseThreshold.coerceIn(1f, 15f) }
    }

    suspend fun setSensitivity(sensitivity: Float) {
        context.dataStore.edit { it[Keys.SENSITIVITY] = sensitivity.coerceIn(0.5f, 2.5f) }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setAutoBaseline(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_BASELINE] = enabled }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
    }
}
