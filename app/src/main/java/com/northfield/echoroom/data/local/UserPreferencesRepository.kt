package com.northfield.echoroom.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.northfield.echoroom.domain.MicCalibrationCurve
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.echoRoomDataStore: DataStore<Preferences> by preferencesDataStore(name = "echoroom_prefs")

data class StudioPreferences(
    val activeRoomId: String = "studio-a",
    val preferUnprocessedAudio: Boolean = true,
    val useMetricUnits: Boolean = false,
    val useDynamicColor: Boolean = false,
    val previewProEnabled: Boolean = false,
    val micCalibration: MicCalibrationCurve? = null,
    val lastSyncedEpochMs: Long? = null,
)

class UserPreferencesRepository(
    private val context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private object Keys {
        val activeRoomId = stringPreferencesKey("active_room_id")
        val preferUnprocessed = booleanPreferencesKey("prefer_unprocessed")
        val useMetric = booleanPreferencesKey("use_metric")
        val useDynamicColor = booleanPreferencesKey("use_dynamic_color")
        val previewPro = booleanPreferencesKey("preview_pro")
        val micCalibrationJson = stringPreferencesKey("mic_calibration_json")
        val lastSynced = stringPreferencesKey("last_synced_epoch")
    }

    val preferencesFlow: Flow<StudioPreferences> =
        context.echoRoomDataStore.data.map { prefs -> mapPrefs(prefs) }

    suspend fun getSnapshot(): StudioPreferences =
        withContext(Dispatchers.IO) {
            mapPrefs(context.echoRoomDataStore.data.first())
        }

    suspend fun setActiveRoomId(roomId: String) {
        withContext(Dispatchers.IO) {
            context.echoRoomDataStore.edit { it[Keys.activeRoomId] = roomId }
        }
    }

    suspend fun setPreferUnprocessed(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            context.echoRoomDataStore.edit { it[Keys.preferUnprocessed] = enabled }
        }
    }

    suspend fun setUseMetricUnits(metric: Boolean) {
        withContext(Dispatchers.IO) {
            context.echoRoomDataStore.edit { it[Keys.useMetric] = metric }
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            context.echoRoomDataStore.edit { it[Keys.useDynamicColor] = enabled }
        }
    }

    suspend fun setPreviewProEnabled(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            context.echoRoomDataStore.edit { it[Keys.previewPro] = enabled }
        }
    }

    suspend fun setMicCalibration(curve: MicCalibrationCurve?) {
        withContext(Dispatchers.IO) {
            context.echoRoomDataStore.edit { prefs ->
                if (curve == null) {
                    prefs.remove(Keys.micCalibrationJson)
                } else {
                    prefs[Keys.micCalibrationJson] = json.encodeToString(curve)
                }
            }
        }
    }

    suspend fun setLastSyncedEpoch(epochMs: Long) {
        withContext(Dispatchers.IO) {
            context.echoRoomDataStore.edit { it[Keys.lastSynced] = epochMs.toString() }
        }
    }

    private fun mapPrefs(prefs: Preferences): StudioPreferences {
        val calJson = prefs[Keys.micCalibrationJson]
        val calCurve =
            calJson?.let { raw ->
                runCatching { json.decodeFromString<MicCalibrationCurve>(raw) }.getOrNull()
            }
        return StudioPreferences(
            activeRoomId = prefs[Keys.activeRoomId] ?: "studio-a",
            preferUnprocessedAudio = prefs[Keys.preferUnprocessed] ?: true,
            useMetricUnits = prefs[Keys.useMetric] ?: false,
            useDynamicColor = prefs[Keys.useDynamicColor] ?: false,
            previewProEnabled = prefs[Keys.previewPro] ?: false,
            micCalibration = calCurve,
            lastSyncedEpochMs = prefs[Keys.lastSynced]?.toLongOrNull(),
        )
    }
}
