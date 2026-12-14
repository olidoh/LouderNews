package de.olidoh.loudernews

import android.content.Context
import android.content.SharedPreferences

/**
 * Alle Einstellungen. Verstärkung wird in Zehntel-dB gespeichert
 * (z. B. 60 = +6,0 dB). Bei Apps bedeutet -1 "wie Standard".
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("loudernews", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    var clarity: Boolean
        get() = sp.getBoolean("clarity", true)
        set(v) = sp.edit().putBoolean("clarity", v).apply()

    /** Standard-Verstärkung für alle Apps ohne eigene Einstellung, in Zehntel-dB. */
    var defaultGain: Int
        get() = sp.getInt("default_gain", 0)
        set(v) = sp.edit().putInt("default_gain", v).apply()

    fun appGain(pkg: String): Int = sp.getInt("app_$pkg", -1)

    fun setAppGain(pkg: String, gain: Int) {
        if (gain < 0) sp.edit().remove("app_$pkg").apply()
        else sp.edit().putInt("app_$pkg", gain).apply()
    }

    fun configuredApps(): Set<String> =
        sp.all.keys.filter { it.startsWith("app_") }.map { it.removePrefix("app_") }.toSet()

    /** Verstärkung, die für die gerade aktive App gilt. */
    fun effectiveGain(pkg: String?): Int {
        if (pkg != null) {
            val g = appGain(pkg)
            if (g >= 0) return g
        }
        return defaultGain
    }

    fun register(l: SharedPreferences.OnSharedPreferenceChangeListener) =
        sp.registerOnSharedPreferenceChangeListener(l)

    fun unregister(l: SharedPreferences.OnSharedPreferenceChangeListener) =
        sp.unregisterOnSharedPreferenceChangeListener(l)

    companion object {
        const val MAX_GAIN = 300 // +30 dB

        fun format(gain: Int): String {
            val db = gain / 10.0
            return if (gain % 10 == 0) "+${gain / 10} dB" else "+%.1f dB".format(db)
        }
    }
}
