package com.renatovalentim.amperousb.protocol

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Sound Clone ("tone catch") files, as the official editor reads them: a 24-byte header, 112 bytes of filter data and an
 * "extend" area (8704 bytes on this pedal, the high-end platform). A file made for a smaller platform is padded to size.
 */
object ToneCatch {
    const val MAGIC_TONE: Int = 0x49535448 // "HTSI"
    const val MAGIC_CLO: Int = 0x49535456  // "VTSI" (made by the NAM converter)
    const val HEADER_BYTES = 24
    const val DATA_BYTES = 3 * 8 + 2 * 8 + 3 * 8 + 2 * 8 + 4 * 4 + 16 // 112
    const val EXTEND_HIGH = (128 + 2048) * 4
    const val FILE_BYTES = HEADER_BYTES + DATA_BYTES + EXTEND_HIGH // 8840
    const val NAME_BYTES = 20
    /** Offset of the date field: the file CRC covers everything from here to `size`. */
    private const val CRC_FROM = 12
    private const val OFFSET_SIZE = 4
    private const val OFFSET_CRC = 8
    private const val OFFSET_EXTEND_SIZE = 20
    private const val OFFSET_H2_SIZE = HEADER_BYTES + 3 * 8 + 2 * 8 + 3 * 8 + 2 * 8 + 16 + 8 + 4

    class ToneException(message: String) : Exception(message)

    private val TABLE: IntArray = IntArray(256) { i ->
        var c = i
        repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xA001 else c ushr 1 }
        c
    }

    /** The editor's CRC16 (Modbus polynomial, start 0xFFFF) with its high/low byte order. */
    fun crc16(data: ByteArray, from: Int = 0, to: Int = data.size): Int {
        var hi = 0xFF; var lo = 0xFF
        for (k in from until to) {
            val idx = (hi xor (data[k].toInt() and 0xFF)) and 0xFF
            hi = (lo xor (TABLE[idx] and 0xFF)) and 0xFF
            lo = (TABLE[idx] ushr 8) and 0xFF
        }
        return ((hi shl 8) or lo) and 0xFFFF
    }

    /** Sum of all bytes, 16 bits: the checksum of the transport message. */
    fun sum16(data: ByteArray, from: Int = 0, to: Int = data.size): Int {
        var s = 0
        for (k in from until to) s += data[k].toInt() and 0xFF
        return s and 0xFFFF
    }

    private fun bb(b: ByteArray) = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)

    /** Checks a file and returns it in the size the pedal expects (older, smaller files are padded and re-signed). */
    fun normalize(file: ByteArray): ByteArray {
        if (file.size < HEADER_BYTES + DATA_BYTES) throw ToneException(tr("Arquivo pequeno demais para ser um Sound Clone"))
        val b = bb(file)
        val magic = b.getInt(0)
        if (magic != MAGIC_TONE && magic != MAGIC_CLO) throw ToneException(tr("Não é um arquivo de Sound Clone"))
        val size = b.getInt(OFFSET_SIZE)
        if (size < HEADER_BYTES + DATA_BYTES || size > file.size) throw ToneException(tr("Arquivo de Sound Clone truncado"))
        val stored = b.getShort(OFFSET_CRC).toInt() and 0xFFFF
        if (crc16(file, CRC_FROM, size) != stored) throw ToneException(tr("Arquivo de Sound Clone corrompido (CRC)"))
        val extend = b.getInt(OFFSET_EXTEND_SIZE)
        if (extend < 0 || HEADER_BYTES + DATA_BYTES + extend != size) throw ToneException(tr("Tamanho do Sound Clone inconsistente"))
        if (extend > EXTEND_HIGH) throw ToneException(tr("Sound Clone de outra plataforma (grande demais)"))
        if (extend == EXTEND_HIGH) return file.copyOf(size)
        val out = ByteArray(FILE_BYTES)
        file.copyInto(out, 0, 0, size)
        val o = bb(out)
        o.putInt(OFFSET_SIZE, FILE_BYTES)
        o.putInt(OFFSET_EXTEND_SIZE, EXTEND_HIGH)
        if (o.getInt(OFFSET_H2_SIZE) > 2048) o.putInt(OFFSET_H2_SIZE, 2048)
        o.putShort(OFFSET_CRC, crc16(out, CRC_FROM, FILE_BYTES).toShort())
        return out
    }

    /** Body of the 0x07000000 push: sum16 u16, 0 u16, slot u32, name[20], 1 u32, file. */
    fun importBody(slot: Int, name: String, file: ByteArray): ByteArray = envelope(slot, name, normalize(file))

    /** Same envelope for Sound Clone (0x07000000) and NAM (0x08000000) files: only the file inside differs. */
    fun envelope(slot: Int, name: String, tone: ByteArray): ByteArray {
        require(slot in 0 until com.renatovalentim.amperousb.data.UserModels.TONE_COUNT) { "slot inválido: $slot" }
        val nameBytes = ByteArray(NAME_BYTES)
        name.filter { it >= ' ' && it.code < 127 }.trim().take(com.renatovalentim.amperousb.data.UserModels.TONE_NAME_LEN - 1)
            .toByteArray(Charsets.ISO_8859_1).copyInto(nameBytes)
        val inner = ByteBuffer.allocate(4 + NAME_BYTES + 4 + tone.size).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(slot).put(nameBytes).putInt(1).put(tone).array()
        return ByteBuffer.allocate(4 + inner.size).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(sum16(inner).toShort()).putShort(0).put(inner).array()
    }

    /** File name without extension, as the clone's name. */
    fun cleanName(fileName: String): String = fileName.substringBeforeLast('.', fileName).filter { it >= ' ' && it.code < 127 }.trim()
        .take(com.renatovalentim.amperousb.data.UserModels.TONE_NAME_LEN - 1)
}
