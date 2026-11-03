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
        assertEquals("Empty", PresetDump.parseOrNull(msg.data)!!.name)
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

    /** Every builder below must produce exactly the frame the official editor sent (USB capture). */
    @Test fun buildersMatchCapturedEditorFrames() {
        val cases: Map<String, List<ByteArray>> = linkedMapOf(
            "cap_0" to Commands.selectPatch(0x98),
            "cap_2" to Commands.loadPatchData(0x98),
            "cap_4" to Commands.requestScene(),
            "cap_8" to Commands.setAlgorithm(0, 0, 0, true),
            "cap_14" to Commands.setParam(1, 0, 28f),
            "cap_18" to Commands.setSlotStates(0, BooleanArray(12) { it == 0 }),
            "cap_23" to Commands.setPatchBpm(0, 156),
            "cap_25" to Commands.setPatchVolume(0, 83),
            "cap_27" to Commands.setSceneName(0, "VERSO"),
            "cap_30" to Commands.setFootswitches(intArrayOf(12, -1, -1, -1)),
            "cap_33" to Commands.setCtrl(0, BooleanArray(12) { it == 0 }),
            "cap_35" to Commands.setFsMidi(0, 0, MidiMsg(11, 0, 0)),
            "cap_38" to Commands.setQuick(0, 1, 4, 0x07000004, 0, false),
            "cap_41" to Commands.setPatchMidi(0, MidiMsg(7, 0, 0)),
            "cap_44" to Commands.setExpTarget(0, 0, 1, 4, 0x07000004, 0),
            "cap_46" to Commands.setExpRange(0, 0, ExpRange(27f, 100f, 0, false, 600f)),
            "cap_50" to Commands.requestTemplateList(),
            "cap_52" to Commands.applyTemplate(4),
            "cap_54" to Commands.setRouteInputParam(0, 0, 1f),
            "cap_55" to Commands.setRouteInput(0, 1),
            "cap_58" to Commands.setRouteOutput(1, 4),
            "cap_60" to Commands.setRouteOutputParam(1, 0, -39f),
            "cap_62" to Commands.setChainOrder(intArrayOf(1, 2, 3, 0, 4, 5, 6, 7, 8, 9, 10, 11)),
            "cap_85" to Commands.renamePatch(0x98, "CLAUDE TESTE"),
            "cap_87" to Commands.savePatch(0x98, "CLAUDE TESTE"),
            "cap_96" to Commands.copyPatch(0x99, 0x98),
            "cap_101" to Commands.movePatch(0x9a, 0x99),
            "cap_102" to Commands.setStyle(0x9a, "Blues"),
            "cap_104" to Commands.deletePatch(0x9a),
            "cap_110" to Commands.drumPlay(true),
            "cap_112" to Commands.drumStyle(0x47),
            "cap_113" to Commands.drumBpm(0x67),
            "cap_114" to Commands.drumVolume(0x18),
            "cap_115" to Commands.drumSync(true),
            "cap_118" to Commands.requestGlobal(Commands.G_IO),
            "cap_120" to Commands.setGlobal(Commands.G_IO, 5, 1),
            "cap_124" to Commands.requestGlobal(Commands.G_USB),
            "cap_126" to Commands.setGlobal(Commands.G_USB, 4, -22),
            "cap_132" to Commands.setGlobal(Commands.G_DISPLAY, 1, 1),
            "cap_134" to Commands.setGlobal(Commands.G_CONTROL, 6, 1),
            "cap_136" to Commands.setGlobal(Commands.G_DISPLAY, 4, 1),
            "cap_140" to Commands.setGlobal(Commands.G_MIDI, 7, 1),
            "cap_144" to Commands.eqSwitch(true),
            "cap_146" to Commands.eqValue(10, 11f),
            "cap_149" to Commands.eqReset(),
            "cap_151" to Commands.eqOutput(1),
            "cap_161" to Commands.setGlobal(Commands.G_DISPLAY, 10, 0x4d),
        )
        val failures = cases.filter { (name, frames) ->
            val want = vectors.getValue(name)
            want.size != frames.size || want.indices.any { !want[it].contentEquals(frames[it]) }
        }.keys
        assertEquals("frames differing from the editor capture", emptySet<String>(), failures)
    }

    /** Long messages: the editor LZO-compresses them, we send them stored; the decoded message must match. */
    @Test fun longBuildersDecodeLikeCapturedEditorFrames() {
        val cases = mapOf(
            "cap_73" to Commands.copySlotTo(3, 0, true, 0, floatArrayOf(20f, 50f)),
            "cap_81" to Commands.clearSlot(0, 0).drop(Commands.setAlgorithm(0, 0xFF, -1, false).size),
        )
        for ((name, frames) in cases) {
            val want = decode(name)
            val rs = Reassembler()
            val got = frames.mapNotNull { rs.feed(it) }.single()
            assertEquals(name, want.cmd, got.cmd)
            assertArrayEquals(name, want.data, got.data)
        }
    }

    @Test fun factoryResetFrame() {
        val msg = Reassembler().feed(Commands.factoryReset(1).single())!!
        assertEquals(0x05000006, msg.cmd)
        assertEquals(1, msg.u32(0))
    }

    @Test fun unwrittenTextFieldsAreEmptyNotYWithDiaeresis() {
        // regression: empty patches showed "ÿÿÿÿÿÿÿÿÿÿ" as style (0xFF-filled flash read as Latin-1)
        val ff = ByteArray(10) { 0xFF.toByte() }
        assertEquals("", Commands.cString(ff, 0, 10))
        val half = "Rock".toByteArray() + ByteArray(6) { 0xFF.toByte() }
        assertEquals("Rock", Commands.cString(half, 0, 10))
        assertEquals("Metal", Commands.cString("Metal".toByteArray() + ByteArray(5), 0, 10))
    }
}
