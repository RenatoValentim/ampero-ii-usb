package com.renatovalentim.amperousb.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Hotone Ampero II SysEx protocol (confirmed over USB on an MP-350).
 *
 * Frame: F0 21 25 'M' 'P' ser 00 checksum trans lenL lenH offL offH <nibbles> F7
 *  - checksum (host->pedal) = sum(nibbles) & 0x7F
 *  - trans: 0x11 = request (pedal answers), 0x12 = set / notification
 *  - lenL/lenH, offL/offH: 7-bit halves of payload length and fragment offset
 *  - nibbles: each payload byte as (high nibble, low nibble)
 * Payload (reassembled): cmd u32 LE | dataLen u32 LE | data (LZO1X)
 */
object AmperoProtocol {
    const val TRANS_REQUEST: Int = 0x11
    const val TRANS_PUSH: Int = 0x12
    private val HEADER_PREFIX: ByteArray = byteArrayOf(0x21, 0x25, 0x4D, 0x50)

    fun checksum(nibbles: ByteArray): Int = nibbles.sumOf { it.toInt() and 0xFF } and 0x7F

    fun toNibbles(data: ByteArray): ByteArray {
        val out = ByteArray(data.size * 2)
        for (i in data.indices) {
            val b = data[i].toInt() and 0xFF
            out[2 * i] = (b shr 4).toByte()
            out[2 * i + 1] = (b and 0x0F).toByte()
        }
        return out
    }

    fun fromNibbles(nib: ByteArray, offset: Int, count: Int): ByteArray? {
        if (count % 2 != 0) return null
        val out = ByteArray(count / 2)
        for (i in out.indices) {
            val hi = nib[offset + 2 * i].toInt() and 0xFF
            val lo = nib[offset + 2 * i + 1].toInt() and 0xFF
            if (hi > 0x0F || lo > 0x0F) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    /** Build host->pedal SysEx fragments (each a complete F0..F7 message). */
    fun buildFrames(cmd: Int, data: ByteArray, trans: Int = TRANS_PUSH, chunkSize: Int = 64): List<ByteArray> {
        val body = if (data.isEmpty()) data else Lzo.store(data)
        val payload = ByteBuffer.allocate(8 + body.size).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(cmd).putInt(body.size).put(body).array()
        val frames = ArrayList<ByteArray>()
        var off = 0
        do {
            val end = minOf(payload.size, off + chunkSize)
            val nib = toNibbles(payload.copyOfRange(off, end))
            val frame = ByteArray(1 + 12 + nib.size + 1)
            frame[0] = 0xF0.toByte()
            HEADER_PREFIX.copyInto(frame, 1)
            frame[5] = 0 // ser
            frame[6] = 0 // resv
            frame[7] = checksum(nib).toByte()
            frame[8] = trans.toByte()
            frame[9] = (payload.size and 0x7F).toByte()
            frame[10] = (payload.size shr 7).toByte()
            frame[11] = (off and 0x7F).toByte()
            frame[12] = (off shr 7).toByte()
            nib.copyInto(frame, 13)
            frame[frame.size - 1] = 0xF7.toByte()
            frames += frame
            off = end
        } while (off < payload.size)
        return frames
    }

    data class Fragment(val trans: Int, val totalLen: Int, val offset: Int, val chunk: ByteArray)

    /** Parse one complete SysEx (F0..F7). Returns null if it is not an Ampero frame. */
    fun parseFrame(sysex: ByteArray): Fragment? {
        if (sysex.size < 14 || (sysex[0].toInt() and 0xFF) != 0xF0 || (sysex.last().toInt() and 0xFF) != 0xF7) return null
        for (i in HEADER_PREFIX.indices) if (sysex[1 + i] != HEADER_PREFIX[i]) return null
        fun u(i: Int) = sysex[i].toInt() and 0xFF
        val chunk = fromNibbles(sysex, 13, sysex.size - 14) ?: return null
        return Fragment(trans = u(8), totalLen = u(9) or (u(10) shl 7), offset = u(11) or (u(12) shl 7), chunk = chunk)
    }
}

/** A complete application message. */
data class AmperoMessage(val cmd: Int, val trans: Int, val data: ByteArray) {
    val isPush: Boolean get() = trans == AmperoProtocol.TRANS_PUSH
    override fun toString(): String =
        "cmd=0x%08X %s trans=0x%02X data[%d]=%s".format(
            cmd, Commands.name(cmd), trans, data.size,
            data.take(48).joinToString(" ") { "%02x".format(it) } + if (data.size > 48) " …" else ""
        )

    fun u32(offset: Int): Int = ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int
    fun u16(offset: Int): Int = ByteBuffer.wrap(data, offset, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
    fun f32(offset: Int): Float = ByteBuffer.wrap(data, offset, 4).order(ByteOrder.LITTLE_ENDIAN).float
}

/** Joins fragments back into messages (one stream per direction). */
class Reassembler {
    private val buf = ByteBuilder(1024)
    private var expected: Int = -1

    fun feed(sysex: ByteArray): AmperoMessage? {
        val f = AmperoProtocol.parseFrame(sysex) ?: return null
        if (f.offset == 0) {
            buf.clear(); expected = f.totalLen
        } else if (f.offset != buf.size) {
            buf.clear(); expected = -1 // lost a fragment
            return null
        }
        buf.addAll(f.chunk, 0, f.chunk.size)
        if (expected < 0 || buf.size < expected) return null
        val payload = buf.toByteArray().copyOf(expected)
        buf.clear(); expected = -1
        if (payload.size < 8) return null
        val bb = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = bb.int
        val len = bb.int
        val body = payload.copyOfRange(8, minOf(payload.size, 8 + len))
        val data = if (body.isEmpty()) body else try {
            Lzo.decompress(body)
        } catch (e: Lzo.LzoException) {
            body
        }
        return AmperoMessage(cmd, f.trans, data)
    }
}

/** Known command codes. Names marked (?) are inferred from the official app, not yet confirmed. */
object Commands {
    const val PRESET_INDEX: Int = 0x00090000 // push u32 = select patch; request = read current index
    const val PRESET_DATA: Int = 0x01000000 // request u32 = LOAD patch and get its dump; pushed on patch change
    const val PRESET_LIST: Int = 0x01080000 // request: u16 index[300] + name[300][17] + extra
    const val SLOT_PARAM: Int = 0x01040003 // u16 slot, u16 param, f32 value
    const val SLOT_STATES: Int = 0x01090004 // pushed when an effect is toggled on the pedal
    const val PRESET_CHANGED: Int = 0x03000003 // pushed: u32 1 = edited/unsaved, 0 = clean
    const val SCENE: Int = 0x03000001
    const val FIRMWARE: Int = 0x03000005

    const val PRESET_COUNT: Int = 300
    private const val NAME_LEN: Int = 17

    fun name(cmd: Int): String = when (cmd) {
        PRESET_INDEX -> "preset.index"
        PRESET_DATA -> "preset.data"
        PRESET_LIST -> "preset.list"
        SLOT_PARAM -> "slot.param"
        SLOT_STATES -> "slot.states"
        PRESET_CHANGED -> "preset.changed"
        SCENE -> "scene"
        FIRMWARE -> "firmware(?)"
        0x00080003 -> "global.toggle(?)"
        0x01040002 -> "slot.alg"
        0x000A0000 -> "drum"
        0x000A0001 -> "drum.sync"
        0x000A0002 -> "drum.volume"
        0x000A0003 -> "drum.bpm"
        0x000A0004 -> "drum.style"
        0x000A0005 -> "drum.play"
        0x01090008 -> "scene.?(?)"
        0x01060001 -> "exp.state(?)"
        0x010A0003 -> "slot.time(?)"
        else -> "?"
    }

    private fun le32(v: Int): ByteArray = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

    fun selectPatch(index: Int): List<ByteArray> =
        AmperoProtocol.buildFrames(PRESET_INDEX, le32(index), AmperoProtocol.TRANS_PUSH)

    fun requestCurrentIndex(): List<ByteArray> =
        AmperoProtocol.buildFrames(PRESET_INDEX, ByteArray(0), AmperoProtocol.TRANS_REQUEST)

    /** Loads the patch on the pedal (it switches!) and returns its full dump. */
    fun loadPatchData(index: Int): List<ByteArray> =
        AmperoProtocol.buildFrames(PRESET_DATA, le32(index), AmperoProtocol.TRANS_REQUEST)

    fun requestPresetList(): List<ByteArray> =
        AmperoProtocol.buildFrames(PRESET_LIST, ByteArray(0), AmperoProtocol.TRANS_REQUEST)

    fun requestScene(): List<ByteArray> =
        AmperoProtocol.buildFrames(SCENE, ByteArray(0), AmperoProtocol.TRANS_REQUEST)

    /** Experimental: the official app sends this to change scene. */
    fun selectScene(scene: Int): List<ByteArray> =
        AmperoProtocol.buildFrames(SCENE, le32(scene), AmperoProtocol.TRANS_PUSH)

    /**
     * Experimental: turn slots on/off in a scene. Same 28-byte layout the pedal pushes:
     * [scene][12 x on/off][15 bytes tail, copied from the last push when available].
     */
    fun setSlotStates(scene: Int, states: BooleanArray, tail: ByteArray?): List<ByteArray> {
        val data = ByteArray(SLOT_STATES_LEN)
        data[0] = scene.toByte()
        for (i in 0 until 12) data[1 + i] = if (states[i]) 1 else 0
        tail?.copyInto(data, 13, 0, minOf(tail.size, SLOT_STATES_LEN - 13))
        return AmperoProtocol.buildFrames(SLOT_STATES, data, AmperoProtocol.TRANS_PUSH)
    }

    /**
     * Experimental: put an effect model in a slot. Layout from the official app:
     * slot u8 | algID u8 | model u32 (algorithm code) | onOff u8.
     */
    fun changeAlg(slot: Int, code: Int, on: Boolean = true): List<ByteArray> {
        val data = ByteBuffer.allocate(7).order(ByteOrder.LITTLE_ENDIAN)
            .put(slot.toByte()).put((code ushr 24).toByte()).putInt(code).put((if (on) 1 else 0).toByte()).array()
        return AmperoProtocol.buildFrames(CHANGE_ALG, data, AmperoProtocol.TRANS_PUSH)
    }

    /** Experimental drum machine controls (codes from the official app; value as u32). */
    fun drum(cmd: Int, value: Int): List<ByteArray> = AmperoProtocol.buildFrames(cmd, le32(value), AmperoProtocol.TRANS_PUSH)
    fun requestDrum(): List<ByteArray> = AmperoProtocol.buildFrames(DRUM, ByteArray(0), AmperoProtocol.TRANS_REQUEST)

    const val CHANGE_ALG: Int = 0x01040002
    const val DRUM: Int = 0x000A0000
    const val DRUM_SYNC: Int = 0x000A0001
    const val DRUM_VOLUME: Int = 0x000A0002
    const val DRUM_BPM: Int = 0x000A0003
    const val DRUM_STYLE: Int = 0x000A0004
    const val DRUM_STATE: Int = 0x000A0005

    const val SLOT_STATES_LEN: Int = 28
    const val ALL_SLOT_STATES: Int = 0x01090008 // pushed: 4 scenes x 12 on/off bytes

    fun setParam(slot: Int, param: Int, value: Float): List<ByteArray> {
        val data = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(slot.toShort()).putShort(param.toShort()).putFloat(value).array()
        return AmperoProtocol.buildFrames(SLOT_PARAM, data, AmperoProtocol.TRANS_PUSH)
    }

    /** Patch name from a PRESET_DATA dump (index u32 at 0, name at 34). */
    fun presetDumpName(data: ByteArray): String? {
        if (data.size < 34 + 2) return null
        return cString(data, 34, 32)
    }

    /** Names from a PRESET_LIST answer. */
    fun parsePresetList(data: ByteArray): List<String> {
        val base = PRESET_COUNT * 2
        if (data.size < base + PRESET_COUNT * NAME_LEN) return emptyList()
        return (0 until PRESET_COUNT).map { cString(data, base + it * NAME_LEN, NAME_LEN) }
    }

    private fun cString(data: ByteArray, offset: Int, max: Int): String {
        var end = offset
        while (end < minOf(data.size, offset + max) && data[end].toInt() != 0) end++
        return String(data, offset, end - offset, Charsets.ISO_8859_1)
    }
}

/** Splits a raw MIDI byte stream (as delivered by Android, in arbitrary chunks) into messages. */
class MidiStreamParser(
    private val onSysex: (ByteArray) -> Unit,
    private val onShort: (ByteArray) -> Unit,
) {
    private val sysex = ByteBuilder(4096)
    private var inSysex = false
    private val short = ByteArray(3)
    private var shortLen = 0
    private var shortNeed = 0

    fun feed(bytes: ByteArray, offset: Int = 0, count: Int = bytes.size) {
        for (i in offset until offset + count) {
            val b = bytes[i].toInt() and 0xFF
            if (b >= 0xF8) continue // real-time (clock, active sensing)
            when {
                b == 0xF0 -> {
                    inSysex = true; sysex.clear(); sysex.add(b.toByte())
                }
                b == 0xF7 -> if (inSysex) {
                    sysex.add(b.toByte()); inSysex = false; onSysex(sysex.toByteArray())
                }
                inSysex && b < 0x80 -> sysex.add(b.toByte())
                b >= 0x80 -> {
                    inSysex = false
                    short[0] = b.toByte(); shortLen = 1
                    shortNeed = when (b and 0xF0) {
                        0xC0, 0xD0 -> 2
                        0xF0 -> 1
                        else -> 3
                    }
                    if (shortNeed == 1) onShort(short.copyOf(1))
                }
                shortLen in 1 until shortNeed -> {
                    short[shortLen++] = b.toByte()
                    if (shortLen == shortNeed) {
                        onShort(short.copyOf(shortLen)); shortLen = 1 // running status
                    }
                }
            }
        }
    }
}
