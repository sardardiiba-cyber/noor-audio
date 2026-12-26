package ir.noor.audio.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "noor_settings")

enum class ThemeChoice { DARK, LIGHT, SYSTEM }

data class Settings(val theme: ThemeChoice = ThemeChoice.DARK, val readerScale: Float = 1f)

class SettingsRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val scaleKey = floatPreferencesKey("reader_scale")

    val settings: Flow<Settings> = context.settingsDataStore.data.map { p ->
        Settings(
            theme = ThemeChoice.entries.firstOrNull { it.name == p[themeKey] } ?: ThemeChoice.DARK,
            readerScale = p[scaleKey] ?: 1f
        )
    }

    suspend fun setTheme(theme: ThemeChoice) {
        context.settingsDataStore.edit { it[themeKey] = theme.name }
    }

    suspend fun setReaderScale(scale: Float) {
        context.settingsDataStore.edit { it[scaleKey] = scale.coerceIn(0.85f, 1.6f) }
    }
}
