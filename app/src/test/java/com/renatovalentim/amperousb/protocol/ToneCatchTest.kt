package com.renatovalentim.amperousb.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random

class ToneCatchTest {
    /** A signed Sound Clone file with the given extend size, like the ones the editor exports. */
    private fun tone(extend: Int = ToneCatch.EXTEND_HIGH, magic: Int = ToneCatch.MAGIC_TONE, h2Size: Int = 100, seed: Long = 1): ByteArray {
        val size = ToneCatch.HEADER_BYTES + ToneCatch.DATA_BYTES + extend
        val f = ByteArray(size).also { Random(seed).nextBytes(it) }
        val b = ByteBuffer.wrap(f).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(0, magic); b.putInt(4, size); b.putInt(20, extend)
        b.putInt(132, h2Size)
        b.putShort(8, ToneCatch.crc16(f, 12, size).toShort())
        return f
    }

    @Test fun crcMatchesTheModbusCheckValue() {
        // CRC-16/MODBUS("123456789") = 0x4B37; the editor returns it with the two bytes swapped.
        assertEquals(0x374B, ToneCatch.crc16("123456789".toByteArray()))
        assertEquals(0xFFFF, ToneCatch.crc16(ByteArray(0)))
    }

    @Test fun fileSizeConstantsMatchTheEditorFiles() {
        assertEquals(112, ToneCatch.DATA_BYTES)
        assertEquals(8704, ToneCatch.EXTEND_HIGH)
        assertEquals(8840, ToneCatch.FILE_BYTES)
        assertEquals(8840, tone().size)
    }

    @Test fun acceptsAFullSizeFileUnchanged() {
        val f = tone()
        assertArrayEquals(f, ToneCatch.normalize(f))
    }

    @Test fun acceptsTheNamConverterMagicToo() {
        ToneCatch.normalize(tone(magic = ToneCatch.MAGIC_CLO))
    }

    @Test fun padsSmallerPlatformFilesAndSignsThemAgain() {
        val small = tone(extend = (128 + 512) * 4, h2Size = 4000)
        val out = ToneCatch.normalize(small)
        val b = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(ToneCatch.FILE_BYTES, out.size)
        assertEquals(ToneCatch.FILE_BYTES, b.getInt(4))
        assertEquals(ToneCatch.EXTEND_HIGH, b.getInt(20))
        assertEquals("h2 size is capped at 2048", 2048, b.getInt(132))
        assertEquals(ToneCatch.crc16(out, 12, out.size), b.getShort(8).toInt() and 0xFFFF)
        // the original extend bytes are kept, the added ones are zero
        assertArrayEquals(small.copyOfRange(ToneCatch.HEADER_BYTES + 112 + 8, small.size).copyOf(100),
            out.copyOfRange(ToneCatch.HEADER_BYTES + 112 + 8, ToneCatch.HEADER_BYTES + 112 + 8 + 100))
        assertTrue(out.drop(small.size).all { it == 0.toByte() })
    }

    @Test fun rejectsInvalidFiles() {
        assertThrows(ToneCatch.ToneException::class.java) { ToneCatch.normalize(ByteArray(0)) }
        assertThrows(ToneCatch.ToneException::class.java) { ToneCatch.normalize(ByteArray(8840)) }
        assertThrows(ToneCatch.ToneException::class.java) { ToneCatch.normalize(tone(magic = 0x12345678)) }
        assertThrows("truncated", ToneCatch.ToneException::class.java) { ToneCatch.normalize(tone().copyOf(5000)) }
        val bad = tone().also { it[500] = (it[500] + 1).toByte() }
        assertThrows("crc", ToneCatch.ToneException::class.java) { ToneCatch.normalize(bad) }
        assertThrows("too big", ToneCatch.ToneException::class.java) { ToneCatch.normalize(tone(extend = ToneCatch.EXTEND_HIGH + 4)) }
    }

    @Test fun importBodyHasTheEditorLayout() {
        val f = tone()
        val body = ToneCatch.importBody(5, "Meu Clone.clo", f)
        assertEquals(4 + 4 + 20 + 4 + 8840, body.size)
        val b = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0, b.getShort(2).toInt())
        assertEquals(ToneCatch.sum16(body, 4, body.size), b.getShort(0).toInt() and 0xFFFF)
        assertEquals(5, b.getInt(4))
        assertEquals("Meu Clone.clo", String(body, 8, 13))
        assertEquals(1, b.getInt(8 + 20))
        assertArrayEquals(f, body.copyOfRange(8 + 20 + 4, body.size))
    }

    @Test fun namesAreLimitedAndCleaned() {
        assertEquals("Fender Deluxe", ToneCatch.cleanName("Fender Deluxe.clo"))
        assertEquals(16, ToneCatch.cleanName("1234567890123456789012.clo").length)
        assertEquals("Ao", ToneCatch.cleanName("Ação\u0001.clo"))
    }

    @Test fun slotsOutsideTheThirtySlotsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { ToneCatch.importBody(-1, "a", tone()) }
        assertThrows(IllegalArgumentException::class.java) { ToneCatch.importBody(30, "a", tone()) }
        ToneCatch.importBody(0, "a", tone()); ToneCatch.importBody(29, "a", tone())
    }

    @Test fun importFrameSurvivesTransport() {
        val f = tone()
        val frames = Commands.importTone(2, "X.clo", f)
        val rs = Reassembler()
        val msg = frames.mapNotNull { rs.feed(it) }.single()
        assertEquals(Commands.TONE_TOTAL, msg.cmd)
        assertArrayEquals(ToneCatch.importBody(2, "X.clo", f), msg.data)
    }

    @Test fun randomOrCorruptedFilesNeverCrash() {
        val rnd = Random(77)
        val good = tone()
        repeat(500) {
            val f = if (it % 2 == 0) ByteArray(rnd.nextInt(9000)).also(rnd::nextBytes)
            else good.copyOf().also { b -> repeat(1 + rnd.nextInt(6)) { b[rnd.nextInt(b.size)] = rnd.nextInt().toByte() } }
            try { ToneCatch.normalize(f) } catch (_: ToneCatch.ToneException) { }
        }
    }
}
