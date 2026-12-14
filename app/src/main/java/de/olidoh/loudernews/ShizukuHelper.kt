package de.olidoh.loudernews

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku

/**
 * Erteilt die DUMP-Berechtigung über Shizuku, ganz ohne PC.
 * Shizuku läuft mit Shell-Rechten (wie ADB) und wird am Handy selbst über
 * "Kabelloses Debugging" gestartet.
 */
object ShizukuHelper {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE = 4711
    private const val TAG = "LouderNews"

    enum class State { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, READY }

    fun state(context: Context): State {
        val installed = try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0); true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
        if (!installed) return State.NOT_INSTALLED
        if (!Shizuku.pingBinder() || Shizuku.isPreV11()) return State.NOT_RUNNING
        return if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) State.READY
        else State.NO_PERMISSION
    }

    /** Führt "pm grant … DUMP" mit Shizuku-Rechten aus. Gibt null bei Erfolg zurück, sonst eine Fehlermeldung. */
    fun grantDump(context: Context): String? = try {
        val cmd = arrayOf("pm", "grant", context.packageName, android.Manifest.permission.DUMP)
        // newProcess ist in Shizuku 13 nicht mehr öffentlich, aber vorhanden
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        m.isAccessible = true
        val p = m.invoke(null, cmd, null, null) as Process
        val err = p.errorStream.bufferedReader().readText()
        val code = p.waitFor()
        if (code == 0 && SessionScanner.hasPermission(context)) null
        else "Shizuku meldet Fehler $code: ${err.trim()}"
    } catch (e: Throwable) {
        Log.w(TAG, "Shizuku grant fehlgeschlagen", e)
        "Shizuku-Fehler: ${e.cause?.message ?: e.message}"
    }
}
