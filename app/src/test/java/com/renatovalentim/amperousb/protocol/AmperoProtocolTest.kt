package com.renatovalentim.amperousb.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlin.random.Random

/** Tests against frames captured from a real Ampero II (MP-350) and its official editor. */
class AmperoProtocolTest {

    private val vectors: Map<String, List<ByteArray>> by lazy {
        val text = javaClass.classLoader!!.getResource("frames.txt")!!.readText()
        text.lines().filter { it.contains('|') }.groupBy({ it.substringBefore('|') }) { line ->
            line.substringAfter('|').trim().split(' ').map { it.toInt(16).toByte() }.toByteArray()
        }
    }

    private fun decode(name: String): AmperoMessage {
        val rs = Reassembler()
        return vectors.getValue(name).mapNotNull { rs.feed(it) }.single()
    }

    @Test fun selectPatchMatchesOfficialEditorByteForByte() {
        assertArrayEquals(vectors.getValue("editor_select_149").single(), Commands.selectPatch(149).single())
    }

    @Test fun setParamMatchesOfficialEditorByteForByte() {
        assertArrayEquals(vectors.getValue("editor_set_param_0_0_43").single(), Commands.setParam(0, 0, 43f).single())
    }

    @Test fun decodesPresetListFromPedal() {
        val msg = decode("preset_list")
        assertEquals(Commands.PRESET_LIST, msg.cmd)
        val names = Commands.parsePresetList(msg.data)
        assertEquals(300, names.size)
        assertEquals("Ampero II", names[0])
        assertEquals("RUBY CRUNCH WP", names[149])
        assertEquals("JP MARK 2C+", names[150])
        assertEquals("Bogner Shiva Dri", names[151])
    }

    @Test fun decodesPresetDumpFromPedal() {
        val msg = decode("preset_152_dump")
        assertEquals(Commands.PRESET_DATA, msg.cmd)
        assertEquals(152, msg.u32(0))
        assertEquals("Empty", Commands.presetDumpName(msg.data))
    }

    @Test fun roundTripThroughOwnBuilderWithFragmentation() {
        val data = Random(7).nextBytes(1000)
        val frames = AmperoProtocol.buildFrames(0x01020304, data, chunkSize = 40)
        val rs = Reassembler()
        val msg = frames.mapNotNull { rs.feed(it) }.single()
        assertEquals(0x01020304, msg.cmd)
        assertArrayEquals(data, msg.data)
    }

    @Test fun lzoStoreRoundTrip() {
        for (n in listOf(1, 3, 4, 17, 238, 239, 240, 273, 274, 528, 529, 5000)) {
            val d = Random(n).nextBytes(n)
            assertArrayEquals(d, Lzo.decompress(Lzo.store(d)))
        }
    }

    @Test fun midiStreamParserHandlesSplitChunksAndCc() {
        val sysex = mutableListOf<ByteArray>()
        val short = mutableListOf<ByteArray>()
        val p = MidiStreamParser({ sysex += it }, { short += it })
        val frame = Commands.selectPatch(150).single()
        val stream = byteArrayOf(0xB0.toByte(), 26, 127, 0xF8.toByte()) + frame + byteArrayOf(0xC0.toByte(), 5)
        stream.toList().chunked(5).forEach { p.feed(it.toByteArray()) }
        assertArrayEquals(frame, sysex.single())
        assertEquals(2, short.size)
        assertNotNull(AmperoProtocol.parseFrame(sysex.single()))
    }
}
