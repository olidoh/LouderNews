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
 * Läuft im Hintergrund, schaut jede Sekunde nach der Vordergrund-App
 * und stellt die passende Verstärkung ein.
 */
class BoostService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var detector: ForegroundDetector
    private val engine = BoostEngine()

    private var shownText: String? = null

    private val tick = object : Runnable {
        override fun run() {
            update()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        detector = ForegroundDetector(this)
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
        val pkg = if (ForegroundDetector.hasPermission(this)) detector.current() else null
        val gain = prefs.effectiveGain(pkg)
        engine.apply(gain, prefs.clarity)
        currentPackage = pkg
        currentGain = gain
        lastError = engine.lastError

        val name = pkg?.let { appLabel(it) } ?: "Alle Apps"
        val text = buildString {
            append("$name: ${Prefs.format(gain)}")
            if (prefs.clarity) append(" · Sprache deutlicher")
            engine.lastError?.let { append(" · Fehler: $it") }
        }
        if (text != shownText) {
            shownText = text
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text))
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

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, BoostService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BoostService::class.java))
        }
    }
}
