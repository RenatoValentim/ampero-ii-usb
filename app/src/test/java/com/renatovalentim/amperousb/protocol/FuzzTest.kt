package com.renatovalentim.amperousb.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Random

/** Randomised tests: the parsers face bytes from a USB cable, so none of them may throw or loop. */
class FuzzTest {
    @Test fun roundTripsRandomPayloadsOfManySizesAndChunkSizes() {
        val rnd = Random(2026)
        repeat(300) {
            val size = rnd.nextInt(3000)
            val chunk = 8 + rnd.nextInt(120)
            val cmd = rnd.nextInt()
            val data = ByteArray(size).also(rnd::nextBytes)
            val frames = AmperoProtocol.buildFrames(cmd, data, chunkSize = chunk)
            val rs = Reassembler()
            val out = frames.mapNotNull { rs.feed(it) }
            assertEquals("size=$size chunk=$chunk", 1, out.size)
            assertEquals(cmd, out[0].cmd)
            assertArrayEquals(data, out[0].data)
        }
    }

    @Test fun reassemblerIgnoresGarbageFramesAndKeepsWorking() {
        val rnd = Random(7)
        val rs = Reassembler()
        repeat(2000) {
            val junk = ByteArray(rnd.nextInt(80)).also(rnd::nextBytes)
            rs.feed(junk)
            rs.feed(byteArrayOf(0xF0.toByte(), 0x21, 0x25, 0x4D, 0x50) + junk + byteArrayOf(0xF7.toByte()))
        }
        val data = ByteArray(300) { it.toByte() }
        val msg = AmperoProtocol.buildFrames(0x01090001, data).mapNotNull { rs.feed(it) }.single()
        assertArrayEquals(data, msg.data)
    }

    @Test fun lostFragmentsNeverProduceAMessage() {
        val data = ByteArray(1000) { (it * 7).toByte() }
        val frames = AmperoProtocol.buildFrames(0x01000000, data, chunkSize = 50)
        val rs = Reassembler()
        val got = frames.filterIndexed { i, _ -> i != 3 }.mapNotNull { rs.feed(it) }
        assertEquals(0, got.size)
    }

    @Test fun lzoDecompressNeverThrowsAnythingButLzoException() {
        val rnd = Random(99)
        repeat(3000) {
            val junk = ByteArray(rnd.nextInt(200)).also(rnd::nextBytes)
            try { Lzo.decompress(junk, maxOut = 1 shl 16) } catch (_: Lzo.LzoException) { }
        }
    }

    @Test fun lzoStoreRoundTripsRandomData() {
        val rnd = Random(5)
        repeat(200) {
            val d = ByteArray(1 + rnd.nextInt(5000)).also(rnd::nextBytes)
            assertArrayEquals(d, Lzo.decompress(Lzo.store(d)))
        }
    }

    @Test fun presetParserRejectsShortOrWrongBuffers() {
        val rnd = Random(3)
        assertNull(PresetDump.parseOrNull(ByteArray(0)))
        repeat(200) { assertNull(PresetDump.parseOrNull(ByteArray(rnd.nextInt(6409)).also(rnd::nextBytes))) }
    }

    @Test fun globalReadsAndPresetListParsersTolerateAnyLength() {
        val rnd = Random(11)
        repeat(300) {
            val d = ByteArray(rnd.nextInt(2000)).also(rnd::nextBytes)
            Commands.parsePresetList(d); Commands.parseToneNames(d); Commands.parseIrNames(d)
        }
    }
}
