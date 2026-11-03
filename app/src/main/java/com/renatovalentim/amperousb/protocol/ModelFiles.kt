package com.renatovalentim.amperousb.protocol

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import com.renatovalentim.amperousb.data.UserModels
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A Sound Clone or NAM read back from the pedal, ready to be saved as a file. */
class ModelExport(val slot: Int, val name: String, val file: ByteArray, val isNam: Boolean) {
    /** ".bman" for the pedal's native NAM blob, ".clo" for a Sound Clone file. */
    val extension: String get() = if (isNam) "bman" else "clo"
    val fileName: String get() = (name.ifBlank { if (isNam) "NAM ${slot + 1}" else "Clone ${slot + 1}" }
        .map { if (it.isLetterOrDigit() || it in " -_+") it else '_' }.joinToString("")) + "." + extension
}

/**
 * Native NAM model as the pedal stores it: a ~8 KB blob that starts with "BMAN". It is produced by the
 * conversion done on the Hotone side (the editor's native library), so the app only moves it around
 * (backup, restore, copy between slots); it does not convert .nam files itself.
 */
object NamModel {
    const val MAGIC: String = "BMAN"
    const val MIN_BYTES: Int = 64
    const val MAX_BYTES: Int = 12_000 // the real ones are ~8 KB; a message cannot carry more than 16383 bytes

    fun validate(file: ByteArray): ByteArray {
        if (file.size < MIN_BYTES) throw ToneCatch.ToneException(tr("Arquivo NAM pequeno demais"))
        if (file.size > MAX_BYTES) throw ToneCatch.ToneException(tr("Arquivo NAM grande demais para a pedaleira (use um modelo leve)"))
        if (String(file, 0, 4, Charsets.ISO_8859_1) != MAGIC) throw ToneCatch.ToneException(tr("Não é um modelo NAM da pedaleira (esperado .bman)"))
        return file
    }

    fun importBody(slot: Int, name: String, file: ByteArray): ByteArray = ToneCatch.envelope(slot, name, validate(file))
}

/** Parser of the reply to a Sound Clone / NAM export request: sum16 u16, 0 u16, slot u32, name[20], 1 u32, file. */
object ModelExchange {
    private const val HEAD: Int = 4 + 4 + ToneCatch.NAME_BYTES + 4

    fun parse(data: ByteArray, isNam: Boolean): ModelExport? {
        if (data.size <= HEAD) return null
        val b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val stored = b.getShort(0).toInt() and 0xFFFF
        if (stored != ToneCatch.sum16(data.copyOfRange(4, data.size))) return null
        val slot = b.getInt(4)
        if (slot !in 0 until UserModels.TONE_COUNT) return null
        val file = data.copyOfRange(HEAD, data.size)
        val magic = String(file, 0, minOf(4, file.size), Charsets.ISO_8859_1)
        if (isNam && magic != NamModel.MAGIC) return null
        if (!isNam && magic != "HTSI" && magic != "VTSI") return null
        return ModelExport(slot, Commands.cString(data, 8, ToneCatch.NAME_BYTES), file, isNam)
    }
}
