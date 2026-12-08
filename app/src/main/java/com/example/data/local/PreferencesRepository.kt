package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppPreferences
import com.example.data.model.ReadingPaperTheme
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nurkalem_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val DEFAULT_E2EE = booleanPreferencesKey("default_e2ee")
        val VAULT_SALT = stringPreferencesKey("vault_salt")
        val STYLUS_PRESSURE = floatPreferencesKey("stylus_pressure")
        val STYLUS_PALM_REJECTION = booleanPreferencesKey("stylus_palm_rejection")
        val STYLUS_TILT_SHADING = booleanPreferencesKey("stylus_tilt_shading")
        val STYLUS_SMOOTHING = floatPreferencesKey("stylus_smoothing")
        val READING_FONT_SIZE = floatPreferencesKey("reading_font_size")
        val READING_LINE_HEIGHT = floatPreferencesKey("reading_line_height")
        val READING_SERIF = booleanPreferencesKey("reading_serif")
        val READING_PAPER_THEME = stringPreferencesKey("reading_paper_theme")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = AppThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                ?: AppThemeMode.SYSTEM,
            offlineMode = prefs[Keys.OFFLINE_MODE] ?: false,
            defaultE2ee = prefs[Keys.DEFAULT_E2EE] ?: false,
            vaultSalt = prefs[Keys.VAULT_SALT] ?: "",
            stylusPressureSensitivity = prefs[Keys.STYLUS_PRESSURE] ?: 1.15f,
            stylusPalmRejection = prefs[Keys.STYLUS_PALM_REJECTION] ?: true,
            stylusTiltShading = prefs[Keys.STYLUS_TILT_SHADING] ?: true,
            stylusSmoothing = prefs[Keys.STYLUS_SMOOTHING] ?: 0.65f,
            readingFontSizeSp = prefs[Keys.READING_FONT_SIZE] ?: 19f,
            readingLineHeightMultiplier = prefs[Keys.READING_LINE_HEIGHT] ?: 1.65f,
            readingSerifFont = prefs[Keys.READING_SERIF] ?: true,
            readingPaperTheme = ReadingPaperTheme.entries.firstOrNull {
                it.name == prefs[Keys.READING_PAPER_THEME]
            } ?: ReadingPaperTheme.SEPIA
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setOfflineMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OFFLINE_MODE] = enabled }
    }

    suspend fun setDefaultE2ee(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_E2EE] = enabled }
    }

    suspend fun setVaultSalt(salt: String) {
        context.dataStore.edit { it[Keys.VAULT_SALT] = salt }
    }

    suspend fun updateStylusSettings(
        pressureSensitivity: Float,
        palmRejection: Boolean,
        tiltShading: Boolean,
        smoothing: Float
    ) {
        context.dataStore.edit {
            it[Keys.STYLUS_PRESSURE] = pressureSensitivity.coerceIn(0.4f, 2.2f)
            it[Keys.STYLUS_PALM_REJECTION] = palmRejection
            it[Keys.STYLUS_TILT_SHADING] = tiltShading
            it[Keys.STYLUS_SMOOTHING] = smoothing.coerceIn(0f, 1f)
        }
    }

    suspend fun updateReadingSettings(
        fontSizeSp: Float,
        lineHeightMultiplier: Float,
        serifFont: Boolean,
        paperTheme: ReadingPaperTheme
    ) {
        context.dataStore.edit {
            it[Keys.READING_FONT_SIZE] = fontSizeSp.coerceIn(14f, 30f)
            it[Keys.READING_LINE_HEIGHT] = lineHeightMultiplier.coerceIn(1.2f, 2.2f)
            it[Keys.READING_SERIF] = serifFont
            it[Keys.READING_PAPER_THEME] = paperTheme.name
        }
    }
}
