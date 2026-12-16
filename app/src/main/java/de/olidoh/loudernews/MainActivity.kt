package de.olidoh.loudernews

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs
    private lateinit var adapter: AppAdapter
    private var allApps: List<AppEntry> = emptyList()
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var status: TextView
    private lateinit var switchEnabled: MaterialSwitch
    private lateinit var permissionCard: MaterialCardView
    private lateinit var dumpCard: MaterialCardView
    private lateinit var shizukuStatus: TextView
    private lateinit var btnShizuku: android.widget.Button

    private val shizukuPermissionListener =
        rikka.shizuku.Shizuku.OnRequestPermissionResultListener { code, result ->
            if (code == ShizukuHelper.REQUEST_CODE) runOnUiThread {
                if (result == PackageManager.PERMISSION_GRANTED) grantViaShizuku() else refreshCards()
            }
        }
    private val shizukuBinderListener =
        rikka.shizuku.Shizuku.OnBinderReceivedListener { runOnUiThread { refreshCards() } }
    private lateinit var search: EditText

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { startBoost() }

    private val statusTick = object : Runnable {
        override fun run() {
            refreshStatus()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        findViewById<android.widget.ImageButton>(R.id.btnHelp).setOnClickListener { showHelp() }
        findViewById<android.widget.ImageButton>(R.id.btnVersion).setOnClickListener { showVersion() }

        status = findViewById(R.id.status)
        switchEnabled = findViewById(R.id.switchEnabled)
        permissionCard = findViewById(R.id.permissionCard)
        dumpCard = findViewById(R.id.dumpCard)
        shizukuStatus = findViewById(R.id.shizukuStatus)
        btnShizuku = findViewById(R.id.btnShizuku)
        btnShizuku.setOnClickListener { onShizukuClick() }
        rikka.shizuku.Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        rikka.shizuku.Shizuku.addBinderReceivedListenerSticky(shizukuBinderListener)
        findViewById<TextView>(R.id.adbCommand).text = SessionScanner.ADB_COMMAND
        findViewById<android.widget.Button>(R.id.btnCopyAdb).setOnClickListener {
            val cm = getSystemService(android.content.ClipboardManager::class.java)
            cm.setPrimaryClip(android.content.ClipData.newPlainText("ADB", SessionScanner.ADB_COMMAND))
            android.widget.Toast.makeText(this, "Befehl kopiert", android.widget.Toast.LENGTH_SHORT).show()
        }
        search = findViewById(R.id.search)

        switchEnabled.isChecked = prefs.enabled
        switchEnabled.setOnCheckedChangeListener { _, on ->
            prefs.enabled = on
            if (on) askNotificationThenStart() else BoostService.stop(this)
        }

        findViewById<MaterialSwitch>(R.id.switchClarity).apply {
            isChecked = prefs.clarityDefault
            setOnCheckedChangeListener { _, on ->
                prefs.clarityDefault = on
                adapter.notifyDataSetChanged()
            }
        }

        val defaultLabel = findViewById<TextView>(R.id.defaultLabel)
        findViewById<Slider>(R.id.defaultSlider).apply {
            value = prefs.defaultGain / 10f
            defaultLabel.text = "Standard für alle Apps: ${Prefs.format(prefs.defaultGain)}"
            setLabelFormatter { v -> Prefs.format(Math.round(v * 10)) }
            addOnChangeListener { _, v, fromUser ->
                if (fromUser) {
                    prefs.defaultGain = Math.round(v * 10)
                    defaultLabel.text = "Standard für alle Apps: ${Prefs.format(prefs.defaultGain)}"
                }
            }
        }

        findViewById<android.widget.Button>(R.id.btnPermission).setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }

        adapter = AppAdapter(prefs)
        findViewById<RecyclerView>(R.id.appList).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = filter()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        loadApps()
    }

    override fun onResume() {
        super.onResume()
        refreshCards()
        // Dienst nach App-Update o. Ä. wieder anwerfen
        if (prefs.enabled && !BoostService.running) askNotificationThenStart()
        handler.post(statusTick)
    }

    override fun onDestroy() {
        rikka.shizuku.Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        rikka.shizuku.Shizuku.removeBinderReceivedListener(shizukuBinderListener)
        super.onDestroy()
    }

    private fun refreshCards() {
        val perApp = SessionScanner.hasPermission(this)
        dumpCard.visibility = if (perApp) View.GONE else View.VISIBLE
        permissionCard.visibility =
            if (perApp || ForegroundDetector.hasPermission(this)) View.GONE else View.VISIBLE
        if (perApp) return
        when (ShizukuHelper.state(this)) {
            ShizukuHelper.State.NOT_INSTALLED -> {
                shizukuStatus.text = "Shizuku ist noch nicht installiert."
                btnShizuku.text = "Shizuku installieren"
            }
            ShizukuHelper.State.NOT_RUNNING -> {
                shizukuStatus.text = "Shizuku ist installiert, aber nicht gestartet. Öffne Shizuku und starte es über kabelloses Debugging."
                btnShizuku.text = "Shizuku öffnen"
            }
            ShizukuHelper.State.NO_PERMISSION -> {
                shizukuStatus.text = "Shizuku läuft. Jetzt LouderNews erlauben."
                btnShizuku.text = "Mit Shizuku freischalten"
            }
            ShizukuHelper.State.READY -> {
                shizukuStatus.text = "Shizuku läuft und LouderNews ist erlaubt."
                btnShizuku.text = "Jetzt freischalten"
            }
        }
    }

    private fun onShizukuClick() {
        when (ShizukuHelper.state(this)) {
            ShizukuHelper.State.NOT_INSTALLED -> {
                val pkg = ShizukuHelper.SHIZUKU_PACKAGE
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$pkg")))
                } catch (e: Exception) {
                    startActivity(Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://play.google.com/store/apps/details?id=$pkg")))
                }
            }
            ShizukuHelper.State.NOT_RUNNING ->
                packageManager.getLaunchIntentForPackage(ShizukuHelper.SHIZUKU_PACKAGE)?.let { startActivity(it) }
            ShizukuHelper.State.NO_PERMISSION ->
                rikka.shizuku.Shizuku.requestPermission(ShizukuHelper.REQUEST_CODE)
            ShizukuHelper.State.READY -> grantViaShizuku()
        }
    }

    private fun grantViaShizuku() {
        shizukuStatus.text = "Wird freigeschaltet …"
        thread {
            val error = ShizukuHelper.grantDump(this)
            runOnUiThread {
                if (error == null) {
                    android.widget.Toast.makeText(this, "Freigeschaltet! Pro-App-Verstärkung ist aktiv.",
                        android.widget.Toast.LENGTH_LONG).show()
                    refreshCards()
                } else {
                    shizukuStatus.text = error
                }
            }
        }
    }

    override fun onPause() {
        handler.removeCallbacks(statusTick)
        super.onPause()
    }

    private fun refreshStatus() {
        status.text = when {
            !BoostService.running -> "Aus. Schalte den Verstärker ein."
            !BoostService.perAppMode && BoostService.lastError != null ->
                "Problem: ${BoostService.lastError}"
            BoostService.perAppMode -> perAppStatus()
            else -> "Aktiv (Notlösung, global):\n${BoostService.activeSummary}"
        }
    }

    private fun showHelp() {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(R.string.help_title)
            .setMessage(getText(R.string.help))
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showVersion() {
        val info = packageManager.getPackageInfo(packageName, 0)
        val code = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)
        val modus = when {
            SessionScanner.hasPermission(this) -> "pro App (freigeschaltet)"
            else -> "Notlösung, global (noch nicht freigeschaltet)"
        }
        val text = buildString {
            append("Version ${info.versionName} (Build $code)\n")
            append("Paket: $packageName\n")
            append("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n")
            append("Modus: $modus\n\n")
            append("Quellcode: github.com/olidoh/LouderNews")
        }
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.app_name))
            .setIcon(R.mipmap.ic_launcher)
            .setMessage(text)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun perAppStatus(): String = buildString {
        val active = BoostService.activeApps
        append("Aktiv (pro App)\n\n")
        append("Apps mit offenem Tonkanal:\n")
        if (active.isEmpty()) append("  – gerade keine –\n")
        for (a in active) {
            append(if (a.playing) "  ▶ " else "  ⏸ ")
            append("${a.label}: ${Prefs.format(a.gain)}")
            if (a.clarity) append(" + Sprache deutlicher")
            append(if (a.custom) " (eigene Einstellung)" else " (Standard)")
            append("\n")
        }
        append("\nDeine Einstellungen:\n")
        append("  Standard für alle Apps: ${Prefs.format(prefs.defaultGain)}")
        if (prefs.clarityDefault) append(" + Sprache deutlicher")
        append("\n")
        val configured = prefs.configuredApps()
            .map { pkg -> Triple(allApps.firstOrNull { it.pkg == pkg }?.label ?: pkg,
                prefs.effectiveGain(pkg), prefs.effectiveClarity(pkg)) }
            .sortedBy { it.first.lowercase() }
        if (configured.isEmpty()) append("  – noch keine App einzeln eingestellt –\n")
        for ((label, gain, clar) in configured) {
            append("  $label: ${Prefs.format(gain)}")
            if (clar) append(" + Sprache deutlicher")
            append("\n")
        }
        append("\n▶ spielt gerade   ⏸ Tonkanal offen, aber still")
        BoostService.lastError?.let { append("\n\nHinweis – nicht verstärkbar: $it") }
        val noClarity = BoostService.clarityMissing
        if (noClarity.isNotEmpty()) {
            append("\n\nHinweis: „Sprache deutlicher“ geht bei ${noClarity.joinToString()} nicht, " +
                "das Handy lässt dort keinen Klangfilter zu. Die Lautstärke wird trotzdem angehoben.")
        }
    }

    private fun askNotificationThenStart() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startBoost()
        }
    }

    private fun startBoost() {
        if (prefs.enabled) BoostService.start(this)
    }

    private fun loadApps() {
        thread {
            val pm = packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(launcher, 0)
                .map { it.activityInfo.packageName }
                .distinct()
                .filter { it != packageName }
                .mapNotNull { p ->
                    try {
                        val info = pm.getApplicationInfo(p, 0)
                        AppEntry(p, pm.getApplicationLabel(info).toString(), pm.getApplicationIcon(info))
                    } catch (e: Exception) {
                        null
                    }
                }
            runOnUiThread {
                allApps = apps
                filter()
            }
        }
    }

    private fun filter() {
        val q = search.text.toString().trim().lowercase()
        val configured = prefs.configuredApps()
        val list = allApps
            .filter { q.isEmpty() || it.label.lowercase().contains(q) }
            .sortedWith(compareBy({ it.pkg !in configured }, { it.label.lowercase() }))
        adapter.submit(list)
    }
}
