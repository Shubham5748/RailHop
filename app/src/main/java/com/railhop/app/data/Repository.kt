package com.railhop.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.railhop.app.domain.AppState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Backend configuration point.
 *
 * RailHop currently runs fully on-device (local persistence below). When the
 * hosted backend is ready, set [BASE_URL] to its HTTPS address and swap
 * [LocalRailHopRepository] for a remote implementation of [RailHopRepository]
 * (REST + auth token). The UI and ViewModel only depend on the interface,
 * so no screen code needs to change. See README.md "Production integration".
 */
object ApiConfig {
    /** e.g. "https://api.railhop.in" — empty means local-only mode. */
    const val BASE_URL: String = ""
    val isRemoteEnabled: Boolean get() = BASE_URL.isNotBlank()
}

/**
 * Single source of truth for app data. All mutations go through [update],
 * which must return the new immutable [AppState].
 */
interface RailHopRepository {
    fun observeState(): Flow<AppState>
    suspend fun update(transform: (AppState) -> AppState)
}

private val Context.dataStore by preferencesDataStore(name = "railhop_store")

/**
 * On-device persistence using DataStore. The whole [AppState] is stored as
 * JSON, so profiles, trips, parcels, bookings, messages, notifications,
 * reviews, disputes and payouts all survive app restart.
 */
class LocalRailHopRepository(private val context: Context) : RailHopRepository {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val stateKey = stringPreferencesKey("app_state_json")

    override fun observeState(): Flow<AppState> =
        context.dataStore.data.map { prefs ->
            val raw = prefs[stateKey]
            if (raw.isNullOrBlank()) AppState()
            else runCatching { json.decodeFromString<AppState>(raw) }.getOrDefault(AppState())
        }

    override suspend fun update(transform: (AppState) -> AppState) {
        context.dataStore.edit { prefs ->
            val current = prefs[stateKey]
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { json.decodeFromString<AppState>(it) }.getOrNull() }
                ?: AppState()
            prefs[stateKey] = json.encodeToString(transform(current))
        }
    }
}
