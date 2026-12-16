package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nadiDataStore by preferencesDataStore(name = "nadi_el_fan_prefs")

data class LocalAppSettings(
    val language: String = "en",
    val darkMode: Boolean = true,
    val notifyFriendRequests: Boolean = true,
    val notifyMessages: Boolean = true,
    val notifyRooms: Boolean = true,
    val notifyGifts: Boolean = true
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val NOTIFY_FRIENDS = booleanPreferencesKey("notify_friends")
        val NOTIFY_MESSAGES = booleanPreferencesKey("notify_messages")
        val NOTIFY_ROOMS = booleanPreferencesKey("notify_rooms")
        val NOTIFY_GIFTS = booleanPreferencesKey("notify_gifts")
    }

    val settingsFlow: Flow<LocalAppSettings> = context.nadiDataStore.data.map { prefs ->
        LocalAppSettings(
            language = prefs[Keys.LANGUAGE] ?: "en",
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            notifyFriendRequests = prefs[Keys.NOTIFY_FRIENDS] ?: true,
            notifyMessages = prefs[Keys.NOTIFY_MESSAGES] ?: true,
            notifyRooms = prefs[Keys.NOTIFY_ROOMS] ?: true,
            notifyGifts = prefs[Keys.NOTIFY_GIFTS] ?: true
        )
    }

    suspend fun setLanguage(lang: String) {
        context.nadiDataStore.edit { it[Keys.LANGUAGE] = if (lang == "ar") "ar" else "en" }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.nadiDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setNotifications(
        friends: Boolean,
        messages: Boolean,
        rooms: Boolean,
        gifts: Boolean
    ) {
        context.nadiDataStore.edit {
            it[Keys.NOTIFY_FRIENDS] = friends
            it[Keys.NOTIFY_MESSAGES] = messages
            it[Keys.NOTIFY_ROOMS] = rooms
            it[Keys.NOTIFY_GIFTS] = gifts
        }
    }
}
