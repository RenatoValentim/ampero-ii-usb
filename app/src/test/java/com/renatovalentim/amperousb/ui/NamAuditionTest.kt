package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.protocol.Modules
import com.renatovalentim.amperousb.protocol.PresetDump
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Decisions of the TONE3000 audition: which slot is free and where the patch plays the capture. */
class NamAuditionTest {
    private val nam: Int = Modules.NAMES.indexOf("NAM")

    private fun empty(): PresetDump {
        val f = listOf(File("src/main/assets/empty_patch.bin"), File("app/src/main/assets/empty_patch.bin")).first { it.isFile }
        return PresetDump.parseOrNull(f.readBytes())!!
    }

    @Test fun defaultNameMeansAnEmptySlot() {
        val names: List<String> = List(30) { "NAM ${it + 1}" }.toMutableList().also { it[3] = "KD-EV53" }
        assertTrue(NamAudition.slotIsEmpty(names, 0))
        assertFalse(NamAudition.slotIsEmpty(names, 3)) // must be backed up before trying captures
        assertTrue(NamAudition.slotIsEmpty(emptyList(), 5)) // names not read yet
    }

    @Test fun emptyPatchGetsABlockAtTheFirstPosition() {
        val t = NamAudition.target(empty(), nam)!!
        assertEquals(0, t.pos); assertTrue(t.place)
    }

    @Test fun existingNamBlockIsReusedNotDuplicated() {
        val p = empty()
        p.setSlot(p.slotAt(0), Modules.NAMES.indexOf("DRV"), 0x03000001)
        p.setSlot(p.slotAt(4), nam, 0x10000002)
        val t = NamAudition.target(p, nam)!!
        assertEquals(4, t.pos); assertFalse(t.place)
    }

    @Test fun fullPatchWithoutNamHasNoTarget() {
        val p = empty()
        for (pos in 0 until 12) p.setSlot(p.slotAt(pos), Modules.NAMES.indexOf("DRV"), 0x03000001)
        assertNull(NamAudition.target(p, nam))
        p.setSlot(p.slotAt(1), Modules.NAMES.indexOf("DRV"), -1)
        assertEquals(1, NamAudition.target(p, nam)!!.pos)
    }
}
