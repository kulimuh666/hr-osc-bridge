package com.kulim.hroscc

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Simple file + ring-buffer logger. User expects .log files for debugging. */
object Logger {
    private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val ring = ArrayDeque<String>()
    var file: File? = null

    fun init(filesDir: File) {
        file = File(filesDir, "hroscc.log")
    }

    @Synchronized
    fun log(msg: String) {
        val line = "${fmt.format(Date())} $msg"
        try {
            file?.appendText(line + "\n")
        } catch (_: Exception) {}
        ring.addLast(line)
        while (ring.size > 400) ring.removeFirst()
    }

    @Synchronized
    fun tail(n: Int = 60): String =
        ring.toList().takeLast(n).joinToString("\n")
}