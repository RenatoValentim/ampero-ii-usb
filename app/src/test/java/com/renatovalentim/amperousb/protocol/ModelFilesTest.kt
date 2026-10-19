package com.renatovalentim.amperousb.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random

class ModelFilesTest {
    /** A native NAM blob like the pedal's: "BMAN", version 1, then weights. Real ones are 7980 bytes. */
    private fun bman(size: Int = 7980, seed: Long = 3): ByteArray =
        ByteArray(size).also { Random(seed).nextBytes(it); "BMAN".toByteArray().copyInto(it); it[4] = 1; it[5] = 0; it[6] = 0; it[7] = 0 }

    /** Reply of an export request, as seen on the real pedal: sum16, 0, slot, name[20], 1, file. */
    private fun reply(slot: Int, name: String, file: ByteArray): ByteArray = ToneCatch.envelope(slot, name, file)

    @Test fun namValidationAcceptsRealSizeAndRejectsTheRest() {
        assertEquals(7980, NamModel.validate(bman()).size)
        assertThrows(ToneCatch.ToneException::class.java) { NamModel.validate(ByteArray(10)) }
        assertThrows(ToneCatch.ToneException::class.java) { NamModel.validate(bman(NamModel.MAX_BYTES + 1)) }
        val wrong = bman().also { it[0] = 'X'.code.toByte() }
        assertThrows(ToneCatch.ToneException::class.java) { NamModel.validate(wrong) }
        // a Sound Clone file is not a NAM
        assertThrows(ToneCatch.ToneException::class.java) { NamModel.validate(ByteArray(8840).also { "HTSI".toByteArray().copyInto(it) }) }
    }

    @Test fun namImportBodyUsesTheCloneEnvelope() {
        val f = bman()
        val body = NamModel.importBody(4, "ZZNAM", f)
        assertEquals(32 + f.size, body.size)
        val b = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(ToneCatch.sum16(body.copyOfRange(4, body.size)), b.getShort(0).toInt() and 0xFFFF)
        assertEquals(0, b.getShort(2).toInt())
        assertEquals(4, b.getInt(4))
        assertEquals("ZZNAM", Commands.cString(body, 8, 20))
        assertEquals(1, b.getInt(28))
        assertArrayEquals(f, body.copyOfRange(32, body.size))
    }

    @Test fun envelopeRefactorKeepsTheCloneImportBodyIdentical() {
        val clo = ByteArray(ToneCatch.FILE_BYTES).also { Random(5).nextBytes(it) }
        val b = ByteBuffer.wrap(clo).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(0, ToneCatch.MAGIC_TONE); b.putInt(4, ToneCatch.FILE_BYTES); b.putInt(20, ToneCatch.EXTEND_HIGH)
        b.putShort(8, ToneCatch.crc16(clo, 12, ToneCatch.FILE_BYTES).toShort())
        assertArrayEquals(ToneCatch.envelope(2, "A", ToneCatch.normalize(clo)), ToneCatch.importBody(2, "A", clo))
    }

    @Test fun namSlotsAreBounded() {
        assertThrows(IllegalArgumentException::class.java) { NamModel.importBody(30, "x", bman()) }
        assertThrows(IllegalArgumentException::class.java) { NamModel.importBody(-1, "x", bman()) }
    }

    @Test fun namImportFrameSurvivesTransport() {
        val f = bman()
        val frames = Commands.importNam(3, "ZZNAM", f)
        val msg = Reassembler().let { rs -> frames.mapNotNull { rs.feed(it) }.single() }
        assertEquals(Commands.NAM_TOTAL, msg.cmd)
        assertArrayEquals(NamModel.importBody(3, "ZZNAM", f), msg.data)
    }

    @Test fun exportRequestsCarryTheSlot() {
        fun decode(f: List<ByteArray>) = Reassembler().let { rs -> f.mapNotNull { rs.feed(it) }.single() }
        val n = decode(Commands.requestNamExport(7))
        assertEquals(Commands.NAM_TOTAL, n.cmd); assertEquals(7, n.u32(0))
        val c = decode(Commands.requestToneExport(2))
        assertEquals(Commands.TONE_TOTAL, c.cmd); assertEquals(2, c.u32(0))
    }

    @Test fun parsesAnExportedNam() {
        val f = bman()
        val e = ModelExchange.parse(reply(0, "BetterCallSaul", f), isNam = true)
        assertNotNull(e)
        assertEquals(0, e!!.slot)
        assertEquals("BetterCallSaul", e.name)
        assertTrue(e.isNam)
        assertArrayEquals(f, e.file)
        assertEquals("BetterCallSaul.bman", e.fileName)
    }

    @Test fun parsesAnExportedClone() {
        val clo = ByteArray(ToneCatch.FILE_BYTES).also { "HTSI".toByteArray().copyInto(it) }
        val e = ModelExchange.parse(reply(0, "DREAM CLEAN", clo), isNam = false)
        assertNotNull(e)
        assertEquals("DREAM CLEAN.clo", e!!.fileName)
        val v = ByteArray(ToneCatch.FILE_BYTES).also { "VTSI".toByteArray().copyInto(it) }
        assertNotNull(ModelExchange.parse(reply(1, "DreamNAM", v), isNam = false))
    }

    @Test fun rejectsCorruptedOrMismatchedExports() {
        val good = reply(0, "X", bman())
        assertNotNull(ModelExchange.parse(good, true))
        assertNull("a Sound Clone reply is not a NAM", ModelExchange.parse(good, false))
        val bad = good.copyOf().also { it[100] = (it[100] + 1).toByte() }
        assertNull("sum16 mismatch", ModelExchange.parse(bad, true))
        assertNull(ModelExchange.parse(ByteArray(0), true))
        assertNull(ModelExchange.parse(ByteArray(32), true))
        val slotOut = good.copyOf().also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(4, 99) }
        assertNull(ModelExchange.parse(slotOut, true))
    }

    @Test fun exportFileNamesAreSafe() {
        val e = ModelExport(0, "A/B:C*?", bman(), true)
        assertEquals("A_B_C__.bman", e.fileName)
        assertEquals("NAM 3.bman", ModelExport(2, "", bman(), true).fileName)
        assertEquals("Clone 1.clo", ModelExport(0, "  ", bman(), false).fileName)
    }

    @Test fun exportThenImportRoundTripsTheBlob() {
        val f = bman(7980, 11)
        val e = ModelExchange.parse(reply(0, "Saul", f), true)!!
        val again = NamModel.importBody(5, e.name, e.file)
        val back = ModelExchange.parse(again, true)!!
        assertEquals(5, back.slot)
        assertArrayEquals(f, back.file)
    }

    @Test fun fuzzNeverThrows() {
        val rnd = Random(42)
        repeat(2000) {
            val d = ByteArray(rnd.nextInt(9000)).also { rnd.nextBytes(it) }
            ModelExchange.parse(d, rnd.nextBoolean())
            runCatching { NamModel.validate(d) }.exceptionOrNull()?.let { assertTrue(it is ToneCatch.ToneException) }
        }
        assertFalse(false)
    }
}
