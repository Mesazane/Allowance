package com.allowance.budget

import org.json.JSONArray
import org.json.JSONObject

// The same data the web version keeps, with the same JSON field names, so a backup copied from one
// restores in the other. Amounts are whole rupiah. Dates are "YYYY-MM-DD", months "YYYY-MM".

data class MonthCfg(val amount: Long?, val every: Int, val daily: Long, val monthly: Long? = null)
data class DailyEntry(val from: String, val daily: Long)
data class Recurring(
    val id: String, val name: String, val amount: Long, val every: Int, val start: String,
    val day: Int, val active: Boolean, val spread: Boolean,
)
data class Spend(val id: String, val date: String, val amount: Long, val note: String)
data class Extra(val id: String, val date: String, val amount: Long, val note: String, val mode: String)

data class AppState(
    val start: String,
    val startLeft: Long?,
    val months: Map<String, MonthCfg>,
    val dailyLog: List<DailyEntry>,
    val recurring: List<Recurring>,
    val spend: List<Spend>,
    val extra: List<Extra>,
    val setupDone: Boolean,
    val seen: List<String>,
    val tab: String,
    val lastBackup: String?,
) {
    fun toJson(includeTab: Boolean = true): JSONObject = JSONObject().apply {
        put("v", 3)
        put("start", start)
        put("startLeft", startLeft ?: JSONObject.NULL)
        put("months", JSONObject().apply {
            months.forEach { (k, m) ->
                put(k, JSONObject().apply {
                    if (m.amount != null) put("amount", m.amount)
                    if (m.monthly != null) put("monthly", m.monthly)
                    put("every", m.every)
                    put("daily", m.daily)
                })
            }
        })
        put("dailyLog", JSONArray().apply { dailyLog.forEach { put(JSONObject().put("from", it.from).put("daily", it.daily)) } })
        put("recurring", JSONArray().apply {
            recurring.forEach {
                put(JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount).put("every", it.every)
                    .put("start", it.start).put("day", it.day).put("active", it.active).put("spread", it.spread))
            }
        })
        put("spend", JSONArray().apply { spend.forEach { put(JSONObject().put("id", it.id).put("date", it.date).put("amount", it.amount).put("note", it.note)) } })
        put("extra", JSONArray().apply {
            extra.forEach { put(JSONObject().put("id", it.id).put("date", it.date).put("amount", it.amount).put("note", it.note).put("mode", it.mode)) }
        })
        put("setupDone", setupDone)
        put("seen", JSONArray(seen))
        if (includeTab) put("tab", tab)
        if (lastBackup != null) put("lastBackup", lastBackup)
    }

    companion object {
        fun seed(today: String) = AppState(
            start = today, startLeft = null, months = emptyMap(), dailyLog = emptyList(), recurring = emptyList(),
            spend = emptyList(), extra = emptyList(), setupDone = false, seen = emptyList(), tab = "today", lastBackup = null,
        )

        /** Reads saved data or a backup. Throws if it doesn't look like one. */
        fun fromJson(o: JSONObject): AppState {
            val monthsObj = o.getJSONObject("months")
            val spendArr = o.getJSONArray("spend")
            val recArr = o.getJSONArray("recurring")
            val start = o.getString("start")
            val months = buildMap {
                monthsObj.keys().forEach { k ->
                    val m = monthsObj.getJSONObject(k)
                    put(k, MonthCfg(
                        amount = if (m.has("amount") && !m.isNull("amount")) m.getDouble("amount").toLong() else null,
                        every = m.optInt("every", 1).coerceAtLeast(1),
                        daily = m.optDouble("daily", 0.0).toLong(),
                        monthly = if (m.has("monthly") && !m.isNull("monthly")) m.getDouble("monthly").toLong() else null,
                    ))
                }
            }
            val log = o.optJSONArray("dailyLog")?.let { a ->
                (0 until a.length()).map { val e = a.getJSONObject(it); DailyEntry(e.getString("from"), e.optDouble("daily", 0.0).toLong()) }
            } ?: months.keys.sorted().map { k ->
                // Older data: turn per-month daily budgets into the timeline.
                DailyEntry(if (k == start.take(7)) start else "$k-01", months[k]?.daily ?: 0)
            }
            val recurring = (0 until recArr.length()).map {
                val r = recArr.getJSONObject(it)
                Recurring(
                    id = r.optString("id", uid()), name = r.optString("name"), amount = r.optDouble("amount", 0.0).toLong(),
                    every = r.optInt("every", 1).coerceAtLeast(1), start = r.optString("start", start.take(7)),
                    day = r.optInt("day", 0), active = r.optBoolean("active", true), spread = r.optBoolean("spread", true),
                )
            }
            val spend = (0 until spendArr.length()).map {
                val e = spendArr.getJSONObject(it)
                Spend(e.optString("id", uid()), e.getString("date"), e.optDouble("amount", 0.0).toLong(), e.optString("note", ""))
            }
            val extra = o.optJSONArray("extra")?.let { a ->
                (0 until a.length()).map {
                    val e = a.getJSONObject(it)
                    Extra(e.optString("id", uid()), e.getString("date"), e.optDouble("amount", 0.0).toLong(), e.optString("note", ""), e.optString("mode", "today"))
                }
            } ?: emptyList()
            val seen = o.optJSONArray("seen")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            return AppState(
                start = start,
                startLeft = if (o.has("startLeft") && !o.isNull("startLeft")) o.getDouble("startLeft").toLong() else null,
                months = months, dailyLog = log, recurring = recurring, spend = spend, extra = extra,
                setupDone = if (o.has("setupDone")) o.getBoolean("setupDone") else !o.optBoolean("example", false),
                seen = seen, tab = o.optString("tab", "today"),
                lastBackup = if (o.has("lastBackup") && !o.isNull("lastBackup")) o.getString("lastBackup") else null,
            )
        }
    }
}

fun uid(): String = java.lang.Long.toString((Math.random() * 1e12).toLong(), 36) + java.lang.Long.toString(System.currentTimeMillis(), 36)
