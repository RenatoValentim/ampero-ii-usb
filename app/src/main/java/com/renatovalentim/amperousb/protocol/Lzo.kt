package com.renatovalentim.amperousb.protocol

/** LZO1X (minilzo format) helpers. The pedal compresses every TLV payload with minilzo. */
object Lzo {

    class LzoException(message: String) : Exception(message)

    /** Decompress a raw LZO1X stream (no header). */
    fun decompress(src: ByteArray, maxOut: Int = 1 shl 24): ByteArray {
        val out = ByteBuilder(maxOf(64, src.size * 3))
        var ip = 0
        val n = src.size
        var state = 0 // literals copied before the current instruction (0, 1..3, 4 = 4+)

        fun u(i: Int): Int {
            if (i >= n) throw LzoException("truncated input")
            return src[i].toInt() and 0xFF
        }

        fun copyMatch(distFromEnd: Int, length: Int) {
            val start = out.size - distFromEnd
            if (start < 0) throw LzoException("match before start of output")
            for (k in 0 until length) out.add(out[start + k])
            if (out.size > maxOut) throw LzoException("output too large")
        }

        fun copyLiterals(count: Int) {
            if (ip + count > n) throw LzoException("literal run past end of input")
            out.addAll(src, ip, count)
            ip += count
        }

        fun extLen(base: Int): Int {
            var len = 0
            while (u(ip) == 0) {
                len += 255; ip++
            }
            len += base + u(ip)
            ip++
            return len
        }

        if (n == 0) throw LzoException("empty input")
        if (u(0) > 17) {
            val t = u(0) - 17
            ip = 1
            copyLiterals(t)
            state = if (t < 4) t else 4
        }

        while (true) {
            var t = u(ip++)
            val trailing: Int
            when {
                t < 16 -> {
                    if (state == 0) {
                        if (t == 0) t = extLen(15)
                        copyLiterals(t + 3)
                        state = 4
                        continue
                    }
                    if (state == 4) {
                        copyMatch(1 + 0x0800 + (t shr 2) + (u(ip++) shl 2), 3)
                    } else {
                        copyMatch(1 + (t shr 2) + (u(ip++) shl 2), 2)
                    }
                    trailing = t and 3
                }
                t >= 64 -> {
                    copyMatch(1 + ((t shr 2) and 7) + (u(ip++) shl 3), (t shr 5) + 1)
                    trailing = t and 3
                }
                t >= 32 -> {
                    var len = t and 31
                    if (len == 0) len = extLen(31)
                    val d = u(ip) or (u(ip + 1) shl 8)
                    ip += 2
                    copyMatch(1 + (d shr 2), len + 2)
                    trailing = d and 3
                }
                else -> {
                    var len = t and 7
                    if (len == 0) len = extLen(7)
                    val d = u(ip) or (u(ip + 1) shl 8)
                    ip += 2
                    val dist = ((t and 8) shl 11) + (d shr 2)
                    if (dist == 0) break // end of stream
                    copyMatch(dist + 0x4000, len + 2)
                    trailing = d and 3
                }
            }
            if (trailing > 0) copyLiterals(trailing)
            state = trailing
        }
        return out.toByteArray()
    }

    /** Encode as a valid LZO1X stream made of literals only (accepted by any LZO1X decompressor). */
    fun store(data: ByteArray): ByteArray {
        val out = ByteBuilder(data.size + 8)
        if (data.isEmpty()) return byteArrayOf(0x11, 0, 0)
        if (data.size <= 238) {
            out.add((17 + data.size).toByte())
        } else {
            var rem = data.size - 3 - 15
            out.add(0)
            while (rem > 255) {
                out.add(0); rem -= 255
            }
            out.add(rem.toByte())
        }
        out.addAll(data, 0, data.size)
        out.add(0x11); out.add(0); out.add(0)
        return out.toByteArray()
    }
}

/** Minimal growable byte buffer. */
class ByteBuilder(initial: Int = 64) {
    private var buf = ByteArray(initial)
    var size: Int = 0
        private set

    operator fun get(i: Int): Byte = buf[i]

    fun add(b: Byte) {
        ensure(size + 1)
        buf[size++] = b
    }

    fun addAll(src: ByteArray, offset: Int, count: Int) {
        ensure(size + count)
        System.arraycopy(src, offset, buf, size, count)
        size += count
    }

    fun clear() {
        size = 0
    }

    fun toByteArray(): ByteArray = buf.copyOf(size)

    private fun ensure(cap: Int) {
        if (cap > buf.size) buf = buf.copyOf(maxOf(cap, buf.size * 2))
    }
}
