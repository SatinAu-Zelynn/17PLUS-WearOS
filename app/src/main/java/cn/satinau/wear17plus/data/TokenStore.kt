package cn.satinau.wear17plus.data

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

private val Context.dataStore by preferencesDataStore(name = "plus17_wear_store")

class TokenStore(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    companion object {
        private val KEY_TOKEN = stringPreferencesKey("auth_token")
        private val KEY_USER = stringPreferencesKey("auth_user")
        private val KEY_STATE = stringPreferencesKey("cached_state")
    }

    val tokenFlow: Flow<String?> = context.dataStore.data.map { it[KEY_TOKEN] }

    val userFlow: Flow<SatinAuUser?> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER]?.let { runCatching { json.decodeFromString<SatinAuUser>(it) }.getOrNull() }
    }

    val cachedStateFlow: Flow<Plus17State> = context.dataStore.data.map { prefs ->
        prefs[KEY_STATE]?.let { runCatching { json.decodeFromString<Plus17State>(it) }.getOrNull() }
            ?: Plus17State()
    }

    suspend fun getValidToken(): String? {
        val token = tokenFlow.first() ?: return null
        if (!isTokenNotExpired(token)) {
            clearAuth()
            return null
        }
        return token
    }

    private fun isTokenNotExpired(token: String): Boolean {
        return runCatching {
            val decoded = String(Base64.decode(token, Base64.DEFAULT), Charsets.UTF_8)
            val exp = json.parseToJsonElement(decoded).jsonObject["exp"]?.jsonPrimitive?.longOrNull
            exp == null || exp > System.currentTimeMillis()
        }.getOrDefault(false)
    }

    suspend fun saveAuth(token: String, user: SatinAuUser?) {
        context.dataStore.edit { prefs ->
            prefs[KEY_TOKEN] = token
            if (user != null) {
                prefs[KEY_USER] = json.encodeToString(user)
            }
        }
    }

    suspend fun saveCachedState(state: Plus17State) {
        context.dataStore.edit { prefs ->
            prefs[KEY_STATE] = json.encodeToString(state)
        }
    }

    suspend fun clearAuth() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_TOKEN)
            prefs.remove(KEY_USER)
        }
    }
}
