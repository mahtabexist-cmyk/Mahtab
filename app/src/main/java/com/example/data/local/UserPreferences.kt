package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hsc_mission_prefs")

class UserPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WATCH_PLAYBACK_MODE = stringPreferencesKey("watch_playback_mode")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val REVISION_SCHEDULE_MODE = stringPreferencesKey("revision_schedule_mode")
        val REVISION_REMINDER_ENABLED = booleanPreferencesKey("revision_reminder_enabled")
        val REVISION_REMINDER_HOUR = intPreferencesKey("revision_reminder_hour")
        val REVISION_REMINDER_MINUTE = intPreferencesKey("revision_reminder_minute")
        val SOUND_BOOST_PERCENT = intPreferencesKey("sound_boost_percent")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val watchPlaybackMode: Flow<WatchPlaybackMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.WATCH_PLAYBACK_MODE] ?: WatchPlaybackMode.IN_APP_EMBED.name
        runCatching { WatchPlaybackMode.valueOf(raw) }.getOrDefault(WatchPlaybackMode.IN_APP_EMBED)
    }

    val geminiApiKey: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.GEMINI_API_KEY]?.trim().orEmpty()
    }

    val revisionScheduleMode: Flow<RevisionScheduleMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.REVISION_SCHEDULE_MODE] ?: RevisionScheduleMode.AUTO_WEEKLY_7D.name
        runCatching { RevisionScheduleMode.valueOf(raw) }.getOrDefault(RevisionScheduleMode.AUTO_WEEKLY_7D)
    }

    val revisionReminderEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.REVISION_REMINDER_ENABLED] ?: false
    }

    val revisionReminderTime: Flow<Pair<Int, Int>> = context.dataStore.data.map { prefs ->
        val hour = (prefs[Keys.REVISION_REMINDER_HOUR] ?: 20).coerceIn(0, 23)
        val minute = (prefs[Keys.REVISION_REMINDER_MINUTE] ?: 0).coerceIn(0, 59)
        hour to minute
    }

    val soundBoostPercent: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.SOUND_BOOST_PERCENT] ?: 100).coerceIn(100, 200)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setWatchPlaybackMode(mode: WatchPlaybackMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WATCH_PLAYBACK_MODE] = mode.name
        }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            val cleaned = apiKey.trim()
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.GEMINI_API_KEY)
            } else {
                prefs[Keys.GEMINI_API_KEY] = cleaned
            }
        }
    }

    suspend fun setRevisionScheduleMode(mode: RevisionScheduleMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REVISION_SCHEDULE_MODE] = mode.name
        }
    }

    suspend fun setRevisionReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REVISION_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setRevisionReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REVISION_REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.REVISION_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setSoundBoostPercent(percent: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SOUND_BOOST_PERCENT] = percent.coerceIn(100, 200)
        }
    }
}
