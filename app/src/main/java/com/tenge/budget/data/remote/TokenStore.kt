package com.tenge.budget.data.remote

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.cloudDataStore by preferencesDataStore(name = "cloud_session")

/** What's known locally about the signed-in cloud account, without re-hitting the server. */
data class CloudSession(val token: String, val userId: Long, val username: String)

/**
 * Persists the JWT (and a little user info) in DataStore so a login survives the app being
 * killed and restarted - the access token is otherwise only ever held in memory. [AuthInterceptor]
 * reads [tokenNow] on every outgoing request; the rest of the app observes [session] instead.
 */
class TokenStore(private val context: Context) {

    private object Keys {
        val TOKEN = stringPreferencesKey("access_token")
        val USER_ID = longPreferencesKey("user_id")
        val USERNAME = stringPreferencesKey("username")
    }

    val session: Flow<CloudSession?> = context.cloudDataStore.data.map { prefs ->
        val token = prefs[Keys.TOKEN]
        val userId = prefs[Keys.USER_ID]
        val username = prefs[Keys.USERNAME]
        if (token != null && userId != null && username != null) CloudSession(token, userId, username) else null
    }

    suspend fun tokenNow(): String? = session.first()?.token

    suspend fun save(token: String, userId: Long, username: String) {
        context.cloudDataStore.edit { prefs ->
            prefs[Keys.TOKEN] = token
            prefs[Keys.USER_ID] = userId
            prefs[Keys.USERNAME] = username
        }
    }

    suspend fun clear() {
        context.cloudDataStore.edit { it.clear() }
    }
}
