package com.kulim.hroscc

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    companion object {
        // Neon-Noir palette — matched to the key art / splash
        private val C_BG      = 0xFF1A0A2E.toInt() // deep indigo background
        private val C_CARD    = 0xFF2A1B54.toInt() // field / card surface
        private val C_LOG_BG  = 0xFF12081F.toInt() // log terminal
        private val C_TEXT    = 0xFFF5F0E8.toInt() // off-white text
        private val C_DIM     = 0xFFB8A9D9.toInt() // dimmed lavender
        private val C_MAGENTA = 0xFFD946EF.toInt() // neon magenta (primary)
        private val C_GREEN   = 0xFF4ADE80.toInt() // neon mint (terminal)
    }

    private lateinit var statusView: TextView
    private lateinit var logView: TextView
    private lateinit var logScroll: ScrollView
    private lateinit var startStop: Button
    private lateinit var etIp: EditText
    private lateinit var reachStatus: TextView
    private lateinit var etPort: EditText
    private lateinit var etPrefix: EditText
    private lateinit var etRate: EditText
    private lateinit var sessionMinView: EditText
    private lateinit var sessionMaxView: EditText
    private lateinit var cbSteps: CheckBox
    private lateinit var cbBat: CheckBox
    private lateinit var deviceListContainer: LinearLayout
    private var lastDeviceKey: String = ""
    private val handler = Handler(Looper.getMainLooper())
    private var serviceRunning = false
    private var smokeDrawable: AnimatedImageDrawable? = null

    private val poll = object : Runnable {
        override fun run() {
            updateStatus()
            refreshDeviceList()
            val child = logScroll.getChildAt(0)
            val atBottom = child == null || child.bottom <= logScroll.height + logScroll.scrollY + dp(24)
            logView.text = Logger.tail(40)
            if (atBottom) logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
            handler.postDelayed(this, 1000)
        }
    }

    // ---- style helpers ----
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Float = 10f): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.cornerRadius = radiusDp * resources.displayMetrics.density
        return d
    }

    private fun primaryBtn(b: Button) {
        b.background = rounded(C_MAGENTA)
        b.setTextColor(C_TEXT)
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        b.stateListAnimator = null
        val p = dp(14); b.setPadding(p, p, p, p)
    }

    private fun ghostBtn(b: Button) {
        b.background = rounded(C_CARD)
        b.setTextColor(C_MAGENTA)
        b.stateListAnimator = null
        val p = dp(12); b.setPadding(p, p, p, p)
    }

    private fun styleField(e: EditText) {
        e.background = rounded(C_CARD)
        e.setTextColor(C_TEXT)
        e.setHintTextColor(C_DIM)
        val p = dp(12); e.setPadding(p, p, p, p)
    }

    private fun sectionLabel(t: TextView, text: String) {
        t.text = text
        t.textSize = 15f
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        t.setTextColor(C_MAGENTA)
        t.setPadding(0, dp(22), 0, dp(4))
    }

    private fun checkTarget() {
        val ip = etIp.text?.toString()?.trim().orEmpty()
        val parts = ip.split('.')
        val valid = parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }
        if (!valid) {
            reachStatus.text = getString(R.string.reach_bad_ip)
            reachStatus.setTextColor(0xFFF87171.toInt())
            return
        }
        reachStatus.text = getString(R.string.reach_checking)
        reachStatus.setTextColor(C_DIM)
        Thread {
            val ok = ping(ip)
            runOnUiThread {
                reachStatus.text = getString(if (ok) R.string.reach_ok else R.string.reach_fail)
                reachStatus.setTextColor(if (ok) C_GREEN else 0xFFF87171.toInt())
                Logger.log(if (ok) "reach $ip ok" else "reach $ip no reply")
            }
        }.start()
    }

    private fun ping(ip: String): Boolean = try {
        val proc = ProcessBuilder("ping", "-c", "1", "-W", "2", ip)
            .redirectErrorStream(true)
            .start()
        val out = proc.inputStream.bufferedReader().readText()
        proc.waitFor() == 0 && (out.contains("bytes from") || out.contains("1 received") || out.contains("1 packets received"))
    } catch (e: Exception) {
        Logger.log("ERROR: ping ${e.javaClass.simpleName}: ${e.message}")
        false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Logger.init(filesDir)

        val prefs = getSharedPreferences("config", Context.MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }

        fun field(labelRes: Int, value: String, inputType: Int = 0): EditText {
            root.addView(TextView(this).apply {
                text = getString(labelRes)
                textSize = 12f
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(C_DIM)
                setPadding(0, dp(12), 0, dp(2))
            })
            return EditText(this).apply {
                setText(value)
                if (inputType != 0) setInputType(inputType)
                styleField(this)
            }.also { root.addView(it, LinearLayout.LayoutParams(-1, -2)) }
        }

        // ---- Header: cat icon + title ----
        val iconSize = dp(114)
        val icon = ImageView(this).apply { setImageResource(R.drawable.ic_menu_cat) }
        root.addView(icon, LinearLayout.LayoutParams(iconSize, iconSize).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 19f
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(C_MAGENTA)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.info_watch5)
            textSize = 12f
            setTextColor(C_DIM)
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        })

        val move = Button(this).apply {
            text = getString(R.string.btn_move)
            primaryBtn(this)
            setOnClickListener {
                try {
                    startActivity(Intent(this@MainActivity, MoveActivity::class.java))
                } catch (e: Exception) {
                    Logger.log("ERROR: move open ${e.javaClass.simpleName}: ${e.message}")
                    Toast.makeText(this@MainActivity, e.javaClass.simpleName, Toast.LENGTH_LONG).show()
                }
            }
        }
        root.addView(move, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        fun readOnly(label: String): EditText {
            root.addView(TextView(this).apply {
                text = label
                textSize = 12f
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(C_DIM)
                setPadding(0, dp(12), 0, dp(2))
            })
            return EditText(this).apply {
                setText("0")
                styleField(this)
                isFocusable = false
                isFocusableInTouchMode = false
                isCursorVisible = false
                keyListener = null
            }.also { root.addView(it, LinearLayout.LayoutParams(-1, -2)) }
        }
        sessionMinView = readOnly("SessionHRMin")
        sessionMaxView = readOnly("SessionHRMax")

        // ---- OSC config ----
        etIp = field(R.string.label_ip, prefs.getString("ip", "192.168.1.109") ?: "192.168.1.109")
        val reachBtn = Button(this).apply {
            text = getString(R.string.btn_reach)
            ghostBtn(this)
            setOnClickListener { checkTarget() }
        }
        root.addView(reachBtn, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        reachStatus = TextView(this).apply {
            textSize = 13f
            setTextColor(C_DIM)
            setPadding(0, dp(6), 0, 0)
        }
        root.addView(reachStatus)
        etPort = field(R.string.label_port, prefs.getInt("port", 9000).toString(), android.text.InputType.TYPE_CLASS_NUMBER)
        etPrefix = field(R.string.label_prefix, prefs.getString("prefix", "/avatar/parameters") ?: "/avatar/parameters")
        etRate = field(R.string.label_rate, prefs.getInt("rate_ms", 1000).toString(), android.text.InputType.TYPE_CLASS_NUMBER)

        cbSteps = CheckBox(this).apply {
            text = getString(R.string.cb_steps); isChecked = prefs.getBoolean("sendsteps", false)
            setTextColor(C_TEXT); buttonTintList = android.content.res.ColorStateList.valueOf(C_MAGENTA)
        }
        cbBat = CheckBox(this).apply {
            text = getString(R.string.cb_battery); isChecked = prefs.getBoolean("sendbattery", true)
            setTextColor(C_TEXT); buttonTintList = android.content.res.ColorStateList.valueOf(C_MAGENTA)
        }
        root.addView(cbSteps); root.addView(cbBat)

        // ---- Heart-rate device selection ----
        root.addView(TextView(this).also { sectionLabel(it, getString(R.string.label_hr_devices)) })
        val scanBtn = Button(this).apply {
            text = getString(R.string.btn_scan)
            ghostBtn(this)
            setOnClickListener { startDeviceScan() }
        }
        root.addView(scanBtn, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.START })
        deviceListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        root.addView(deviceListContainer)

        // ---- Start + Help ----
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(20), 0, 0)
        }
        startStop = Button(this).apply {
            text = getString(R.string.btn_start)
            primaryBtn(this)
            setOnClickListener { toggle() }
        }
        row.addView(startStop, LinearLayout.LayoutParams(0, -2, 1f))
        val help = Button(this).apply {
            text = getString(R.string.btn_help)
            ghostBtn(this)
            setOnClickListener { startActivity(Intent(this@MainActivity, HelpActivity::class.java)) }
        }
        row.addView(help, LinearLayout.LayoutParams(-2, -2))
        root.addView(row)

        // ---- Status ----
        statusView = TextView(this).apply {
            setPadding(0, dp(20), 0, dp(8))
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(C_TEXT)
        }
        root.addView(statusView)

        // ---- Log (terminal look) ----
        val logScroll = ScrollView(this).apply {
            setBackgroundColor(C_LOG_BG)
            isNestedScrollingEnabled = true
            setOnTouchListener { v, event ->
                if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN ||
                    event.actionMasked == android.view.MotionEvent.ACTION_MOVE
                ) {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                false
            }
        }
        this.logScroll = logScroll
        logView = TextView(this).apply {
            textSize = 10f
            setTextColor(C_GREEN)
            setTypeface(Typeface.MONOSPACE, Typeface.NORMAL)
            text = getString(R.string.no_logs)
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        logScroll.addView(logView)
        root.addView(logScroll, LinearLayout.LayoutParams(-1, dp(160)))

        // ---- Version footer ----
        val vName = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        } catch (e: Exception) { "?" }
        root.addView(TextView(this).apply {
            text = getString(R.string.version_fmt, vName)
            textSize = 12f
            setTextColor(C_DIM)
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        })

        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.tip_cig)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = getString(R.string.tip_cd)
            setOnClickListener { openUrl(getString(R.string.tip_paypal_url)) }
        }, LinearLayout.LayoutParams(dp(180), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(16)
        })

        root.addView(TextView(this).apply {
            text = getString(R.string.privacy_link)
            textSize = 13f
            setTextColor(C_DIM)
            gravity = Gravity.CENTER
            paint.isUnderlineText = true
            setPadding(0, dp(8), 0, dp(20))
            setOnClickListener { openUrl(getString(R.string.privacy_url)) }
        })

        val scroll = ScrollView(this).apply {
            fitsSystemWindows = true
            addView(root)
        }
        val frame = FrameLayout(this).apply { setBackgroundColor(C_BG) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val smoke = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    alpha = 0.9f
                    val src = ImageDecoder.createSource(resources, R.raw.menu_smoke)
                    val d = ImageDecoder.decodeDrawable(src)
                    setImageDrawable(d)
                    if (d is AnimatedImageDrawable) {
                        d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                        smokeDrawable = d
                    }
                }
                frame.addView(smoke, FrameLayout.LayoutParams(-1, -1))
            } catch (e: Exception) {
                Logger.log("ERROR: menu background ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        frame.addView(scroll)
        setContentView(frame)

        if (prefs.getString("ip", null) == null) {
            Toast.makeText(this, getString(R.string.toast_first_run), Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(poll)
        smokeDrawable?.start()
    }

    override fun onPause() {
        smokeDrawable?.stop()
        super.onPause()
        handler.removeCallbacks(poll)
    }

    private fun updateStatus() {
        serviceRunning = HrService.running
        startStop.text = getString(if (serviceRunning) R.string.btn_stop else R.string.btn_start)
        sessionMinView.setText(HrService.sessionMin.toString())
        sessionMaxView.setText(HrService.sessionMax.toString())
        statusView.text = buildString {
            append(getString(R.string.st_status)).append(" ").append(getString(if (serviceRunning) R.string.st_running else R.string.st_stopped))
            append("\n").append(getString(R.string.st_device)).append(" ").append(HrService.deviceName.ifEmpty { "-" })
            append("\n").append(getString(R.string.st_connection)).append(" ").append(if (HrService.connected) "OK" else "-")
            append("\n").append(getString(R.string.st_hr)).append(" ").append(if (HrService.hr > 0) "${HrService.hr} bpm" else "-")
            append("\n").append(getString(R.string.st_steps)).append(" ").append(HrService.stepsSince)
            append("\n").append(getString(R.string.st_battery)).append(" ").append(if (HrService.battery >= 0) "${HrService.battery}%${if (HrService.charging) " ⚡" else ""}" else "-")
            append("\n").append(getString(R.string.st_last_osc)).append(" ").append(HrService.lastOsc)
        }
    }

    private fun toggle() {
        if (serviceRunning) {
            startService(Intent(this, HrService::class.java).apply { action = "STOP" })
            return
        }
        // save config
        val ip = ipOf(etIp.text.toString())
        if (ip == null) {
            Toast.makeText(this, getString(R.string.toast_invalid_ip), Toast.LENGTH_SHORT).show()
            return
        }
        getSharedPreferences("config", Context.MODE_PRIVATE).edit()
            .putString("ip", ip)
            .putInt("port", etPort.text.toString().toIntOrNull() ?: 9000)
            .putFloat("maxhr", 255f)
            .putFloat("minhr", 0f)
            .putString("prefix", etPrefix.text.toString().ifEmpty { "/avatar/parameters" })
            .putInt("rate_ms", etRate.text.toString().toIntOrNull() ?: 1000)
            .putBoolean("sendsteps", cbSteps.isChecked)
            .putBoolean("sendbattery", cbBat.isChecked)
            .apply()

        requestRuntimePermissions {
            try {
                val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
                if (adapter == null) {
                    Toast.makeText(this, getString(R.string.toast_no_bt), Toast.LENGTH_SHORT).show()
                    return@requestRuntimePermissions
                }
                startService(Intent(this, HrService::class.java))
                Logger.log("=== UI: service started ===")
            } catch (e: Exception) {
                Logger.log("ERROR: start ${e.javaClass.simpleName}: ${e.message}")
            }
        }
    }

    private fun refreshDeviceList() {
        val devices = HrService.discoveredDevices.values.sortedByDescending { it.rssi }
        val key = devices.joinToString(",") { "${it.mac}:${it.rssi / 5}" } +
            "|${HrService.connected}:${HrService.connectedMac}"
        if (key == lastDeviceKey) return
        lastDeviceKey = key
        deviceListContainer.removeAllViews()
        if (devices.isEmpty()) {
            deviceListContainer.addView(TextView(this).apply {
                text = getString(R.string.no_devices)
                textSize = 12f
                setTextColor(C_DIM)
            })
            return
        }
        val pref = getSharedPreferences("config", Context.MODE_PRIVATE).getString("preferred_device", null)
        for (d in devices) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = rounded(C_CARD)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = dp(8)
            val label = TextView(this).apply {
                text = buildString {
                    append(d.name)
                    if (d.mac == pref) append("  ").append(getString(R.string.tag_preferred))
                    append("\n${d.mac}  (${d.rssi} dBm)")
                }
                textSize = 13f
                setTextColor(C_TEXT)
            }
            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            val btn = Button(this).apply {
                val linked = HrService.connected && d.mac == HrService.connectedMac
                text = getString(if (linked) R.string.btn_connected else R.string.btn_connect)
                textSize = 12f
                ghostBtn(this)
                if (linked) setTextColor(C_GREEN)
                setOnClickListener { connectToDevice(d.mac) }
            }
            row.addView(btn, LinearLayout.LayoutParams(-2, -2))
            deviceListContainer.addView(row, lp)
        }
    }

    private fun startDeviceScan() {
        requestRuntimePermissions {
            val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
            if (adapter == null || !adapter.isEnabled) {
                Toast.makeText(this, getString(R.string.toast_no_bt), Toast.LENGTH_SHORT).show()
                return@requestRuntimePermissions
            }
            startService(Intent(this, HrService::class.java).apply { action = "SCAN" })
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Logger.log("ERROR: open url ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun connectToDevice(mac: String) {
        startService(Intent(this, HrService::class.java).apply {
            action = "CONNECT"
            putExtra("mac", mac)
        })
        Toast.makeText(this, getString(R.string.toast_connecting, mac), Toast.LENGTH_SHORT).show()
    }

    private fun ipOf(s: String): String? {
        val parts = s.trim().split(".")
        if (parts.size != 4) return null
        if (parts.any { it.toIntOrNull() ?: -1 !in 0..255 }) return null
        return s.trim()
    }

    private fun requestRuntimePermissions(onDone: () -> Unit) {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            needed += Manifest.permission.BLUETOOTH_SCAN
            needed += Manifest.permission.BLUETOOTH_CONNECT
        }
        if (Build.VERSION.SDK_INT <= 30) needed += Manifest.permission.ACCESS_FINE_LOCATION
        if (Build.VERSION.SDK_INT >= 33) needed += Manifest.permission.POST_NOTIFICATIONS
        val missing = needed.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) {
            onDone()
        } else {
            pendingPermissionAction = onDone
            requestPermissions(missing.toTypedArray(), 42)
        }
    }

    private var pendingPermissionAction: (() -> Unit)? = null

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 42) {
            val action = pendingPermissionAction
            pendingPermissionAction = null
            val btDenied = permissions.indices.any { i ->
                val p = permissions[i]
                val isBt = p == Manifest.permission.BLUETOOTH_SCAN ||
                    p == Manifest.permission.BLUETOOTH_CONNECT ||
                    p == Manifest.permission.ACCESS_FINE_LOCATION
                isBt && grantResults.getOrNull(i) != PackageManager.PERMISSION_GRANTED
            }
            if (!btDenied) action?.invoke()
        }
    }
}