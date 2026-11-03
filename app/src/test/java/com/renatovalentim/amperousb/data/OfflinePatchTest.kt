package com.renatovalentim.amperousb.data

import com.renatovalentim.amperousb.protocol.PresetDump
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The patch used when no pedal is connected is a real empty patch read from the pedal. */
class OfflinePatchTest {
    private fun load(): PresetDump {
        val f = listOf(File("src/main/assets/empty_patch.bin"), File("app/src/main/assets/empty_patch.bin")).first { it.isFile }
        val p = PresetDump.parseOrNull(f.readBytes())
        assertNotNull(p)
        return p!!
    }

    @Test fun isAnEmptyEditablePatch() {
        val p = load()
        assertEquals(PresetDump.SIZE, p.bytes().size)
        assertEquals(0, p.index)
        assertEquals("Empty", p.name)
        for (slot in 0 until PresetDump.SLOTS) assertTrue("slot $slot", p.isEmpty(slot))
        for (sc in 0 until PresetDump.SCENES) { assertEquals(100, p.volume(sc)); assertEquals(120, p.bpm(sc)) }
        for (i in 0 until 10) { assertTrue(!p.routing.splitParam(i).isNaN()); assertTrue(!p.routing.mixParam(i).isNaN()) }
    }

    @Test fun editsWorkOnTheOfflinePatch() {
        val p = load()
        p.setVolume(0, 80); p.setBpm(0, 90); p.setSceneName(1, "Solo")
        assertEquals(80, p.volume(0)); assertEquals(90, p.bpm(0)); assertEquals("Solo", p.sceneName(1))
    }
}
