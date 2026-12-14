package de.olidoh.loudernews

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.util.Log

/**
 * Hängt Effekte an eine Audio-Sitzung: entweder an die einer bestimmten App
 * (Pro-App-Modus) oder an die globale Ausgabe (Session 0, Notlösung):
 *  - LoudnessEnhancer: hebt die Lautstärke über das System-Maximum an.
 *  - "Sprache deutlicher": Bass absenken, Sprachbereich anheben. Bevorzugt mit
 *    DynamicsProcessing (inkl. Limiter). Lehnt das Gerät DynamicsProcessing für
 *    eine Sitzung ab (kommt z. B. bei Teams/Telefonie-Kanälen vor), wird der
 *    einfachere Equalizer genommen. Klappt beides nicht, bleibt nur die Lautstärke.
 *
 * Fehlschläge werden nicht bei jedem Durchlauf neu versucht, damit das Gerät
 * nicht dauernd Effekte anlegt und wieder verwirft.
 */
class BoostEngine(private val sessionId: Int = 0) {
    private var enhancer: LoudnessEnhancer? = null
    private var dynamics: DynamicsProcessing? = null
    private var equalizer: Equalizer? = null

    private var enhancerFailed = false
    private var dynamicsFailed = false
    private var equalizerFailed = false

    private var currentGain = -1
    private var currentClarity: Boolean? = null

    /** Schwerer Fehler: Lautstärke lässt sich für diese Sitzung nicht anheben. */
    var lastError: String? = null
        private set

    /** "Sprache deutlicher" ist für diese Sitzung nicht möglich (Lautstärke wirkt trotzdem). */
    val clarityUnavailable: Boolean
        get() = dynamicsFailed && equalizerFailed

    fun apply(gainTenthDb: Int, clarity: Boolean) {
        if (gainTenthDb > 0) ensureEnhancer()
        if (gainTenthDb != currentGain) {
            enhancer?.let {
                try {
                    it.setTargetGain(gainTenthDb * 10) // Millibel
                    it.enabled = gainTenthDb > 0
                    currentGain = gainTenthDb
                } catch (e: Exception) {
                    val msg = "Verstärkung setzen fehlgeschlagen: ${e.message}"
                    lastError = msg
                    Log.w(TAG, msg, e)
                }
            } ?: run { if (gainTenthDb <= 0) currentGain = gainTenthDb }
        }

        if (clarity) ensureClarity()
        if (clarity != currentClarity) {
            try {
                dynamics?.let { dp ->
                    dp.setPreEqAllChannelsTo(buildEq(clarity))
                    dp.enabled = true // Limiter bleibt aktiv
                }
                equalizer?.let { eq ->
                    if (clarity) applyEqualizer(eq)
                    eq.enabled = clarity
                }
                currentClarity = clarity
            } catch (e: Exception) {
                Log.w(TAG, "Sprachfilter setzen fehlgeschlagen", e)
                currentClarity = clarity
            }
        }
    }

    private fun ensureEnhancer() {
        if (enhancer != null || enhancerFailed) return
        try {
            enhancer = LoudnessEnhancer(sessionId)
            lastError = null
        } catch (e: Exception) {
            enhancerFailed = true
            val msg = "Lautstärke-Effekt nicht möglich: ${e.message}"
            lastError = msg
            Log.w(TAG, msg, e)
        }
    }

    private fun ensureClarity() {
        if (dynamics != null || equalizer != null) return
        if (!dynamicsFailed) {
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
                return
            } catch (e: Exception) {
                dynamicsFailed = true
                Log.i(TAG, "DynamicsProcessing für Sitzung $sessionId nicht möglich, nehme Equalizer", e)
            }
        }
        if (!equalizerFailed) {
            try {
                equalizer = Equalizer(0, sessionId)
                currentClarity = null
            } catch (e: Exception) {
                equalizerFailed = true
                Log.i(TAG, "Equalizer für Sitzung $sessionId nicht möglich", e)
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

    /** Gleiche Kurve wie oben, auf die festen Bänder des Equalizers verteilt. */
    private fun applyEqualizer(eq: Equalizer) {
        val range = eq.bandLevelRange
        for (band in 0 until eq.numberOfBands) {
            val hz = eq.getCenterFreq(band.toShort()) / 1000f
            val db = BANDS.firstOrNull { hz <= it.first }?.second ?: 0f
            val mb = (db * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt())
            eq.setBandLevel(band.toShort(), mb.toShort())
        }
    }

    fun release() {
        try { enhancer?.release() } catch (_: Exception) {}
        try { dynamics?.release() } catch (_: Exception) {}
        try { equalizer?.release() } catch (_: Exception) {}
        enhancer = null
        dynamics = null
        equalizer = null
        currentGain = -1
        currentClarity = null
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
