package com.statussaver.app.data

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.statussaver.app.R
import org.json.JSONArray
import org.json.JSONObject

enum class GridColumnOption(
    val prefKey: String,
    @StringRes val labelRes: Int,
    val fixedCount: Int?
) {
    AUTO("auto", R.string.grid_columns_auto, null),
    TWO("2", R.string.grid_columns_2, 2),
    THREE("3", R.string.grid_columns_3, 3),
    FOUR("4", R.string.grid_columns_4, 4);

    companion object {
        fun fromKey(key: String?): GridColumnOption {
            return entries.firstOrNull { it.prefKey == key } ?: AUTO
        }
    }
}

@Immutable
data class DirectChatHistoryEntry(
    val countryCode: String,
    val rawPhone: String,
    val normalizedPhone: String,
    val timestamp: Long
)

object AppPreferences {
    private const val PREFS_NAME = "status_saver_prefs"
    private const val KEY_GRID_COLUMNS = "pref_grid_columns"
    private const val KEY_MUTE_VIDEO_DEFAULT = "pref_mute_video_default"
    private const val KEY_DIRECT_CHAT_HISTORY = "pref_direct_chat_history"
    private const val MAX_HISTORY_ENTRIES = 10

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getGridColumns(context: Context): GridColumnOption {
        val raw = prefs(context).getString(KEY_GRID_COLUMNS, null)
        return GridColumnOption.fromKey(raw)
    }

    fun setGridColumns(context: Context, option: GridColumnOption) {
        prefs(context).edit().putString(KEY_GRID_COLUMNS, option.prefKey).apply()
    }

    fun getMuteVideoByDefault(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_MUTE_VIDEO_DEFAULT, false)
    }

    fun setMuteVideoByDefault(context: Context, muted: Boolean) {
        prefs(context).edit().putBoolean(KEY_MUTE_VIDEO_DEFAULT, muted).apply()
    }

    fun getDirectChatHistory(context: Context): List<DirectChatHistoryEntry> {
        val raw = prefs(context).getString(KEY_DIRECT_CHAT_HISTORY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val normalized = obj.optString("normalizedPhone")
                    if (normalized.isBlank()) continue
                    add(
                        DirectChatHistoryEntry(
                            countryCode = obj.optString("countryCode", "62"),
                            rawPhone = obj.optString("rawPhone", normalized),
                            normalizedPhone = normalized,
                            timestamp = obj.optLong("timestamp", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addDirectChatHistory(
        context: Context,
        entry: DirectChatHistoryEntry
    ): List<DirectChatHistoryEntry> {
        val existing = getDirectChatHistory(context)
            .filterNot { it.normalizedPhone == entry.normalizedPhone }
        val updated = (listOf(entry) + existing).take(MAX_HISTORY_ENTRIES)
        saveHistory(context, updated)
        return updated
    }

    fun removeDirectChatHistory(
        context: Context,
        normalizedPhone: String
    ): List<DirectChatHistoryEntry> {
        val updated = getDirectChatHistory(context)
            .filterNot { it.normalizedPhone == normalizedPhone }
        saveHistory(context, updated)
        return updated
    }

    fun clearDirectChatHistory(context: Context) {
        prefs(context).edit().remove(KEY_DIRECT_CHAT_HISTORY).apply()
    }

    private fun saveHistory(context: Context, entries: List<DirectChatHistoryEntry>) {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject().apply {
                put("countryCode", entry.countryCode)
                put("rawPhone", entry.rawPhone)
                put("normalizedPhone", entry.normalizedPhone)
                put("timestamp", entry.timestamp)
            }
            array.put(obj)
        }
        prefs(context).edit().putString(KEY_DIRECT_CHAT_HISTORY, array.toString()).apply()
    }
}
