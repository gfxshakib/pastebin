package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pastebox_prefs")

data class UserPreferencesState(
    val apiUserKey: String? = null,
    val username: String? = null,
    val accountType: String? = null,
    val defaultFormat: String = "text",
    val defaultExpire: String = "N",
    val defaultPrivacy: Int = 1,
    val themeMode: AppThemeMode = AppThemeMode.DARK
)

class SessionPreferences(private val context: Context) {

    private object Keys {
        val API_USER_KEY = stringPreferencesKey("api_user_key")
        val USERNAME = stringPreferencesKey("username")
        val ACCOUNT_TYPE = stringPreferencesKey("account_type")
        val DEFAULT_FORMAT = stringPreferencesKey("default_format")
        val DEFAULT_EXPIRE = stringPreferencesKey("default_expire")
        val DEFAULT_PRIVACY = intPreferencesKey("default_privacy")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val preferencesFlow: Flow<UserPreferencesState> = context.dataStore.data.map { prefs ->
        UserPreferencesState(
            apiUserKey = prefs[Keys.API_USER_KEY]?.takeIf { it.isNotBlank() },
            username = prefs[Keys.USERNAME]?.takeIf { it.isNotBlank() },
            accountType = prefs[Keys.ACCOUNT_TYPE]?.takeIf { it.isNotBlank() },
            defaultFormat = prefs[Keys.DEFAULT_FORMAT] ?: "text",
            defaultExpire = prefs[Keys.DEFAULT_EXPIRE] ?: "N",
            defaultPrivacy = prefs[Keys.DEFAULT_PRIVACY] ?: 1,
            themeMode = AppThemeMode.fromString(prefs[Keys.THEME_MODE] ?: AppThemeMode.DARK.name)
        )
    }

    suspend fun saveSession(apiUserKey: String, username: String, accountType: String?) {
        context.dataStore.edit { prefs ->
            prefs[Keys.API_USER_KEY] = apiUserKey
            prefs[Keys.USERNAME] = username
            if (accountType != null) {
                prefs[Keys.ACCOUNT_TYPE] = accountType
            }
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.API_USER_KEY)
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.ACCOUNT_TYPE)
        }
    }

    suspend fun updateEditorDefaults(format: String, expire: String, privacy: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_FORMAT] = format
            prefs[Keys.DEFAULT_EXPIRE] = expire
            prefs[Keys.DEFAULT_PRIVACY] = privacy
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }
}
