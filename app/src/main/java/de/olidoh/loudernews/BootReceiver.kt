package de.olidoh.loudernews

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Startet den Verstärker nach einem Neustart wieder, falls er an war. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Prefs(context).enabled) {
            try { BoostService.start(context) } catch (_: Exception) {}
        }
    }
}
