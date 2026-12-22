package com.gyuba.shortsblocker

import android.content.Context

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var instagram: Boolean
        get() = prefs.getBoolean("instagram", true)
        set(v) = prefs.edit().putBoolean("instagram", v).apply()

    var youtube: Boolean
        get() = prefs.getBoolean("youtube", true)
        set(v) = prefs.edit().putBoolean("youtube", v).apply()

    var debug: Boolean
        get() = prefs.getBoolean("debug", false)
        set(v) = prefs.edit().putBoolean("debug", v).apply()

    var dmMode: DmMode
        get() = DmMode.entries.firstOrNull { it.name == prefs.getString("dmMode", null) }
            ?: DmMode.ONLY_RECEIVED
        set(v) = prefs.edit().putString("dmMode", v.name).apply()

    fun enabled(pkg: String) = when (pkg) {
        ScreenIds.INSTAGRAM -> instagram
        ScreenIds.YOUTUBE -> youtube
        else -> false
    }
}
