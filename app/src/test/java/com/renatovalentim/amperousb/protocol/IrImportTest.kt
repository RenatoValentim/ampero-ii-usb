package com.renatovalentim.amperousb.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class IrImportTest {

    /** Builds a PCM WAV. [samples] are 24-bit values (per frame, per channel interleaved). */
    private fun wav(
        samples: IntArray, channels: Int = 1, rate: Int = 44100, bits: Int = 24, format: Int = 1,
        extraChunkBeforeData: ByteArray? = null,
    ): ByteArray {
        val bytesPer = bits / 8
        val data = ByteBuffer.allocate(samples.size * bytesPer).order(ByteOrder.LITTLE_ENDIAN)
        for (v in samples) for (b in 0 until bytesPer) data.put(((v shr (8 * b)) and 0xFF).toByte())
        val fmt = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(format.toShort()).putShort(channels.toShort()).putInt(rate)
            .putInt(rate * channels * bytesPer).putShort((channels * bytesPer).toShort()).putShort(bits.toShort()).array()
        val extra = extraChunkBeforeData ?: ByteArray(0)
        val total = 4 + 8 + 16 + extra.size + 8 + data.capacity()
        val bb = ByteBuffer.allocate(8 + total).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()).putInt(total).put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray()).putInt(16).put(fmt)
        bb.put(extra)
        bb.put("data".toByteArray()).putInt(data.capacity()).put(data.array())
        return bb.array()
    }

    private fun chunk(id: String, payload: ByteArray): ByteArray {
        val pad = if (payload.size % 2 == 1) 1 else 0
        return ByteBuffer.allocate(8 + payload.size + pad).order(ByteOrder.LITTLE_ENDIAN)
            .put(id.toByteArray()).putInt(payload.size).put(payload).array()
    }

    @Test fun signExtendsTwentyFourBitSamples() {
        val data = IrImport.toIrData(IrImport.parseWav(wav(intArrayOf(0x7FFFFF, -1, 0x800000, 1))))
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x7FFFFF, bb.getInt(0))
        assertEquals(-1, bb.getInt(4))
        assertEquals(-0x800000, bb.getInt(8))
        assertEquals(1, bb.getInt(12))
    }

    @Test fun padsShortFilesWithZerosToExactBlockSize() {
        val data = IrImport.toIrData(IrImport.parseWav(wav(IntArray(100) { 5 })))
        assertEquals(IrImport.DATA_BYTES, data.size)
        assertEquals(5, ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).getInt(99 * 4))
        assertTrue(data.drop(100 * 4).all { it == 0.toByte() })
    }

    @Test fun truncatesLongFilesToTwoThousandFortyEightSamples() {
        val data = IrImport.toIrData(IrImport.parseWav(wav(IntArray(5000) { it })))
        assertEquals(IrImport.DATA_BYTES, data.size)
        assertEquals(2047, ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).getInt(2047 * 4))
    }

    @Test fun usesTheFirstChannelOfStereoFiles() {
        val interleaved = IntArray(20) { if (it % 2 == 0) 100 + it / 2 else 9999 }
        val data = IrImport.toIrData(IrImport.parseWav(wav(interleaved, channels = 2)))
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until 10) assertEquals(100 + i, bb.getInt(i * 4))
        assertEquals(0, bb.getInt(10 * 4))
    }

    @Test fun skipsUnknownChunksIncludingOddSizedOnes() {
        val extra = chunk("LIST", ByteArray(7) { 1 }) + chunk("junk", ByteArray(4))
        val parsed = IrImport.parseWav(wav(intArrayOf(1, 2, 3), extraChunkBeforeData = extra))
        assertEquals(3, parsed.frames)
    }

    @Test fun rejectsFilesThatAreNotUsableWavs() {
        assertThrows(IrImport.WavException::class.java) { IrImport.parseWav(ByteArray(10)) }
        assertThrows(IrImport.WavException::class.java) { IrImport.parseWav(ByteArray(100)) }
        assertThrows(IrImport.WavException::class.java) { IrImport.parseWav(wav(IntArray(10), bits = 16)) }
        assertThrows(IrImport.WavException::class.java) { IrImport.parseWav(wav(IntArray(10), format = 3)) }
        assertThrows(IrImport.WavException::class.java) { IrImport.parseWav(wav(IntArray(0))) }
        val riffAsMp3 = wav(IntArray(10)).also { it[8] = 'X'.code.toByte() }
        assertThrows(IrImport.WavException::class.java) { IrImport.parseWav(riffAsMp3) }
    }

    @Test fun survivesTruncatedAndCorruptedFilesWithoutCrashing() {
        val good = wav(IntArray(300) { it })
        val rnd = java.util.Random(42)
        repeat(300) {
            val cut = good.copyOf(rnd.nextInt(good.size))
            try { IrImport.parseWav(cut).let { IrImport.toIrData(it) } } catch (_: IrImport.WavException) { }
            val flipped = good.copyOf().also { b -> repeat(4) { b[rnd.nextInt(b.size)] = rnd.nextInt().toByte() } }
            try { IrImport.parseWav(flipped).let { IrImport.toIrData(it) } } catch (_: IrImport.WavException) { }
        }
    }

    @Test fun cleansNames() {
        assertEquals("Cab Marshall", IrImport.cleanName("Cab Marshall.wav"))
        assertEquals("1234567890123456", IrImport.cleanName("12345678901234567890.wav"))
        assertEquals("a.b", IrImport.cleanName("a.b.wav"))
        assertEquals("semextensao", IrImport.cleanName("semextensao"))
        assertEquals("Ao", IrImport.cleanName("A\u00e7\u00e3o\u0001.wav"))
        assertEquals("", IrImport.cleanName(".wav"))
    }

    @Test fun bodyHasTheEditorLayoutAndChecksum() {
        val body = IrImport.body(userSlot = 4, fileName = "Cab X.wav", wavFile = wav(IntArray(50) { it * 3 }))
        assertEquals(4 + 32 + 8192 + 2, body.size)
        val bb = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(34, bb.getInt(0)) // slot + 30
        assertEquals("Cab X", String(body, 4, 5))
        assertEquals(0, body[4 + 5].toInt())
        val sum = body.sliceArray(4 until 4 + 32 + 8192).sumOf { it.toInt() and 0xFF } + 34
        assertEquals(sum and 0xFFFF, bb.getShort(body.size - 2).toInt() and 0xFFFF)
    }

    @Test fun slotsOutsideTheUserRangeAreRejected() {
        val w = wav(IntArray(10))
        assertThrows(IllegalArgumentException::class.java) { IrImport.body(-1, "a.wav", w) }
        assertThrows(IllegalArgumentException::class.java) { IrImport.body(50, "a.wav", w) }
        IrImport.body(0, "a.wav", w); IrImport.body(49, "a.wav", w)
    }

    @Test fun importFrameSurvivesTransportAndFragmentation() {
        val w = wav(IntArray(2048) { (it * 977) % 0x7FFFFF })
        val frames = Commands.importUserIr(7, "Teste.wav", w)
        assertTrue("a 8 KB message needs many SysEx frames", frames.size > 20)
        val rs = Reassembler()
        val msg = frames.mapNotNull { rs.feed(it) }.single()
        assertEquals(Commands.IR_IMPORT, msg.cmd)
        assertArrayEquals(IrImport.body(7, "Teste.wav", w), msg.data)
    }
}
