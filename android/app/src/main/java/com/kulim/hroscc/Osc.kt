package com.kulim.hroscc

import java.io.ByteArrayOutputStream

/**
 * Minimal OSC 1.0 encoder (no external deps).
 * Message: address (padded to 4-byte multiple, NUL-terminated)
 *        + type-tag string (padded) + arguments.
 */
object Osc {

    private fun pad4(s: String): ByteArray {
        val b = s.toByteArray(Charsets.US_ASCII)
        val size = ((b.size + 4) / 4) * 4
        val out = ByteArray(size)
        System.arraycopy(b, 0, out, 0, b.size)
        return out
    }

    private fun base(addr: String, tags: String): ByteArrayOutputStream {
        val bos = ByteArrayOutputStream()
        bos.write(pad4(addr))
        bos.write(pad4("," + tags))
        return bos
    }

    fun int(addr: String, v: Int): ByteArray {
        val bos = base(addr, "i")
        bos.write((v ushr 24) and 0xFF); bos.write((v ushr 16) and 0xFF)
        bos.write((v ushr 8) and 0xFF); bos.write(v and 0xFF)
        return bos.toByteArray()
    }

    fun float(addr: String, v: Float): ByteArray {
        val bits = java.nio.ByteBuffer.allocate(4).putFloat(v).array()
        val bos = base(addr, "f")
        bos.write(bits)
        return bos.toByteArray()
    }

    /** true -> ",T" (no arg), false -> ",F" (no arg) */
    fun bool(addr: String, v: Boolean): ByteArray =
        base(addr, if (v) "T" else "F").toByteArray()
}