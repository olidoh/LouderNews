package de.olidoh.loudernews

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process

/** Ermittelt die App im Vordergrund über den "Nutzungszugriff". */
class ForegroundDetector(private val context: Context) {
    private val usm = context.getSystemService(UsageStatsManager::class.java)
    private var lastPackage: String? = null

    /** Pakete, die die aktuelle Einstellung nicht ändern sollen (Startbildschirm, Systemleiste, wir selbst). */
    private val ignored: Set<String> by lazy {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = context.packageManager.queryIntentActivities(home, 0)
            .map { it.activityInfo.packageName }
        (launchers + listOf("com.android.systemui", context.packageName)).toSet()
    }

    /**
     * Liefert die zuletzt bedeutsame Vordergrund-App. Wechselt man zum Startbildschirm,
     * bleibt die vorherige App gültig – so bleibt z. B. ein Podcast im Hintergrund laut.
     */
    fun current(): String? {
        val now = System.currentTimeMillis()
        val events = try {
            usm.queryEvents(now - if (lastPackage == null) 3_600_000 else 60_000, now)
        } catch (e: Exception) {
            return lastPackage
        }
        val ev = UsageEvents.Event()
        var latest: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            if (ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                if (ev.packageName !in ignored) latest = ev.packageName
            }
        }
        if (latest != null) lastPackage = latest
        return lastPackage
    }

    companion object {
        fun hasPermission(context: Context): Boolean {
            val ops = context.getSystemService(AppOpsManager::class.java)
            val mode = ops.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
            )
            return mode == AppOpsManager.MODE_ALLOWED
        }
    }
}
