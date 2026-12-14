package de.olidoh.loudernews

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.File

/** Eine laufende Audio-Wiedergabe einer App. */
data class AudioSession(val sessionId: Int, val uid: Int, val pkg: String, val playing: Boolean)

/**
 * Findet die Audio-Sitzungen aller Apps, indem es den System-Dump des
 * Audio-Dienstes liest (Abschnitt "players" mit AudioPlaybackConfiguration).
 * Dafür braucht die App einmalig die Berechtigung DUMP per ADB:
 *   adb shell pm grant de.olidoh.loudernews android.permission.DUMP
 * Genauso arbeiten bekannte Equalizer-Apps (Wavelet, RootlessJamesDSP).
 */
class SessionScanner(private val context: Context) {
    private val tmp = File(context.cacheDir, "audio_dump.txt")

    fun scan(): List<AudioSession> {
        val text = readDump() ?: return emptyList()
        val result = LinkedHashMap<Int, AudioSession>()
        val myUid = android.os.Process.myUid()
        for (line in text.lineSequence()) {
            if (!line.contains("u/pid:") || !line.contains("sessionId:")) continue
            val uid = UID.find(line)?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val session = SESSION.find(line)?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val state = STATE.find(line)?.groupValues?.get(1) ?: ""
            if (session <= 0 || uid == myUid || state == "released") continue
            val pkg = packageFor(uid) ?: continue
            val playing = state == "started" || (result[session]?.playing == true)
            result[session] = AudioSession(session, uid, pkg, playing)
        }
        return result.values.toList()
    }

    private fun packageFor(uid: Int): String? {
        val pm = context.packageManager
        val pkgs = pm.getPackagesForUid(uid) ?: return null
        // Bei geteilten UIDs die App nehmen, die einen Starter hat
        return pkgs.firstOrNull { pm.getLaunchIntentForPackage(it) != null } ?: pkgs.firstOrNull()
    }

    private fun readDump(): String? {
        readViaBinder()?.let { return it }
        return readViaDumpsys()
    }

    /** Ruft dump() direkt am Binder des Audio-Dienstes auf und schreibt in eine Datei. */
    private fun readViaBinder(): String? = try {
        val sm = Class.forName("android.os.ServiceManager")
        val binder = sm.getMethod("getService", String::class.java).invoke(null, "audio") as IBinder
        ParcelFileDescriptor.open(
            tmp,
            ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE or
                ParcelFileDescriptor.MODE_TRUNCATE
        ).use { pfd -> binder.dump(pfd.fileDescriptor, arrayOf()) }
        tmp.readText().takeIf { it.contains("u/pid:") }
    } catch (e: Throwable) {
        Log.w(TAG, "Binder-Dump fehlgeschlagen", e)
        null
    }

    private fun readViaDumpsys(): String? = try {
        val p = ProcessBuilder("dumpsys", "audio").redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor()
        out.takeIf { it.contains("u/pid:") }
    } catch (e: Throwable) {
        Log.w(TAG, "dumpsys fehlgeschlagen", e)
        null
    }

    companion object {
        private const val TAG = "LouderNews"
        private val UID = Regex("""u/pid:\s*(\d+)/""")
        private val SESSION = Regex("""sessionId:\s*(\d+)""")
        private val STATE = Regex("""state:\s*(\w+)""")

        fun hasPermission(context: Context): Boolean =
            context.checkSelfPermission(Manifest.permission.DUMP) == PackageManager.PERMISSION_GRANTED

        const val ADB_COMMAND = "adb shell pm grant de.olidoh.loudernews android.permission.DUMP"
    }
}
