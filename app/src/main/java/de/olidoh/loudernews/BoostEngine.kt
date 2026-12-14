package de.olidoh.loudernews

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.util.Log

/**
 * Hängt Effekte an eine Audio-Sitzung: entweder an die einer bestimmten App
 * (Pro-App-Modus) oder an die globale Ausgabe (Session 0, Notlösung):
 *  - LoudnessEnhancer: hebt die Lautstärke über das System-Maximum an.
 *  - DynamicsProcessing: "Sprache deutlicher" (Bass absenken, Sprachbereich
 *    1–4 kHz anheben) plus Limiter gegen Übersteuern.
 *
 * Session 0 ist von Google als "deprecated" markiert, funktioniert aber auf
 * den meisten Geräten noch – das nutzen auch bekannte Equalizer-Apps.
 */
class BoostEngine(private val sessionId: Int = 0) {
    private var enhancer: LoudnessEnhancer? = null
    private var dynamics: DynamicsProcessing? = null

    private var currentGain = -1
    private var currentClarity: Boolean? = null

    var lastError: String? = null
        private set

    fun apply(gainTenthDb: Int, clarity: Boolean) {
        ensureEffects()
        if (gainTenthDb != currentGain) {
            try {
                enhancer?.let {
                    it.setTargetGain(gainTenthDb * 10) // Millibel
                    it.enabled = gainTenthDb > 0
                }
                currentGain = gainTenthDb
            } catch (e: Exception) {
                fail("Verstärkung setzen", e)
            }
        }
        if (clarity != currentClarity) {
            try {
                dynamics?.let { dp ->
                    dp.setPreEqAllChannelsTo(buildEq(clarity))
                    dp.enabled = true
                }
                currentClarity = clarity
            } catch (e: Exception) {
                fail("Sprachfilter setzen", e)
            }
        }
    }

    private fun ensureEffects() {
        if (enhancer == null) {
            try {
                enhancer = LoudnessEnhancer(sessionId)
                lastError = null
            } catch (e: Exception) {
                fail("LoudnessEnhancer starten", e)
            }
        }
        if (dynamics == null) {
            try {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,      // Kanäle
                    true, BANDS.size, // Pre-EQ
                    false, 0,         // Multiband-Kompressor
                    false, 0,         // Post-EQ
                    true              // Limiter
                ).build()
                dynamics = DynamicsProcessing(0, sessionId, config).also { dp ->
                    // Limiter knapp unter 0 dBFS, damit es bei hoher Verstärkung nicht kratzt
                    dp.setLimiterAllChannelsTo(
                        DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 10f, -1f, 0f)
                    )
                    dp.enabled = true
                }
                currentClarity = null
            } catch (e: Exception) {
                fail("DynamicsProcessing starten", e)
            }
        }
    }

    private fun buildEq(clarity: Boolean): DynamicsProcessing.Eq {
        val eq = DynamicsProcessing.Eq(true, true, BANDS.size)
        BANDS.forEachIndexed { i, (cutoff, gain) ->
            eq.setBand(i, DynamicsProcessing.EqBand(true, cutoff, if (clarity) gain else 0f))
        }
        return eq
    }

    fun release() {
        try { enhancer?.release() } catch (_: Exception) {}
        try { dynamics?.release() } catch (_: Exception) {}
        enhancer = null
        dynamics = null
        currentGain = -1
        currentClarity = null
    }

    private fun fail(what: String, e: Exception) {
        val msg = "$what fehlgeschlagen: ${e.message}"
        lastError = msg
        Log.w(TAG, msg, e)
    }

    companion object {
        private const val TAG = "LouderNews"

        /** Obere Grenzfrequenz (Hz) und Verstärkung (dB) je Band für "Sprache deutlicher". */
        private val BANDS = listOf(
            150f to -6f,    // Brummen/Bass raus
            300f to -2f,
            1000f to 0f,
            2000f to 4f,    // Sprachverständlichkeit
            4000f to 6f,    // Konsonanten (s, t, k ...)
            8000f to 3f,
            20000f to 0f,
        )
    }
}
