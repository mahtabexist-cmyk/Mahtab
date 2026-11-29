package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hsc_mission_prefs")

class UserPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val REVISION_SCHEDULE_MODE = stringPreferencesKey("revision_schedule_mode")
        val REVISION_REMINDER_ENABLED = booleanPreferencesKey("revision_reminder_enabled")
        val REVISION_REMINDER_HOUR = intPreferencesKey("revision_reminder_hour")
        val REVISION_REMINDER_MINUTE = intPreferencesKey("revision_reminder_minute")
        val SOUND_BOOST_PERCENT = intPreferencesKey("sound_boost_percent")
        val ACTIVE_MENTOR_CONVERSATION_ID = longPreferencesKey("active_mentor_conversation_id")
        val LAST_CLOUD_SYNC_AT = longPreferencesKey("last_cloud_sync_at")
        val LAST_WATCH_COURSE_ID = longPreferencesKey("last_watch_course_id")
        val WATCH_PLAYBACK_POSITIONS = stringPreferencesKey("watch_playback_positions")
        val PREFERRED_GEMINI_MODEL = stringPreferencesKey("preferred_gemini_model")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val geminiApiKey: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.GEMINI_API_KEY]?.trim().orEmpty()
    }

    val preferredGeminiModel: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_GEMINI_MODEL]?.trim().orEmpty()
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

    val activeMentorConversationId: Flow<Long> = context.dataStore.data.map { prefs ->
        (prefs[Keys.ACTIVE_MENTOR_CONVERSATION_ID] ?: 0L).coerceAtLeast(0L)
    }

    val lastCloudSyncAt: Flow<Long> = context.dataStore.data.map { prefs ->
        (prefs[Keys.LAST_CLOUD_SYNC_AT] ?: 0L).coerceAtLeast(0L)
    }

    val lastWatchCourseId: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_WATCH_COURSE_ID]?.takeIf { it > 0L }
    }

    val watchPlaybackPositions: Flow<Map<String, Int>> = context.dataStore.data.map { prefs ->
        parsePlaybackPositionsJson(prefs[Keys.WATCH_PLAYBACK_POSITIONS].orEmpty())
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setActiveMentorConversationId(id: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_MENTOR_CONVERSATION_ID] = id.coerceAtLeast(0L)
        }
    }

    suspend fun setLastCloudSyncAt(timestampMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_CLOUD_SYNC_AT] = timestampMs.coerceAtLeast(0L)
        }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            val cleaned = apiKey.trim()
            val prev = prefs[Keys.GEMINI_API_KEY]?.trim().orEmpty()
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.GEMINI_API_KEY)
                prefs.remove(Keys.PREFERRED_GEMINI_MODEL)
            } else {
                prefs[Keys.GEMINI_API_KEY] = cleaned
                if (prev != cleaned) {
                    prefs.remove(Keys.PREFERRED_GEMINI_MODEL)
                }
            }
        }
    }

    suspend fun setPreferredGeminiModel(modelName: String) {
        context.dataStore.edit { prefs ->
            val cleaned = modelName.trim()
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.PREFERRED_GEMINI_MODEL)
            } else {
                prefs[Keys.PREFERRED_GEMINI_MODEL] = cleaned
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

    suspend fun setLastWatchCourseId(courseId: Long?) {
        context.dataStore.edit { prefs ->
            if (courseId != null && courseId > 0L) {
                prefs[Keys.LAST_WATCH_COURSE_ID] = courseId
            } else {
                prefs.remove(Keys.LAST_WATCH_COURSE_ID)
            }
        }
    }

    suspend fun saveWatchPlaybackPosition(videoId: String, positionSeconds: Int) {
        val cleanId = videoId.trim()
        if (cleanId.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = parsePlaybackPositionsJson(prefs[Keys.WATCH_PLAYBACK_POSITIONS].orEmpty()).toMutableMap()
            current.remove(cleanId)
            if (positionSeconds > 0) {
                current[cleanId] = positionSeconds
            }
            while (current.size > 50) {
                val oldestKey = current.keys.firstOrNull() ?: break
                current.remove(oldestKey)
            }
            val json = org.json.JSONObject()
            current.forEach { (k, v) -> json.put(k, v) }
            prefs[Keys.WATCH_PLAYBACK_POSITIONS] = json.toString()
        }
    }

    companion object {
        fun parsePlaybackPositionsJson(raw: String): Map<String, Int> {
            if (raw.isBlank()) return emptyMap()
            return try {
                val obj = org.json.JSONObject(raw)
                val map = linkedMapOf<String, Int>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val sec = obj.optInt(key, 0)
                    if (key.isNotBlank() && sec > 0) {
                        map[key] = sec
                    }
                }
                map
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }
}
