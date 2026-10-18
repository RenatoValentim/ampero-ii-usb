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
        assertEquals("PRE AMP", amp.module)
        assertEquals("Gain", amp.widgets.first { it.id == 0 }.name)
        assertEquals("IR", catalog.moduleOf(0x0a10000b))
    }

    @Test fun setParamUpdatesTheRightOffset() {
        val p = dump150()
        p.setParam(0, 1, 0, 25f)
        assertEquals(25f, p.param(0, 1, 0), 0.001f)
        assertEquals(60f, p.param(1, 1, 0), 0.001f) // other scene untouched
    }
}
