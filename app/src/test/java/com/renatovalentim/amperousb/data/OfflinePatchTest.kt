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

    @Test fun editedBlockLosesItsQuickAccessAndExpTargets() {
        // manual V1.2.0: moving, deleting or replacing the target module sets quick access / EXP targets to None
        val p = load()
        p.setQuick(0, 3, 2); p.setQuick(1, 5, 1); p.setQuick(2, 13, 0) // A4, A6 and Patch Tempo
        p.setExpTarget(0, 0, 3, 4); p.setExpTarget(2, 1, 3, 0); p.setExpTarget(1, 0, 12, -1) // A4 twice, Patch Volume
        p.clearTargetsAt(3)
        assertEquals(-1, p.quickTarget(0)); assertEquals(0, p.quickParam(0))
        assertEquals(5, p.quickTarget(1)); assertEquals(13, p.quickTarget(2)) // others untouched
        assertEquals(-1, p.expTarget(0, 0)); assertEquals(-1, p.expTarget(2, 1))
        assertEquals(12, p.expTarget(1, 0))
    }
}
