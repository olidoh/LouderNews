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

    /**
     * "Sprache deutlicher" für alle Apps ohne eigene Einstellung. Standard: aus.
     * Pro App lässt es sich einzeln einschalten (siehe appClarity).
     */
    var clarityDefault: Boolean
        get() = sp.getBoolean("clarity_default", false)
        set(v) = sp.edit().putBoolean("clarity_default", v).apply()

    /** Eigener Schalter einer App, oder null = wie Standard. */
    fun appClarity(pkg: String): Boolean? =
        if (sp.contains("clar_$pkg")) sp.getBoolean("clar_$pkg", false) else null

    fun setAppClarity(pkg: String, on: Boolean) =
        sp.edit().putBoolean("clar_$pkg", on).apply()

    fun effectiveClarity(pkg: String?): Boolean =
        pkg?.let { appClarity(it) } ?: clarityDefault

    /**
     * Bis Version 1.6 galt ein globaler Schalter für alle Apps. Beim ersten Start
     * danach: war er an, bekommen ihn nur die Apps mit eigener Verstärkung über 0 dB.
     */
    private fun migrateClarity() {
        if (!sp.contains("clarity")) return
        val wasOn = sp.getBoolean("clarity", true)
        val e = sp.edit().remove("clarity").putBoolean("clarity_default", false)
        if (wasOn) {
            for ((k, v) in sp.all) {
                if (k.startsWith("app_") && v is Int && v > 0) e.putBoolean("clar_" + k.removePrefix("app_"), true)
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
