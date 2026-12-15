package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.WipeConfig
import com.example.model.WipeHistoryRecord
import com.example.model.WipePattern
import com.example.model.WipeScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.wipeDataStore: DataStore<Preferences> by preferencesDataStore(name = "space_wiper_prefs")

data class StoredSettings(
    val config: WipeConfig = WipeConfig(),
    val darkTheme: Boolean = true,
    val history: List<WipeHistoryRecord> = emptyList(),
    val checkedPreSaleIds: Set<String> = emptySet(),
)

class WipePreferencesRepository(private val context: Context) {

    private object Keys {
        val PLANNED_PASSES = intPreferencesKey("planned_passes")
        val INFINITE_LOOP = booleanPreferencesKey("infinite_loop")
        val PATTERN = stringPreferencesKey("pattern")
        val SCOPE = stringPreferencesKey("scope")
        val SAFETY_RESERVE_MB = intPreferencesKey("safety_reserve_mb")
        val FORCE_FSYNC = booleanPreferencesKey("force_fsync")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HISTORY_JSON = stringPreferencesKey("history_json")
        val PRESALE_CHECKED_IDS = stringSetPreferencesKey("presale_checked_ids")
    }

    val settingsFlow: Flow<StoredSettings> = context.wipeDataStore.data.map { prefs ->
        val pattern = prefs[Keys.PATTERN]?.let { name ->
            runCatching { WipePattern.valueOf(name) }.getOrNull()
        } ?: WipePattern.ALTERNATING

        val scope = prefs[Keys.SCOPE]?.let { name ->
            runCatching { WipeScope.valueOf(name) }.getOrNull()
        } ?: WipeScope.FULL_FREE

        val config = WipeConfig(
            plannedPasses = (prefs[Keys.PLANNED_PASSES] ?: 3).coerceIn(1, 50),
            isInfiniteLoop = prefs[Keys.INFINITE_LOOP] ?: false,
            pattern = pattern,
            scope = scope,
            safetyReserveMb = (prefs[Keys.SAFETY_RESERVE_MB] ?: 256).coerceIn(64, 2048),
            forceFsync = prefs[Keys.FORCE_FSYNC] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
        )

        val history = decodeHistory(prefs[Keys.HISTORY_JSON])
        val checkedPreSaleIds = prefs[Keys.PRESALE_CHECKED_IDS] ?: emptySet()

        StoredSettings(
            config = config,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            history = history,
            checkedPreSaleIds = checkedPreSaleIds,
        )
    }

    suspend fun saveConfig(config: WipeConfig) {
        context.wipeDataStore.edit { prefs ->
            prefs[Keys.PLANNED_PASSES] = config.plannedPasses.coerceIn(1, 50)
            prefs[Keys.INFINITE_LOOP] = config.isInfiniteLoop
            prefs[Keys.PATTERN] = config.pattern.name
            prefs[Keys.SCOPE] = config.scope.name
            prefs[Keys.SAFETY_RESERVE_MB] = config.safetyReserveMb.coerceIn(64, 2048)
            prefs[Keys.FORCE_FSYNC] = config.forceFsync
            prefs[Keys.KEEP_SCREEN_ON] = config.keepScreenOn
        }
    }

    suspend fun saveDarkTheme(darkTheme: Boolean) {
        context.wipeDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = darkTheme
        }
    }

    suspend fun addHistoryRecord(record: WipeHistoryRecord) {
        context.wipeDataStore.edit { prefs ->
            val current = decodeHistory(prefs[Keys.HISTORY_JSON]).toMutableList()
            current.add(0, record)
            val trimmed = current.take(40)
            prefs[Keys.HISTORY_JSON] = encodeHistory(trimmed)
        }
    }

    suspend fun clearHistory() {
        context.wipeDataStore.edit { prefs ->
            prefs[Keys.HISTORY_JSON] = "[]"
        }
    }

    suspend fun togglePreSaleChecklistItem(itemId: String) {
        context.wipeDataStore.edit { prefs ->
            val current = (prefs[Keys.PRESALE_CHECKED_IDS] ?: emptySet()).toMutableSet()
            if (!current.add(itemId)) {
                current.remove(itemId)
            }
            prefs[Keys.PRESALE_CHECKED_IDS] = current
        }
    }

    suspend fun markPreSaleChecklistItemChecked(itemId: String) {
        context.wipeDataStore.edit { prefs ->
            val current = (prefs[Keys.PRESALE_CHECKED_IDS] ?: emptySet()).toMutableSet()
            current.add(itemId)
            prefs[Keys.PRESALE_CHECKED_IDS] = current
        }
    }

    suspend fun resetPreSaleChecklist() {
        context.wipeDataStore.edit { prefs ->
            prefs[Keys.PRESALE_CHECKED_IDS] = emptySet()
        }
    }

    private fun encodeHistory(records: List<WipeHistoryRecord>): String {
        val array = JSONArray()
        records.forEach { r ->
            val obj = JSONObject().apply {
                put("id", r.id)
                put("ts", r.timestampMillis)
                put("pattern", r.patternLabel)
                put("completed", r.passesCompleted)
                put("planned", r.plannedPasses ?: -1)
                put("bytes", r.totalBytesWritten)
                put("avg", r.avgSpeedMbPerSec)
                put("peak", r.peakSpeedMbPerSec)
                put("duration", r.durationMillis)
                put("status", r.statusLabel)
                put("ok", r.isCompleted)
                put("fullSpace", r.isFullSpaceWipe)
                put("highEntropy", r.usesHighEntropyPattern)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeHistory(raw: String?): List<WipeHistoryRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val plannedRaw = obj.optInt("planned", -1)
                    val patternLabel = obj.optString("pattern", "DoD 交替")
                    add(
                        WipeHistoryRecord(
                            id = obj.optLong("id", i.toLong()),
                            timestampMillis = obj.optLong("ts", 0L),
                            patternLabel = patternLabel,
                            passesCompleted = obj.optInt("completed", 0),
                            plannedPasses = if (plannedRaw > 0) plannedRaw else null,
                            totalBytesWritten = obj.optLong("bytes", 0L),
                            avgSpeedMbPerSec = obj.optDouble("avg", 0.0),
                            peakSpeedMbPerSec = obj.optDouble("peak", 0.0),
                            durationMillis = obj.optLong("duration", 0L),
                            statusLabel = obj.optString("status", "已完成"),
                            isCompleted = obj.optBoolean("ok", true),
                            isFullSpaceWipe = obj.optBoolean("fullSpace", false),
                            usesHighEntropyPattern = obj.optBoolean(
                                "highEntropy",
                                patternLabel.contains("随机") || patternLabel.contains("DoD")
                            ),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
