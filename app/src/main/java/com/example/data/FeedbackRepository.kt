package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.BetaFeedbackEntry
import com.example.model.FeedbackCategory
import org.json.JSONArray
import org.json.JSONObject

class FeedbackRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("marquez_beta_feedback", Context.MODE_PRIVATE)

    fun loadAll(): List<BetaFeedbackEntry> {
        val raw = prefs.getString(KEY_FEEDBACK_LIST, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        BetaFeedbackEntry(
                            id = o.optString("id"),
                            timestampMillis = o.optLong("ts"),
                            rating = o.optInt("rating", 5).coerceIn(1, 5),
                            category = runCatching {
                                FeedbackCategory.valueOf(o.optString("category"))
                            }.getOrDefault(FeedbackCategory.LAYOUT),
                            message = o.optString("message"),
                            deviceSummary = o.optString("device")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun add(entry: BetaFeedbackEntry): List<BetaFeedbackEntry> {
        val updated = (listOf(entry) + loadAll()).take(40)
        saveAll(updated)
        return updated
    }

    fun clearAll() {
        prefs.edit().remove(KEY_FEEDBACK_LIST).apply()
    }

    private fun saveAll(entries: List<BetaFeedbackEntry>) {
        val arr = JSONArray().apply {
            entries.forEach { e ->
                put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("ts", e.timestampMillis)
                        put("rating", e.rating)
                        put("category", e.category.name)
                        put("message", e.message)
                        put("device", e.deviceSummary)
                    }
                )
            }
        }
        prefs.edit().putString(KEY_FEEDBACK_LIST, arr.toString()).apply()
    }

    companion object {
        private const val KEY_FEEDBACK_LIST = "beta_feedback_entries_v1"
    }
}
