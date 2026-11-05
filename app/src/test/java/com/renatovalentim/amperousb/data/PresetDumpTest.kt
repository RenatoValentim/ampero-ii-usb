package com.renatovalentim.amperousb.data

import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.PresetDump
import com.renatovalentim.amperousb.protocol.Reassembler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Uses a real preset dump captured from the pedal ("JP MARK 2C+", index 150). */
class PresetDumpTest {

    private fun dump150(): PresetDump {
        val text = javaClass.classLoader!!.getResource("frames.txt")!!.readText()
        val frames = text.lines().filter { it.startsWith("preset_150_dump|") }.map { l ->
            l.substringAfter('|').trim().split(' ').map { it.toInt(16).toByte() }.toByteArray()
        }
        val rs = Reassembler()
        val msg = frames.mapNotNull { rs.feed(it) }.single()
        assertEquals(Commands.PRESET_DATA, msg.cmd)
        return PresetDump.parseOrNull(msg.data)!!
    }

    @Test fun parsesHeaderSlotsParamsAndStates() {
        val p = dump150()
        assertEquals(150, p.index)
        assertEquals("JP MARK 2C+", p.name)
        assertEquals(0x0700008b, p.slotCode(1)) // Petrus Lead HQ (amp in block 2)
        assertTrue(p.isEmpty(0))
        assertEquals(60f, p.param(0, 1, 0), 0.001f) // Gain
        assertEquals(45f, p.param(0, 1, 3), 0.001f) // Bass
        assertTrue(p.isOn(0, 1))
        assertFalse(p.isOn(0, 0))
        assertEquals("Scene 1", p.sceneNames()[0])
    }

    @Test fun catalogKnowsTheAmp() {
        val catalog = AlgCatalog.parse(File("src/main/assets/alg.json").readText())
        val amp = catalog[0x0700008b]!!
        assertEquals("Petrus Lead HQ", amp.name)
        assertEquals("AMP", amp.module) // the HQ amps are AMP models also offered under PRE AMP
        assertEquals("Gain", amp.widgets.first { it.id == 0 }.name)
        assertEquals("IR", catalog.moduleOf(0x0a10000b))
    }

    @Test fun setParamUpdatesTheRightOffset() {
        val p = dump150()
        p.setParam(0, 1, 0, 25f)
        assertEquals(25f, p.param(0, 1, 0), 0.001f)
    }

    @Test fun sceneEditCopiesSceneOneThenStopsFollowing() {
        val p = dump150()
        assertFalse(p.sceneUsed(2))
        p.setParam(0, 1, 3, 45f)
        p.setParam(2, 1, 0, 70f) // first edit of scene 3
        assertTrue(p.sceneUsed(2))
        assertEquals(70f, p.param(2, 1, 0), 0.001f)
        assertEquals(60f, p.param(0, 1, 0), 0.001f) // scene 1 untouched
        assertEquals(45f, p.param(2, 1, 3), 0.001f) // copied from scene 1
        p.setParam(0, 1, 3, 50f)
        assertEquals(50f, p.param(2, 1, 3), 0.001f) // still follows scene 1 for this knob
        p.setParam(0, 1, 0, 65f)
        assertEquals(70f, p.param(2, 1, 0), 0.001f) // own value kept
    }

    @Test fun sectionsSitAtTheEditorOffsets() {
        val p = dump150()
        val raw = p.bytes()
        assertEquals(6410, raw.size)
        assertEquals("JP MARK 2C+", String(raw, 34, 11, Charsets.ISO_8859_1))
        val order = p.order()
        assertEquals(12, order.toSet().size) // a permutation of the 12 slots
        assertEquals(0x0700008b, p.slotCode(1))
        assertEquals(4, p.module(1)) // stored as AMP family
        assertEquals(4, com.renatovalentim.amperousb.protocol.Modules.byteFor("PRE AMP", 0x0700008b))
        assertEquals(7, p.module(2)) // IR
    }
}
