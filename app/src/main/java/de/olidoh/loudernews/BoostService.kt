package de.olidoh.loudernews

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Läuft im Hintergrund und stellt die Verstärkung ein.
 *
 * Pro-App-Modus (mit DUMP-Berechtigung): findet die Audio-Sitzung jeder
 * spielenden App und hängt dort eigene Effekte an. Funktioniert auf
 * modernen Geräten zuverlässig.
 *
 * Notlösung (ohne DUMP): Effekt auf der globalen Ausgabe (Session 0) und
 * Stärke je nach Vordergrund-App. Wird von vielen Geräten ignoriert.
 */
/** Eine App mit offenem Tonkanal, wie sie in der Statusanzeige erscheint. */
data class ActiveApp(
    val pkg: String,
    val label: String,
    val gain: Int,
    val custom: Boolean,
    val playing: Boolean,
    val clarity: Boolean,
)

class BoostService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var detector: ForegroundDetector
    private lateinit var scanner: SessionScanner
    private val engine = BoostEngine(0)
    private val sessions = HashMap<Int, Pair<String, BoostEngine>>()

    private var shownText: String? = null

    private val tick = object : Runnable {
        override fun run() {
            update()
            handler.postDelayed(this, 1500)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        detector = ForegroundDetector(this)
        scanner = SessionScanner(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            prefs.enabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification("Startet …"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
        running = true
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    private fun update() {
        val text = if (SessionScanner.hasPermission(this)) updatePerApp() else updateLegacy()
        if (text != shownText) {
            shownText = text
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text))
        }
    }

    private fun updatePerApp(): String {
        engine.release()
        perAppMode = true
        val found = scanner.scan()
        val alive = found.map { it.sessionId }.toSet()
        sessions.keys.filter { it !in alive }.forEach { sessions.remove(it)?.second?.release() }

        var error: String? = null
        val noClarity = sortedSetOf<String>()
        // pro App zusammenfassen (eine App kann mehrere Sitzungen haben)
        val apps = LinkedHashMap<String, ActiveApp>()
        for (s in found) {
            val e = sessions.getOrPut(s.sessionId) { s.pkg to BoostEngine(s.sessionId) }.second
            val gain = prefs.effectiveGain(s.pkg)
            val clarity = prefs.effectiveClarity(s.pkg)
            e.apply(gain, clarity)
            e.lastError?.let { error = "${appLabel(s.pkg)}: $it" }
            if (clarity && e.clarityUnavailable) noClarity += appLabel(s.pkg)
            val prev = apps[s.pkg]
            apps[s.pkg] = ActiveApp(
                s.pkg, appLabel(s.pkg), gain, prefs.appGain(s.pkg) >= 0, s.playing || prev?.playing == true,
                clarity
            )
        }
        lastError = error
        clarityMissing = noClarity.toList()
        currentPackage = found.lastOrNull()?.pkg
        currentGain = currentPackage?.let { prefs.effectiveGain(it) } ?: prefs.defaultGain
        activeApps = apps.values.sortedWith(compareBy({ !it.playing }, { it.label.lowercase() }))

        return buildString {
            val playing = activeApps.filter { it.playing }
            append(if (playing.isEmpty()) "Gerade spielt nichts" else playing.joinToString(", ") {
                "${it.label} ${Prefs.format(it.gain)}" + if (it.clarity) " + Sprache" else ""
            })
            error?.let { append(" · Fehler: $it") }
        }
    }

    private fun updateLegacy(): String {
        sessions.values.forEach { it.second.release() }
        sessions.clear()
        perAppMode = false
        val pkg = if (ForegroundDetector.hasPermission(this)) detector.current() else null
        val gain = prefs.effectiveGain(pkg)
        val clarity = prefs.effectiveClarity(pkg)
        engine.apply(gain, clarity)
        currentPackage = pkg
        currentGain = gain
        lastError = engine.lastError
        clarityMissing = emptyList()
        val name = pkg?.let { appLabel(it) } ?: "Alle Apps"
        activeApps = emptyList()
        activeSummary = "$name: ${Prefs.format(gain)} (Notlösung, global)"
        return buildString {
            append("$name: ${Prefs.format(gain)}")
            if (clarity) append(" · Sprache deutlicher")
            engine.lastError?.let { append(" · Fehler: $it") }
        }
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL, "Verstärker aktiv", NotificationManager.IMPORTANCE_LOW)
        ch.setShowBadge(false)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, BoostService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("LouderNews ist an")
            .setContentText(text)
            .setContentIntent(open)
            .addAction(0, "Ausschalten", stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        engine.release()
        sessions.values.forEach { it.second.release() }
        sessions.clear()
        running = false
        currentPackage = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "boost"
        private const val NOTIF_ID = 1
        private const val ACTION_STOP = "de.olidoh.loudernews.STOP"

        @Volatile var running = false
        @Volatile var currentPackage: String? = null
        @Volatile var currentGain = 0
        @Volatile var lastError: String? = null
        @Volatile var clarityMissing: List<String> = emptyList()
        @Volatile var perAppMode = false
        @Volatile var activeSummary = ""
        @Volatile var activeApps: List<ActiveApp> = emptyList()

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, BoostService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BoostService::class.java))
        }
    }
}
