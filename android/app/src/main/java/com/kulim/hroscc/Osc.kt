package com.kulim.hroscc

import java.io.ByteArrayOutputStream

/**
 * Minimal OSC 1.0 encoder (no external deps).
 * Message: address (padded to 4-byte multiple, NUL-terminated)
 *        + type-tag string (padded) + arguments.
 */
object Osc {

    private fun pad4(s: String): ByteArray = padBytes(s.toByteArray(Charsets.US_ASCII))

    /** OSC strings are NUL-terminated and padded to 4 bytes. A multiple of 4 still needs the NUL. */
    private fun padBytes(b: ByteArray): ByteArray {
        val size = ((b.size + 1 + 3) / 4) * 4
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

    /**
     * /chatbox/input ,sTT
     * s is UTF-8, at most 144 characters.
     * sendNow true sends at once. notify true plays the chat sound.
     * The two bools are type tags only and have no data bytes.
     */
    fun chatbox(text: String, sendNow: Boolean, notify: Boolean): ByteArray {
        val tags = "s" + (if (sendNow) "T" else "F") + (if (notify) "T" else "F")
        val bos = base("/chatbox/input", tags)
        bos.write(padBytes(text.take(144).toByteArray(Charsets.UTF_8)))
        return bos.toByteArray()
    }
}