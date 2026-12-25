package com.allowance.budget

import android.content.Context
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import org.json.JSONArray
import org.json.JSONObject

data class Checkpoint(val t: Long, val label: String, val data: String)

/** Everything is kept in one private SharedPreferences file on the phone. Nothing leaves it. */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("allowance", Context.MODE_PRIVATE)

    fun load(): AppState = sp.getString("state", null)
        ?.let { runCatching { AppState.fromJson(JSONObject(it)) }.getOrNull() }
        ?: AppState.seed(todayStr())

    fun save(s: AppState) { sp.edit().putString("state", s.toJson().toString()).apply() }

    // Before each change, a copy of everything is kept (last 20), so any change can be undone.
    fun history(): List<Checkpoint> = runCatching {
        val a = JSONArray(sp.getString("history", "[]"))
        (0 until a.length()).map { val o = a.getJSONObject(it); Checkpoint(o.getLong("t"), o.getString("label"), o.getString("data")) }
    }.getOrDefault(emptyList())

    fun checkpoint(label: String, s: AppState) {
        val list = listOf(Checkpoint(System.currentTimeMillis(), label, s.toJson(includeTab = false).toString())) + history()
        val a = JSONArray()
        list.take(20).forEach { a.put(JSONObject().put("t", it.t).put("label", it.label).put("data", it.data)) }
        sp.edit().putString("history", a.toString()).apply()
    }

    /** "glass" or "material". Liquid Glass by default where the phone can draw it properly. */
    var style: String
        get() = sp.getString("style", null) ?: if (Build.VERSION.SDK_INT >= 31) "glass" else "material"
        set(v) { sp.edit().putString("style", v).apply() }

    /** "system" (follow the phone), "light", "dark" or "black" (dark with a pure black background). */
    var theme: String
        get() = sp.getString("theme", null) ?: "system"
        set(v) { sp.edit().putString("theme", v).apply() }

    /** "dynamic" (wallpaper colours, Android 12+), a colour theme's name, or a custom colour (ui/Theme.kt). */
    var colors: String
        get() = sp.getString("colors", null) ?: if (Build.VERSION.SDK_INT >= 31) "dynamic" else "latte"
        set(v) { sp.edit().putString("colors", v).apply() }
}

/** The AppCompat night mode for a theme setting. */
fun nightMode(theme: String) = when (theme) {
    "light" -> AppCompatDelegate.MODE_NIGHT_NO
    "dark", "black" -> AppCompatDelegate.MODE_NIGHT_YES
    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
}
