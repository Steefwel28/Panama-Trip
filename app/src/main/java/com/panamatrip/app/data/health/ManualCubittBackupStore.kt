package com.panamatrip.app.data.health

import android.content.Context
import com.panamatrip.app.domain.health.ManualCubittEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Persistencia offline liviana para respaldos manuales y capturas de relojes
 * cerrados (Cubitt Aura Pro 2) asociados a cada pista por `trackId`.
 */
class ManualCubittBackupStore(
    appContext: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val entries = MutableStateFlow<Map<String, ManualCubittEntry>>(readAllSync())

    fun observe(trackId: String): Flow<ManualCubittEntry?> = entries.map { it[trackId] }

    fun get(trackId: String): ManualCubittEntry? = entries.value[trackId]

    suspend fun save(trackId: String, entry: ManualCubittEntry) = withContext(ioDispatcher) {
        val serialized = encode(entry)
        prefs.edit().putString(keyFor(trackId), serialized).apply()
        entries.value = entries.value + (trackId to entry)
    }

    private fun readAllSync(): Map<String, ManualCubittEntry> = buildMap {
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(KEY_PREFIX) && value is String) {
                val trackId = key.removePrefix(KEY_PREFIX)
                decode(value)?.let { put(trackId, it) }
            }
        }
    }

    private fun keyFor(trackId: String): String = "$KEY_PREFIX$trackId"

    private fun encode(entry: ManualCubittEntry): String = JSONObject().apply {
        entry.steps?.let { put("steps", it) }
        entry.distanceMeters?.let { put("distanceMeters", it) }
        entry.caloriesKcal?.let { put("caloriesKcal", it) }
        entry.avgHeartRateBpm?.let { put("avgHr", it) }
        entry.minHeartRateBpm?.let { put("minHr", it) }
        entry.maxHeartRateBpm?.let { put("maxHr", it) }
        entry.averagePowerWatts?.let { put("power", it) }
        entry.captureUri?.let { put("captureUri", it) }
        put("updatedAt", entry.updatedAtEpochMillis)
    }.toString()

    private fun decode(raw: String): ManualCubittEntry? = runCatching {
        val json = JSONObject(raw)
        ManualCubittEntry(
            steps = json.optIntOrNull("steps"),
            distanceMeters = json.optIntOrNull("distanceMeters"),
            caloriesKcal = json.optIntOrNull("caloriesKcal"),
            avgHeartRateBpm = json.optIntOrNull("avgHr"),
            minHeartRateBpm = json.optIntOrNull("minHr"),
            maxHeartRateBpm = json.optIntOrNull("maxHr"),
            averagePowerWatts = json.optIntOrNull("power"),
            captureUri = json.optString("captureUri").takeIf { it.isNotBlank() },
            updatedAtEpochMillis = json.optLong("updatedAt", 0L),
        )
    }.getOrNull()

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key).takeIf { it > 0 } else null

    private companion object {
        const val PREFS_NAME = "cubitt_manual_backups"
        const val KEY_PREFIX = "track:"
    }
}
