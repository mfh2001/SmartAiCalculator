package com.smartcalc.ai.data

import android.content.Context
import com.smartcalc.ai.engine.HistoryCategory
import com.smartcalc.ai.engine.HistoryItem
import com.smartcalc.ai.engine.UnitConverter
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight 100% offline local persistence using SharedPreferences + org.json
 * (no extra database dependencies required).
 */
class HistoryStore(context: Context) {

    private val prefs = context.getSharedPreferences("smart_calc_prefs", Context.MODE_PRIVATE)

    fun loadHistory(): List<HistoryItem> {
        val raw = prefs.getString(KEY_HISTORY, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val category = runCatching {
                        HistoryCategory.valueOf(obj.optString("category", "CALCULATOR"))
                    }.getOrDefault(HistoryCategory.CALCULATOR)
                    add(
                        HistoryItem(
                            id = obj.getString("id"),
                            expression = obj.getString("expression"),
                            result = obj.getString("result"),
                            category = category,
                            timestamp = obj.optLong("timestamp", 0L),
                            summary = obj.optString("summary", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveHistory(items: List<HistoryItem>) {
        val arr = JSONArray()
        items.take(100).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("expression", item.expression)
                    put("result", item.result)
                    put("category", item.category.name)
                    put("timestamp", item.timestamp)
                    put("summary", item.summary)
                }
            )
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun loadCurrencyRates(): Map<String, Double> {
        val raw = prefs.getString(KEY_RATES, null) ?: return UnitConverter.defaultCurrencyRatesPerUsd
        return runCatching {
            val obj = JSONObject(raw)
            val result = UnitConverter.defaultCurrencyRatesPerUsd.toMutableMap()
            obj.keys().forEach { code ->
                val v = obj.optDouble(code, -1.0)
                if (v > 0) result[code] = v
            }
            result
        }.getOrDefault(UnitConverter.defaultCurrencyRatesPerUsd)
    }

    fun saveCurrencyRates(rates: Map<String, Double>) {
        val obj = JSONObject()
        rates.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_RATES, obj.toString()).apply()
    }

    fun loadDarkTheme(): Boolean = prefs.getBoolean(KEY_DARK_THEME, true)

    fun saveDarkTheme(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
    }

    fun loadUseDegrees(): Boolean = prefs.getBoolean(KEY_USE_DEGREES, true)

    fun saveUseDegrees(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_DEGREES, enabled).apply()
    }

    companion object {
        private const val KEY_HISTORY = "history_json"
        private const val KEY_RATES = "currency_rates_json"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_USE_DEGREES = "use_degrees"
    }
}
