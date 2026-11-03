package com.renatovalentim.amperousb.protocol

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/**
 * Turns a light NAM file (.nam JSON, like the TONE3000 "A2" slimmable models) into the pedal's native
 * NAM blob ("BMAN"), so NAM models can be imported from the phone without the PC editor.
 *
 * Layout found by comparing .nam files with the blobs read back from the pedal (byte-identical):
 *  0 "BMAN" | 4 u32 version (1) | 8 u32 total size | 12 u32 header size (496) | 16 u32 weight count
 *  20 u32 (413, fixed for this network) | 24 u32 CRC32 of the whole blob with this field left out
 *  32 4 bytes (0, 7, 0, 1) | 36 f64 sample rate | 44 f64 loudness | 80..495 network description
 *  496 weights, float32 little endian, in the same order as the .nam "weights" array.
 * The network description is fixed for the only architecture the pedal runs (see [LITE_DILATIONS]), so
 * any other model is refused instead of being sent to the pedal.
 */
object NamConverter {
    class NamException(message: String) : Exception(message)

    const val HEADER_BYTES: Int = 496
    const val LITE_WEIGHTS: Int = 1871
    val LITE_DILATIONS: List<Int> = listOf(1, 3, 7, 17, 41, 101, 239, 1, 3, 7, 17, 41, 101, 239, 1, 13, 1, 3, 7, 17, 41, 101, 239)
    val LITE_KERNELS: List<Int> = List(14) { 6 } + listOf(15, 15) + List(7) { 6 }

    private val HEADER: ByteArray = hex(
        "424d414e0100000000000000f0010000000000009d010000000000000000000000070001000000000000000000000000" +
        "000000000000000000000000000000000000000000000000000000000000000003009901010001000100010001000300" +
        "030010000117010001000101000000010001000002000100020001000200010002000100020001000200010002000100" +
        "02000100010000000300000007000000110000002900000065000000ef00000001000000030000000700000011000000" +
        "2900000065000000ef000000010000000d000000010000000300000007000000110000002900000065000000ef000000" +
        "060006000600060006000600060006000600060006000600060006000f000f0006000600060006000600060006000401" +
        "0ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c0401" +
        "0ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c0401" +
        "0ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c04010ad7233c0000000000000000" +
        "000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
        "00000000000000000000000000000000"
    )

    class Converted(val name: String, val blob: ByteArray)

    /** True when the bytes look like a .nam (JSON) file rather than a native blob. */
    fun looksLikeNam(file: ByteArray): Boolean = file.firstOrNull { it.toInt().toChar() !in " \t\r\n" }?.toInt() == '{'.code

    fun convert(json: String): Converted {
        val root = try { JSONObject(json) } catch (e: Exception) { throw NamException(tr("Arquivo .nam inválido")) }
        val model = pickLite(root)
        val config = model.optJSONObject("config") ?: throw NamException(tr("Arquivo .nam sem configuração"))
        checkArchitecture(config)
        val weights = model.optJSONArray("weights") ?: throw NamException(tr("Arquivo .nam sem pesos"))
        if (weights.length() != LITE_WEIGHTS) throw NamException(tr("Modelo não suportado: a Ampero só aceita NAM leve (A2 do TONE3000)"))
        val sampleRate = model.optDouble("sample_rate", root.optDouble("sample_rate", 48000.0))
        if (sampleRate.isNaN() || sampleRate !in 8000.0..192000.0) throw NamException(tr("Taxa de amostragem inválida"))
        val loudness = model.optJSONObject("metadata")?.optDouble("loudness", Double.NaN)
            ?.takeUnless { it.isNaN() } ?: root.optJSONObject("metadata")?.optDouble("loudness", 0.0) ?: 0.0
        val blob = ByteBuffer.allocate(HEADER_BYTES + 4 * LITE_WEIGHTS).order(ByteOrder.LITTLE_ENDIAN)
        blob.put(HEADER)
        for (i in 0 until LITE_WEIGHTS) {
            val w = weights.optDouble(i, Double.NaN)
            if (w.isNaN() || w.isInfinite()) throw NamException(tr("Peso inválido no arquivo .nam"))
            blob.putFloat(w.toFloat())
        }
        blob.putInt(8, blob.capacity()).putInt(16, LITE_WEIGHTS).putDouble(36, sampleRate).putDouble(44, if (loudness.isFinite()) loudness else 0.0)
        val out = blob.array()
        ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).putInt(24, crc(out))
        val name = root.optJSONObject("metadata")?.optString("name").orEmpty().ifBlank { model.optJSONObject("metadata")?.optString("name").orEmpty() }
        return Converted(name.filter { it >= ' ' && it.code < 127 }.trim(), out)
    }

    /** CRC32 of the blob without the CRC field itself (offset 24..27). */
    fun crc(blob: ByteArray): Int = CRC32().apply { update(blob, 0, 24); update(blob, 28, blob.size - 28) }.value.toInt()

    /** A slimmable container holds several sizes; the pedal runs the smallest one. */
    private fun pickLite(root: JSONObject): JSONObject {
        if (root.optString("architecture") != "SlimmableContainer") return root
        val subs: JSONArray = root.optJSONObject("config")?.optJSONArray("submodels") ?: throw NamException(tr("Arquivo .nam sem submodelos"))
        var best: JSONObject? = null
        var bestValue = Double.MAX_VALUE
        for (i in 0 until subs.length()) {
            val s = subs.optJSONObject(i) ?: continue
            val v = s.optDouble("max_value", Double.MAX_VALUE)
            if (v < bestValue && s.optJSONObject("model") != null) { bestValue = v; best = s.optJSONObject("model") }
        }
        return best ?: throw NamException(tr("Arquivo .nam sem submodelos"))
    }

    private fun checkArchitecture(config: JSONObject) {
        val layers = config.optJSONArray("layers")
        val l = layers?.optJSONObject(0)
        fun ints(a: JSONArray?): List<Int> = if (a == null) emptyList() else (0 until a.length()).map { a.optInt(it, -1) }
        val ok = layers != null && layers.length() == 1 && l != null &&
            l.optInt("channels") == 3 && l.optInt("bottleneck", 3) == 3 &&
            ints(l.optJSONArray("dilations")) == LITE_DILATIONS && ints(l.optJSONArray("kernel_sizes")) == LITE_KERNELS &&
            l.optJSONObject("head")?.optInt("kernel_size") == 16
        if (!ok) throw NamException(tr("Modelo não suportado: a Ampero só aceita NAM leve (A2 do TONE3000)"))
    }

    private fun hex(s: String): ByteArray = ByteArray(s.length / 2) { ((Character.digit(s[2 * it], 16) shl 4) or Character.digit(s[2 * it + 1], 16)).toByte() }
}
