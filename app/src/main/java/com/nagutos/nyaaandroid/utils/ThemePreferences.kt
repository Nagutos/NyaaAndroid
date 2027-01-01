package com.nagutos.nyaaandroid.utils

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nagutos.nyaaandroid.model.NyaaSite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private val Context.dataStore by preferencesDataStore(name = "settings")

enum class AppTheme {
    LIGHT,
    DARK,
    AMOLED,
    SYSTEM
}

/** In-app language override. SYSTEM follows the device locale; the others force a locale. */
enum class AppLanguage(val languageTag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    FRENCH("fr")
}

private val THEME_KEY = stringPreferencesKey("app_theme")
private val LANGUAGE_KEY = stringPreferencesKey("app_language")
private val SITE_KEY = stringPreferencesKey("app_site")
private val SUKEBEI_ENABLED_KEY = booleanPreferencesKey("sukebei_enabled")
private val RELEASE_ALERTS_KEY = booleanPreferencesKey("release_alerts")
private fun lastSeenKey(searchId: Int) = longPreferencesKey("release_alert_last_$searchId")

class ThemePreferences(private val context: Context) {

    // Read theme
    val themeFlow: Flow<AppTheme> = context.dataStore.data
        .map { preferences ->
            try {
                val themeName = preferences[THEME_KEY] ?: AppTheme.SYSTEM.name
                AppTheme.valueOf(themeName)
            } catch (_: Exception) {
                AppTheme.SYSTEM
            }
        }

    // Save theme
    suspend fun setTheme(theme: AppTheme) {
        context.dataStore.edit { preferences ->
            preferences[THEME_KEY] = theme.name
        }
    }

    // Read language
    val languageFlow: Flow<AppLanguage> = context.dataStore.data
        .map { preferences ->
            try {
                AppLanguage.valueOf(preferences[LANGUAGE_KEY] ?: AppLanguage.SYSTEM.name)
            } catch (_: Exception) {
                AppLanguage.SYSTEM
            }
        }

    // Save language
    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { preferences ->
            preferences[LANGUAGE_KEY] = language.name
        }
    }

    // Read active index (Nyaa vs Sukebei)
    val siteFlow: Flow<NyaaSite> = context.dataStore.data
        .map { preferences ->
            try {
                NyaaSite.valueOf(preferences[SITE_KEY] ?: NyaaSite.NYAA.name)
            } catch (_: Exception) {
                NyaaSite.NYAA
            }
        }

    // Save active index
    suspend fun setSite(site: NyaaSite) {
        context.dataStore.edit { preferences ->
            preferences[SITE_KEY] = site.name
        }
    }

    // Whether the Sukebei (18+) index is available. Off by default so it is strictly opt-in;
    // when off, the Sukebei tab is hidden from the navigation bar.
    val sukebeiEnabledFlow: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[SUKEBEI_ENABLED_KEY] ?: false }

    suspend fun setSukebeiEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[SUKEBEI_ENABLED_KEY] = enabled
        }
    }

    // Off by default: checking saved searches in the background is the user's choice.
    val releaseAlertsFlow: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[RELEASE_ALERTS_KEY] ?: false }

    suspend fun setReleaseAlerts(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[RELEASE_ALERTS_KEY] = enabled }
    }

    /** Number of the newest torrent already seen for a saved search, null before its first check. */
    suspend fun lastSeenRelease(searchId: Int): Long? = context.dataStore.data.first()[lastSeenKey(searchId)]

    suspend fun setLastSeenRelease(searchId: Int, torrentNumber: Long) {
        context.dataStore.edit { preferences -> preferences[lastSeenKey(searchId)] = torrentNumber }
    }

    suspend fun clearLastSeenRelease(searchId: Int) {
        context.dataStore.edit { preferences -> preferences.remove(lastSeenKey(searchId)) }
    }
}

/**
 * Synchronous read of the saved language, used from Activity.attachBaseContext where a
 * suspending read is not possible. This is a fast local DataStore read done once at startup.
 */
fun readSavedLanguage(context: Context): AppLanguage = runBlocking {
    try {
        val preferences = context.dataStore.data.first()
        AppLanguage.valueOf(preferences[LANGUAGE_KEY] ?: AppLanguage.SYSTEM.name)
    } catch (_: Exception) {
        AppLanguage.SYSTEM
    }
}
