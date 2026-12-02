package com.renatovalentim.amperousb.protocol

import com.renatovalentim.amperousb.domain.namImportFrames
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random

class NamConverterTest {
    private fun wavenet(weights: Int = NamConverter.LITE_WEIGHTS, dilations: List<Int> = NamConverter.LITE_DILATIONS,
                        channels: Int = 3, loudness: Double = -17.5, seed: Long = 1): JSONObject {
        val rnd = Random(seed)
        val layer = JSONObject().put("input_size", 1).put("condition_size", 1).put("channels", channels).put("bottleneck", 3)
            .put("head", JSONObject().put("out_channels", 1).put("kernel_size", 16).put("bias", true))
            .put("kernel_sizes", JSONArray(NamConverter.LITE_KERNELS)).put("dilations", JSONArray(dilations))
        return JSONObject().put("version", "0.7.0").put("architecture", "WaveNet").put("sample_rate", 48000)
            .put("metadata", JSONObject().put("loudness", loudness).put("gain", 0.7))
            .put("config", JSONObject().put("layers", JSONArray().put(layer)).put("head_scale", 0.0089))
            .put("weights", JSONArray((0 until weights).map { rnd.nextGaussian() * 0.3 }))
    }

    /** Same shape as the TONE3000 files: a slimmable container with a light (0.5) and a full (1) model. */
    private fun slimmable(name: String = "BetterCallSaul", lite: JSONObject = wavenet()): JSONObject =
        JSONObject().put("version", "0.7.0").put("architecture", "SlimmableContainer").put("sample_rate", 48000)
            .put("metadata", JSONObject().put("name", name).put("loudness", -16.9))
            .put("config", JSONObject().put("submodels", JSONArray()
                .put(JSONObject().put("max_value", 1).put("model", wavenet(weights = 12146)))
                .put(JSONObject().put("max_value", 0.5).put("model", lite))))
            .put("weights", JSONArray())

    @Test fun blobHasThePedalLayout() {
        val lite = wavenet(loudness = -17.20663601376604)
        val c = NamConverter.convert(slimmable(lite = lite).toString())
        val b = ByteBuffer.wrap(c.blob).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(7980, c.blob.size) // same size as the blobs read from the real pedal
        assertEquals("BMAN", String(c.blob, 0, 4, Charsets.ISO_8859_1))
        assertEquals(1, b.getInt(4))
        assertEquals(7980, b.getInt(8))
        assertEquals(496, b.getInt(12))
        assertEquals(1871, b.getInt(16))
        assertEquals(413, b.getInt(20))
        assertEquals(48000.0, b.getDouble(36), 0.0)
        assertEquals(-17.20663601376604, b.getDouble(44), 0.0) // loudness of the light model, as the pedal stores it
        assertEquals(NamConverter.crc(c.blob), b.getInt(24))
        val w = lite.getJSONArray("weights")
        for (i in listOf(0, 1, 500, 1870)) assertEquals(w.getDouble(i).toFloat(), b.getFloat(496 + 4 * i), 0f)
        assertEquals("BetterCallSaul", c.name)
    }

    @Test fun headerMatchesTheRealPedalBlob() {
        // Bytes 80.. of the BetterCallSaul blob exported from the pedal: channels, dilations, kernels, LeakyReLU 0.01.
        val c = NamConverter.convert(slimmable().toString()).blob
        assertEquals("0300990101000100", c.copyOfRange(80, 88).joinToString("") { "%02x".format(it) })
        assertEquals("00070001", c.copyOfRange(32, 36).joinToString("") { "%02x".format(it) })
        val dil = ByteBuffer.wrap(c, 148, 92).order(ByteOrder.LITTLE_ENDIAN).let { bb -> List(23) { bb.int } }
        assertEquals(NamConverter.LITE_DILATIONS, dil)
        assertEquals("04010ad7233c", c.copyOfRange(286, 292).joinToString("") { "%02x".format(it) })
    }

    @Test fun goldenBlobMatchesTheReferenceEncoder() {
        // Reference made with the encoder validated byte-for-byte against the pedal (BetterCallSaul, BlackTea).
        val m = wavenet(loudness = -17.25).put("weights", JSONArray((0 until 1871).map { Math.sin(it.toDouble()) * 0.5 }))
        val blob = NamConverter.convert(m.toString()).blob
        assertEquals(0xde2945bd.toInt(), ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN).getInt(24))
        assertEquals(0xb0198be7L, java.util.zip.CRC32().apply { update(blob) }.value)
    }

    @Test fun crcLeavesItsOwnFieldOut() {
        val blob = NamConverter.convert(slimmable().toString()).blob
        val before = NamConverter.crc(blob)
        blob[25] = (blob[25] + 1).toByte()
        assertEquals(before, NamConverter.crc(blob))
        blob[600] = (blob[600] + 1).toByte()
        assertTrue(before != NamConverter.crc(blob))
    }

    @Test fun plainWaveNetFileIsAcceptedToo() {
        val c = NamConverter.convert(wavenet().toString())
        assertEquals(7980, c.blob.size)
        assertEquals("", c.name)
    }

    @Test fun picksTheSmallestSubmodelWhateverTheOrder() {
        val lite = wavenet(seed = 9)
        val c = NamConverter.convert(slimmable(lite = lite).toString())
        assertEquals(lite.getJSONArray("weights").getDouble(3).toFloat(),
            ByteBuffer.wrap(c.blob).order(ByteOrder.LITTLE_ENDIAN).getFloat(496 + 12), 0f)
    }

    @Test fun refusesModelsThePedalCannotRun() {
        fun refuse(j: JSONObject) = assertThrows(NamConverter.NamException::class.java) { NamConverter.convert(j.toString()) }
        refuse(wavenet(weights = 12146)) // full size
        refuse(wavenet(channels = 16))
        refuse(wavenet(dilations = List(23) { 1 }))
        refuse(JSONObject().put("architecture", "LSTM").put("config", JSONObject()).put("weights", JSONArray(List(1871) { 0.0 })))
        refuse(wavenet().put("weights", JSONArray(List(1871) { "x" })))
        refuse(wavenet().put("sample_rate", 1))
        assertThrows(NamConverter.NamException::class.java) { NamConverter.convert("não é json") }
        assertThrows(NamConverter.NamException::class.java) { NamConverter.convert("{}") }
    }

    @Test fun detectsJsonVersusNativeBlob() {
        assertTrue(NamConverter.looksLikeNam("  \n{\"a\":1}".toByteArray()))
        assertFalse(NamConverter.looksLikeNam("BMAN".toByteArray()))
        assertFalse(NamConverter.looksLikeNam(ByteArray(0)))
    }

    @Test fun importFromPhoneSendsTheConvertedBlob() {
        val nam = slimmable().toString().toByteArray()
        val frames = namImportFrames(3, "qualquer.nam", nam)
        val msg = Reassembler().let { rs -> frames.mapNotNull { rs.feed(it) }.single() }
        assertEquals(Commands.NAM_TOTAL, msg.cmd)
        val e = ModelExchange.parse(msg.data, isNam = true)!!
        assertEquals(3, e.slot)
        assertEquals("BetterCallSaul", e.name)
        assertArrayEquals(NamConverter.convert(String(nam)).blob, e.file)
    }

    @Test fun fileNameIsUsedWhenTheModelHasNoName() {
        val frames = namImportFrames(0, "Meu Amp.nam", wavenet().toString().toByteArray())
        val msg = Reassembler().let { rs -> frames.mapNotNull { rs.feed(it) }.single() }
        assertEquals("Meu Amp", ModelExchange.parse(msg.data, true)!!.name)
    }

    @Test fun nativeBlobStillGoesAsIs() {
        val blob = NamConverter.convert(wavenet().toString()).blob
        val msg = Reassembler().let { rs -> namImportFrames(1, "x.bman", blob).mapNotNull { rs.feed(it) }.single() }
        assertArrayEquals(blob, ModelExchange.parse(msg.data, true)!!.file)
    }

    @Test fun fuzzOnlyThrowsNamException() {
        val rnd = Random(7)
        val base = slimmable().toString()
        repeat(300) {
            val chars = base.toCharArray()
            repeat(rnd.nextInt(5) + 1) { chars[rnd.nextInt(chars.size)] = "{}[],:\"0x-".random(kotlin.random.Random(rnd.nextLong())) }
            val r = runCatching { NamConverter.convert(String(chars)) }
            r.exceptionOrNull()?.let { assertTrue("${it::class}", it is NamConverter.NamException) }
        }
    }
}
