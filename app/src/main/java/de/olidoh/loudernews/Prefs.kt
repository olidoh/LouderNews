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

    init {
        migrateClarity()
    }

    /** "Sprache deutlicher" einer App, oder null = nicht eingestellt (aus). */
    fun appClarity(pkg: String): Boolean? =
        if (sp.contains("clar_$pkg")) sp.getBoolean("clar_$pkg", false) else null

    fun setAppClarity(pkg: String, on: Boolean) =
        sp.edit().putBoolean("clar_$pkg", on).apply()

    fun effectiveClarity(pkg: String?): Boolean =
        pkg?.let { appClarity(it) } ?: false

    /**
     * Bis Version 1.6 galt ein globaler Schalter "clarity", bis 1.7 ein Standard
     * "clarity_default" für alle Apps. Seit 1.8 gibt es nur noch den Schalter pro App.
     * War ein globaler Schalter an, bekommen ihn die Apps mit eigener Verstärkung über 0 dB.
     */
    private fun migrateClarity() {
        if (!sp.contains("clarity") && !sp.contains("clarity_default")) return
        val wasOn = sp.getBoolean("clarity", false) || sp.getBoolean("clarity_default", false)
        val e = sp.edit().remove("clarity").remove("clarity_default")
        if (wasOn) {
            for ((k, v) in sp.all) {
                if (k.startsWith("app_") && v is Int && v > 0) {
                    val pkg = k.removePrefix("app_")
                    if (!sp.contains("clar_$pkg")) e.putBoolean("clar_$pkg", true)
                }
            }
        }
        e.apply()
    }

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
        sp.all.keys.filter { it.startsWith("app_") || it.startsWith("clar_") }
            .map { it.removePrefix("app_").removePrefix("clar_") }.toSet()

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
