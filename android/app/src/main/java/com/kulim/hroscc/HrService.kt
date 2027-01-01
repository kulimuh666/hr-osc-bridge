package com.kulim.hroscc

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelUuid
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Reads heart rate from a BLE HR device (e.g. Huawei watch in
 * "HR Data Broadcasts" mode) plus phone steps/battery, and streams
 * them as OSC messages to the configured ip:port.
 *
 * Config values follow HRtoVRChat_OSC: ip, port, MaxHR, MinHR.
 * Parameter set follows the HRtoVRChat_OSC avatar parameters.
 */
class HrService : Service() {

    data class HrDevice(val name: String, val mac: String, val rssi: Int, val lastSeen: Long)

    companion object {
        @Volatile var discoveredDevices: MutableMap<String, HrDevice> = java.util.concurrent.ConcurrentHashMap()
        @Volatile var hr: Int = 0
        @Volatile var sessionMin: Int = 0
        @Volatile var sessionMax: Int = 0
        @Volatile var connected: Boolean = false
        @Volatile var steps: Int = 0
        @Volatile var stepsSince: Int = 0
        @Volatile var battery: Int = -1
        @Volatile var charging: Boolean = false
        @Volatile var lastOsc: String = "-"
        @Volatile var running: Boolean = false
        @Volatile var deviceName: String = ""
        @Volatile var connectedMac: String = ""
    }

    private val handler = Handler(Looper.getMainLooper())
    // Eigener Sende-Thread: DatagramSocket.send() auf dem Main-Thread wirft (Network-on-main-thread)
    private var sendThread: android.os.HandlerThread? = null
    private var sendHandler: Handler? = null
    private var socket: DatagramSocket? = null
    private var gatt: BluetoothGatt? = null
    private var hrChar: BluetoothGattCharacteristic? = null
    private var scanner: BluetoothLeScanner? = null
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var preferredDevice: String? = null
    private var pickerScheduled = false

    private var ip = "127.0.0.1"
    private var port = 9000
    private var maxHR = 255.0
    private var minHR = 0.0
    private var prefix = "/avatar/parameters"
    private var sendSteps = true
    private var sendBattery = true
    private var rateMs = 1000
    private var stepsValid = false
    private var hrMin = 0
    private var hrMax = 0

    private var beatHigh = false

    /** Same pulse as HRtoVRChat_OSC: false, wait 60/(HR-0.2) s, true for 100 ms. */
    private fun scheduleBeat(goHigh: Boolean, delayMs: Long) {
        handler.postDelayed({
            if (!running) return@postDelayed
            if (goHigh) {
                if (hr <= 0) {
                    scheduleBeat(false, 1000)
                    return@postDelayed
                }
                beatHigh = true
                sendHandler?.post { sendOsc(Osc.bool("$prefix/isHRBeat", true)) }
                scheduleBeat(false, 100)
            } else {
                beatHigh = false
                sendHandler?.post { sendOsc(Osc.bool("$prefix/isHRBeat", false)) }
                val hrNow = hr
                val waitMs = if (hrNow > 0) (60000.0 / (hrNow - 0.2)).toLong().coerceAtLeast(1) else 1000L
                scheduleBeat(true, waitMs)
            }
        }, delayMs)
    }
    private var lastStepsSent = -1
    private var lastBatterySent = -1
    private var stepBaseline = -1 // -1 = noch nicht initialisiert (Zaehlerstand bei Programmstart)

    // Periodischer Full-State-Resend zur eingestellten Aktualisierungsrate
    private val resender = object : Runnable {
        override fun run() {
            if (!running) return
            sendHandler?.post { sendFullState() }
            handler.postDelayed(this, rateMs.toLong())
        }
    }

    private fun sendFullState() {
        if (connected && hr > 0) {
            sendHrValue(hr)
            sendOsc(Osc.bool("$prefix/isHRConnected", true))
            sendOsc(Osc.bool("$prefix/isHRActive", true))
        } else {
            sendOsc(Osc.bool("$prefix/isHRConnected", false))
            sendOsc(Osc.bool("$prefix/isHRActive", false))
        }
        if (sendSteps && stepsValid) sendOsc(Osc.int("$prefix/Steps", stepsSince))
        if (sessionMin > 0) sendOsc(Osc.int("$prefix/SessionHRMin", sessionMin))
        if (sessionMax > 0) sendOsc(Osc.int("$prefix/SessionHRMax", sessionMax))
        if (sendBattery && battery >= 0) {
            sendOsc(Osc.int("$prefix/Battery", battery))
            sendOsc(Osc.bool("$prefix/isCharging", charging))
        }
    }

    private val stepsSensor: Sensor? by lazy {
        (getSystemService(Context.SENSOR_SERVICE) as SensorManager)
            .getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    }

    private val stepsListener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            try {
                if (e.values.isEmpty()) return
                val s = e.values[0].toInt()
                if (stepBaseline < 0) {
                    stepBaseline = s
                    Logger.log("steps: baseline=$s (counting since program start)")
                } else if (s < stepBaseline) {
                    stepBaseline = s // Zaehler zurueckgesetzt (Reboot)
                }
                steps = s
                stepsSince = s - stepBaseline
                stepsValid = true
                if (sendSteps && stepsSince != lastStepsSent) {
                    lastStepsSent = stepsSince
                    sendOsc(Osc.int("$prefix/Steps", stepsSince))
                }
            } catch (ex: Exception) {
                Logger.log("ERROR: steps ${ex.javaClass.simpleName}: ${ex.message}")
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
            battery = pct
            charging = plugged != 0
            if (sendBattery && pct != lastBatterySent && pct >= 0) {
                lastBatterySent = pct
                sendOsc(Osc.int("$prefix/Battery", pct))
                sendOsc(Osc.bool("$prefix/isCharging", charging))
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Logger.init(filesDir)
        if (intent?.action == "STOP") {
            stopEverything()
            return START_NOT_STICKY
        }
        val targetMac = intent?.getStringExtra("mac")

        if (running) {
            when (intent?.action) {
                "SCAN" -> { discoveredDevices.clear(); pickerScheduled = false; startScan() }
                "CONNECT" -> targetMac?.let { connectToDevice(it) }
            }
            return START_STICKY
        }

        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val scanOk = checkSelfPermission(android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
            val connectOk = checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            if (!scanOk || !connectOk) {
                Logger.log("ERROR: bluetooth permission missing, not starting")
                stopSelf()
                return START_NOT_STICKY
            }
        }
        loadConfig()
        if (!startForegroundNotification()) return START_NOT_STICKY
        Logger.log("=== service start | target=$ip:$port prefix=$prefix MaxHR=$maxHR MinHR=$minHR rate=${rateMs}ms ===")

        socket = try { DatagramSocket() } catch (e: Exception) { null }
        if (socket == null) Logger.log("ERROR: could not open UDP socket")
        val st = android.os.HandlerThread("osc-sender")
        st.start()
        sendThread = st
        sendHandler = Handler(st.looper)

        // battery (sticky) + steps. Both can throw on Samsung if the permission
        // or the receiver flag is missing; a throw here kills the process.
        try {
            val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val battIntent = if (android.os.Build.VERSION.SDK_INT >= 33) {
                registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(batteryReceiver, filter)
            }
            battIntent?.let { batteryReceiver.onReceive(this, it) }
        } catch (e: Exception) {
            Logger.log("ERROR: battery receiver ${e.javaClass.simpleName}: ${e.message}")
        }
        try {
            val sensor = stepsSensor
            if (sensor == null) {
                Logger.log("WARN: no step counter sensor")
            } else {
                (getSystemService(Context.SENSOR_SERVICE) as SensorManager)
                    .registerListener(stepsListener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
        } catch (e: Exception) {
            Logger.log("ERROR: step sensor ${e.javaClass.simpleName}: ${e.message}")
        }

        handler.post { scheduleBeat(false, 0) }
        handler.post(resender)

        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = btManager.adapter
        if (adapter == null) {
            Logger.log("ERROR: no bluetooth adapter")
            stopEverything()
            return START_NOT_STICKY
        }
        bluetoothAdapter = adapter
        scanner = adapter.bluetoothLeScanner
        if (targetMac != null) connectToDevice(targetMac) else startScan()
        running = true
        return START_STICKY
    }

    private val hrServiceUuid: ParcelUuid =
        ParcelUuid.fromString("0000180d-0000-1000-8000-00805f9b34fb")

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            try {
                val record = result.scanRecord
                val uuids = record?.serviceUuids
                if (uuids == null || hrServiceUuid !in uuids) return
                val dev = result.device ?: return
                val address = dev.address ?: return
                val name = try {
                    dev.name
                } catch (_: SecurityException) {
                    null
                } ?: record.deviceName ?: "?"
                Logger.log("BLE candidate: $address name=$name rssi=${result.rssi}")
                discoveredDevices[address] = HrDevice(name, address, result.rssi, System.currentTimeMillis())
                if (!connected && gatt == null && !pickerScheduled) {
                    pickerScheduled = true
                    handler.postDelayed(autoConnectPicker, 3000)
                }
            } catch (e: Exception) {
                Logger.log("ERROR: scan result ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        override fun onBatchScanResults(results: MutableList<ScanResult>?) {}
        override fun onScanFailed(errorCode: Int) {
            Logger.log("ERROR: scan failed code=$errorCode")
        }
    }

    private val scanRetry = Runnable {
        if (!running || connected) return@Runnable
        Logger.log("WARN: no HR device found in 30s, retrying scan")
        startScan()
    }

    @SuppressLint("MissingPermission")
    private fun startScan() {
        handler.removeCallbacks(scanRetry)
        pickerScheduled = false
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            Logger.log("ERROR: bluetooth is off")
            return
        }
        if (scanner == null) scanner = adapter.bluetoothLeScanner
        val active = scanner
        if (active == null) {
            Logger.log("ERROR: no LE scanner")
            return
        }
        // Samsung (Fold) throws IllegalArgumentException if this callback is already
        // registered, and its hardware UUID filter drops or crashes on 180D adverts
        // that only appear in the scan response. Stop first, scan everything, keep
        // heart-rate devices in onScanResult.
        try { active.stopScan(scanCallback) } catch (_: Exception) {}
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .setReportDelay(0)
            .build()
        try {
            active.startScan(emptyList(), settings, scanCallback)
        } catch (e: Exception) {
            Logger.log("ERROR: startScan ${e.javaClass.simpleName}: ${e.message}")
            try { active.startScan(scanCallback) } catch (e2: Exception) {
                Logger.log("ERROR: startScan fallback ${e2.javaClass.simpleName}: ${e2.message}")
                return
            }
        }
        handler.postDelayed(scanRetry, 30_000)
    }

    @SuppressLint("MissingPermission")
    private fun connect(dev: BluetoothDevice) {
        try {
            scanner?.stopScan(scanCallback)
        } catch (_: Exception) {}
        try { gatt?.close() } catch (_: Exception) {}
        gatt = null
        connected = false
        connectedMac = dev.address
        val safeName = try { dev.name } catch (_: SecurityException) { null }
        Logger.log("connecting to ${dev.address} ($safeName)")
        deviceName = safeName ?: dev.address
        gatt = try {
            dev.connectGatt(this, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: Exception) {
            Logger.log("ERROR: connectGatt ${e.javaClass.simpleName}: ${e.message}")
            try {
                dev.connectGatt(this, false, gattCallback)
            } catch (e2: Exception) {
                Logger.log("ERROR: connectGatt fallback ${e2.javaClass.simpleName}: ${e2.message}")
                null
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectToDevice(mac: String) {
        getSharedPreferences("config", Context.MODE_PRIVATE).edit()
            .putString("preferred_device", mac).apply()
        preferredDevice = mac
        val dev = try {
            bluetoothAdapter?.getRemoteDevice(mac)
        } catch (e: Exception) {
            Logger.log("ERROR: connectToDevice ${e.javaClass.simpleName}: ${e.message}")
            null
        }
        if (dev == null) {
            Logger.log("ERROR: connectToDevice: cannot resolve $mac")
            return
        }
        val shown = try { dev.name } catch (_: SecurityException) { null }
        Logger.log("manual connect -> $mac ($shown)")
        connect(dev)
    }

    // Wartet kurz, sammelt Kandidaten, dann: bevorzugtes Gerät oder stärkstes Signal (RSSI)
    private val autoConnectPicker = object : Runnable {
        override fun run() {
            pickerScheduled = false
            if (!running || connected || gatt != null) return
            val cutoff = System.currentTimeMillis() - 60_000
            val stale = discoveredDevices.values.filter { it.lastSeen < cutoff }.map { it.mac }
            stale.forEach { discoveredDevices.remove(it) }
            val dev = pickBestDevice()
            if (dev == null) {
                Logger.log("WARN: picker: no HR device found")
                return
            }
            Logger.log("auto-connect: picking ${dev.mac} (${dev.name}, rssi=${dev.rssi})")
            connectToDevice(dev.mac)
        }
    }

    private fun pickBestDevice(): HrDevice? {
        val devices = discoveredDevices.values
        if (devices.isEmpty()) return null
        preferredDevice?.let { pref -> devices.firstOrNull { it.mac == pref }?.let { return it } }
        return devices.maxByOrNull { it.rssi }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            try {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    Logger.log("GATT connected, discovering services")
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    Logger.log("GATT disconnected (status=$status)")
                    connected = false
                    hr = 0
                    sendOsc(Osc.bool("$prefix/isHRConnected", false))
                    sendOsc(Osc.bool("$prefix/isHRActive", false))
                    updateNotification()
                    handler.postDelayed({ startScan() }, 5000)
                }
            } catch (e: Exception) {
                Logger.log("ERROR: gatt state ${e.javaClass.simpleName}: ${e.message}")
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            try {
                val svc: BluetoothGattService? = g.getService(java.util.UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb"))
                if (svc == null) {
                    Logger.log("ERROR: no Heart Rate Service (180d) — is HR Data Broadcasts on?")
                    return
                }
                hrChar = svc.getCharacteristic(java.util.UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb"))
                if (hrChar == null) {
                    Logger.log("ERROR: no HR Measurement characteristic (2a37)")
                    return
                }
                val ok = g.setCharacteristicNotification(hrChar, true)
                val desc = hrChar!!.getDescriptor(java.util.UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                desc?.let {
                    it.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    g.writeDescriptor(it)
                }
                Logger.log("notifications enabled=$ok")
                connected = true
                sendOsc(Osc.bool("$prefix/isHRConnected", true))
                sendOsc(Osc.bool("$prefix/isHRActive", true))
                updateNotification()
            } catch (e: Exception) {
                Logger.log("ERROR: gatt services ${e.javaClass.simpleName}: ${e.message}")
            }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
            try {
                if (ch.uuid == java.util.UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")) {
                    parseHeartRate(ch.value)
                }
            } catch (e: Exception) {
                Logger.log("ERROR: hr notify ${e.javaClass.simpleName}: ${e.message}")
            }
        }
    }

    private fun parseHeartRate(data: ByteArray?) {
        if (data == null || data.size < 2) return
        val flags = data[0].toInt() and 0xFF
        var idx = 1
        val newHr = if (flags and 0x01 != 0) {
            if (data.size < 3) return
            (data[1].toInt() and 0xFF) or ((data[2].toInt() and 0xFF) shl 8)
        } else {
            data[1].toInt() and 0xFF
        }.also { idx = if (flags and 0x01 != 0) 3 else 2 }

        var rrCount = 0
        if (flags and 0x02 != 0) idx += 2 // energy expended
        if (flags and 0x04 != 0 && data.size >= idx + 2) {
            rrCount = (data.size - idx) / 2
        }

        if (newHr in 20..250 && newHr != hr) {
            hr = newHr
            sendHrValue(newHr)
            if (hrMax == 0 || newHr > hrMax) {
                hrMax = newHr
                sessionMax = hrMax
                sendOsc(Osc.int("$prefix/SessionHRMax", hrMax))
            }
            if (hrMin == 0 || newHr < hrMin) {
                hrMin = newHr
                sessionMin = hrMin
                sendOsc(Osc.int("$prefix/SessionHRMin", hrMin))
            }
            if (rrCount > 0) Logger.log("HR=$newHr (RR intervals: $rrCount)")
            else Logger.log("HR=$newHr")
            updateNotification()
        }
    }

    /** HRtoVRChat_OSC: HR 0..255, digits, percent against MinHR..MaxHR (default 0..255). */
    private fun sendHrValue(bpm: Int) {
        val hrInt = bpm.coerceIn(0, 255)
        val digits = hrInt.toString().padStart(3, '0')
        val hundreds = digits[0] - '0'
        val tens = digits[1] - '0'
        val ones = digits[2] - '0'
        val max = maxHR.toFloat()
        val min = minHR.toFloat()
        val v = hrInt.toFloat()
        val pct = when {
            max == min -> if (v >= max) 1f else 0f
            v > max -> 1f
            v < min -> 0f
            else -> (v - min) / (max - min)
        }
        val full = 2f * pct - 1f
        sendOsc(Osc.int("$prefix/HR", hrInt))
        sendOsc(Osc.int("$prefix/onesHR", ones))
        sendOsc(Osc.int("$prefix/tensHR", tens))
        sendOsc(Osc.int("$prefix/hundredsHR", hundreds))
        sendOsc(Osc.float("$prefix/HRPercent", pct))
        sendOsc(Osc.float("$prefix/FullHRPercent", full))
    }

    private fun sendOsc(packet: ByteArray) {
        val s = socket ?: return
        val h = sendHandler ?: return
        h.post {
            try {
                val addr = InetAddress.getByName(ip)
                s.send(DatagramPacket(packet, packet.size, addr, port))
                lastOsc = String(packet, 0, minOf(24, packet.size), Charsets.US_ASCII).trimEnd('\u0000')
            } catch (e: Exception) {
                Logger.log("ERROR: OSC send failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
    }

    private fun loadConfig() {
        val p = getSharedPreferences("config", Context.MODE_PRIVATE)
        ip = p.getString("ip", "127.0.0.1") ?: "127.0.0.1"
        port = p.getInt("port", 9000)
        val storedMax = p.getFloat("maxhr", 255f)
        maxHR = if (storedMax == 150f) 255.0 else storedMax.toDouble()
        if (storedMax == 150f) p.edit().putFloat("maxhr", 255f).apply()
        minHR = p.getFloat("minhr", 0f).toDouble()
        prefix = p.getString("prefix", "/avatar/parameters") ?: "/avatar/parameters"
        sendSteps = p.getBoolean("sendsteps", false)
        sendBattery = p.getBoolean("sendbattery", true)
        rateMs = p.getInt("rate_ms", 1000).coerceIn(200, 60000)
        preferredDevice = p.getString("preferred_device", null)
    }

    private fun startForegroundNotification(): Boolean {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "hroscc"
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "HR OSC Bridge", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannel(ch)
        }
        val n = buildNotification()
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else {
                startForeground(1, n)
            }
        } catch (e: Exception) {
            // Samsung Fold throws SecurityException here when Suchen starts the
            // service before BLUETOOTH_CONNECT is granted. An uncaught throw kills the app.
            Logger.log("ERROR: startForeground ${e.javaClass.simpleName}: ${e.message}")
            stopSelf()
            return false
        }
        return true
    }

    private fun buildNotification(): Notification {
        val text = when {
            !connected -> getString(R.string.notif_waiting)
            hr > 0 && hrMin > 0 && hrMax > 0 -> getString(R.string.notif_hr_minmax_fmt, hr, hrMin, hrMax)
            hr > 0 -> getString(R.string.notif_hr_fmt, hr)
            else -> getString(R.string.notif_connected_waiting)
        }
        return Notification.Builder(this, "hroscc")
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(1, buildNotification())
        } catch (e: Exception) {
            Logger.log("ERROR: notification ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopEverything() {
        running = false
        hrMin = 0
        hrMax = 0
        sessionMin = 0
        sessionMax = 0
        handler.removeCallbacksAndMessages(null)
        try { scanner?.stopScan(scanCallback) } catch (_: Exception) {}
        try { gatt?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        try { sendThread?.quitSafely() } catch (_: Exception) {}
        sendThread = null
        sendHandler = null
        try { unregisterReceiver(batteryReceiver) } catch (_: Exception) {}
        stepsSensor?.let {
            try {
                (getSystemService(Context.SENSOR_SERVICE) as SensorManager)
                    .unregisterListener(stepsListener)
            } catch (e: Exception) {
                Logger.log("ERROR: step sensor stop ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        Logger.log("=== service stop ===")
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) {
            Logger.log("ERROR: stopForeground ${e.javaClass.simpleName}: ${e.message}")
        }
        stopSelf()
    }

    override fun onDestroy() {
        stopEverything()
        super.onDestroy()
    }
}