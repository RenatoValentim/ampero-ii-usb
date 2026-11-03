package com.renatovalentim.amperousb.protocol

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Converts a WAV file to the IR block the pedal expects (what the official editor sends with 0x04000000):
 * mono, 44.1 kHz, 24-bit PCM; the first 2048 samples, each sign-extended to a little-endian int32, zero padded.
 */
object IrImport {
    const val SAMPLES = 2048
    const val DATA_BYTES = SAMPLES * 4
    const val NAME_BYTES = 32
    const val MAX_NAME = 16
    /** Pedal address of the first user IR (the editor adds 30 to the user position). */
    const val USER_SLOT_OFFSET = 30

    class WavException(message: String) : Exception(message)

    data class Wav(val channels: Int, val sampleRate: Int, val bits: Int, val pcm: ByteArray, val frames: Int)

    /** Reads a RIFF/WAVE (PCM, 24-bit) file. Unknown chunks (LIST, junk, ...) are skipped. */
    fun parseWav(file: ByteArray): Wav {
        if (file.size < 44) throw WavException(tr("Arquivo muito pequeno"))
        val bb = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)
        if (String(file, 0, 4, Charsets.ISO_8859_1) != "RIFF" || String(file, 8, 4, Charsets.ISO_8859_1) != "WAVE")
            throw WavException(tr("Não é um arquivo WAV"))
        var pos = 12
        var channels = 0; var rate = 0; var bits = 0; var format = 0
        var dataOff = -1; var dataLen = 0
        while (pos + 8 <= file.size) {
            val id = String(file, pos, 4, Charsets.ISO_8859_1)
            val len = bb.getInt(pos + 4).toLong() and 0xFFFFFFFFL
            val body = pos + 8
            if (id == "fmt ") {
                if (body + 16 > file.size) throw WavException(tr("Cabeçalho incompleto"))
                format = bb.getShort(body).toInt() and 0xFFFF
                channels = bb.getShort(body + 2).toInt() and 0xFFFF
                rate = bb.getInt(body + 4)
                bits = bb.getShort(body + 14).toInt() and 0xFFFF
                // WAVE_FORMAT_EXTENSIBLE keeps the real format in the sub-format GUID
                if (format == 0xFFFE && len >= 26 && body + 26 <= file.size) format = bb.getShort(body + 24).toInt() and 0xFFFF
            } else if (id == "data") {
                dataOff = body
                dataLen = minOf(len, (file.size - body).toLong()).toInt()
                break
            }
            val next = body.toLong() + len + (len and 1L)
            if (next > file.size) break
            pos = next.toInt()
        }
        if (dataOff < 0) throw WavException(tr("Sem dados de áudio"))
        if (format != 1) throw WavException(tr("Só PCM é suportado"))
        if (bits != 24) throw WavException(trf("Precisa ser 24 bits (é %d)", bits))
        if (channels < 1) throw WavException(tr("Canais inválidos"))
        val frameBytes = 3 * channels
        val frames = dataLen / frameBytes
        if (frames == 0) throw WavException(tr("Arquivo sem amostras"))
        return Wav(channels, rate, bits, file.copyOfRange(dataOff, dataOff + frames * frameBytes), frames)
    }

    /** First channel of up to [SAMPLES] frames as 24-bit values sign-extended to int32 little-endian, zero padded to [DATA_BYTES]. */
    fun toIrData(wav: Wav): ByteArray {
        val out = ByteBuffer.allocate(DATA_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        val n = minOf(wav.frames, SAMPLES)
        val step = 3 * wav.channels
        for (i in 0 until n) {
            val o = i * step
            val v = (wav.pcm[o].toInt() and 0xFF) or ((wav.pcm[o + 1].toInt() and 0xFF) shl 8) or (wav.pcm[o + 2].toInt() shl 16)
            out.putInt(v) // wav.pcm[o+2] is signed, so shl 16 sign-extends
        }
        return out.array()
    }

    /** Name as stored on the pedal: no extension, at most 16 bytes, no control characters. */
    fun cleanName(fileName: String): String {
        val base = fileName.substringBeforeLast('.', fileName).filter { it >= ' ' && it.code < 127 }.trim()
        return base.take(MAX_NAME)
    }

    /** Sum of all bytes (location, name and data) as the editor computes it, 16 bits. */
    fun checksum(address: Int, nameBytes: ByteArray, data: ByteArray): Int {
        var sum = 0
        for (b in data) sum += b.toInt() and 0xFF
        for (b in nameBytes) sum += b.toInt() and 0xFF
        for (j in 0 until 4) sum += (address ushr (j * 8)) and 0xFF
        return sum and 0xFFFF
    }

    /** Body of the 0x04000000 message: address u32, name[32], data[8192], checksum u16. */
    fun body(userSlot: Int, fileName: String, wavFile: ByteArray): ByteArray {
        require(userSlot in 0 until 50) { "slot IR inválido: $userSlot" }
        val address = userSlot + USER_SLOT_OFFSET
        val data = toIrData(parseWav(wavFile))
        val name = ByteArray(NAME_BYTES)
        cleanName(fileName).toByteArray(Charsets.ISO_8859_1).copyInto(name)
        val bb = ByteBuffer.allocate(4 + NAME_BYTES + DATA_BYTES + 2).order(ByteOrder.LITTLE_ENDIAN)
        bb.putInt(address).put(name).put(data).putShort(checksum(address, name, data).toShort())
        return bb.array()
    }
}
