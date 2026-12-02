package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.domain.*
import com.renatovalentim.amperousb.protocol.Commands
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

    @Test fun endOfRoundLeavesTheTestSlotRight() {
        // nothing saved in the test slot: it goes back to what it had (or empty)
        assertEquals(NamAudition.End.RESTORE_BACKUP, NamAudition.finish(null, 3, hasBackup = true))
        assertEquals(NamAudition.End.CLEAR, NamAudition.finish(null, 3, hasBackup = false))
        // saved there and still loaded: leave it; saved there but another one tried afterwards: load the saved one again
        assertEquals(NamAudition.End.LEAVE, NamAudition.finish(2, 2, hasBackup = true))
        assertEquals(NamAudition.End.RELOAD_KEPT, NamAudition.finish(2, 5, hasBackup = false))
    }

    @Test fun overwritingAKeptNamAsksFirst() {
        val names: List<String> = List(30) { "NAM ${it + 1}" }.toMutableList().also { it[7] = "Meu Plexi"; it[0] = "KD-EV53 (testing)" }
        assertFalse(NamAudition.needsConfirm(names, 4, emptyMap(), 0, null))       // empty slot
        assertTrue(NamAudition.needsConfirm(names, 7, emptyMap(), 0, null))        // someone's NAM
        assertFalse(NamAudition.needsConfirm(names, 7, mapOf(7 to 1), 0, null))    // saved by this round already
        assertFalse(NamAudition.needsConfirm(names, 0, emptyMap(), 0, null))       // test slot that was empty
        assertTrue(NamAudition.needsConfirm(names, 0, emptyMap(), 0, "Antigo"))    // test slot held a NAM before
        assertEquals("Antigo", NamAudition.replacedName(names, 0, 0, "Antigo"))
        assertEquals("Meu Plexi", NamAudition.replacedName(names, 7, 0, "Antigo"))
    }

    @Test fun slotPickerLabels() {
        val names: List<String> = List(30) { "NAM ${it + 1}" }.toMutableList().also { it[7] = "Meu Plexi" }
        val ui = T3kAuditionUi(listOf("A", "B"), slot = 2, current = 1, busy = false, saved = mapOf(9 to 0))
        assertEquals("1 · " + com.renatovalentim.amperousb.i18n.tr("vazio"), NamAuditionText.slotLabel(0, names, ui))
        assertEquals("3 · " + com.renatovalentim.amperousb.i18n.tr("em teste"), NamAuditionText.slotLabel(2, names, ui))
        assertEquals("8 · Meu Plexi", NamAuditionText.slotLabel(7, names, ui))
        assertEquals("10 · A", NamAuditionText.slotLabel(9, names, ui))
    }

    @Test fun typedNameFitsThePedal() {
        assertEquals("KD-EV53-RH-D-75", NamAudition.cleanName("KD-EV53-RH-D-75"))
        assertEquals("A very long name", NamAudition.cleanName("  A very long name for a capture  "))
        assertEquals("Plexi Acao", NamAudition.cleanName("Plexi\u0007 Ação"))
    }

    @Test fun typedNameReachesThePedalInsteadOfTheFilesName() {
        // regression guard: the name typed in the save dialog must be the one written to the slot
        val bman = ByteArray(7980).also { "BMAN".toByteArray().copyInto(it); it[4] = 1 }
        fun same(x: List<ByteArray>, y: List<ByteArray>) = x.map { it.toList() } == y.map { it.toList() }
        assertTrue(same(Commands.importNam(4, "Meu Timbre", bman), namImportFrames(4, "KD-EV53.nam", bman, "Meu Timbre")))
        assertTrue(same(Commands.importNam(4, "KD-EV53", bman), namImportFrames(4, "KD-EV53.nam", bman)))
        assertTrue(same(Commands.importNam(4, "KD-EV53", bman), namImportFrames(4, "KD-EV53.nam", bman, "   "))) // blank keeps the original
    }

    @Test fun savedNameShowsInThePicker() {
        val names: List<String> = List(30) { "NAM ${it + 1}" }
        val ui = T3kAuditionUi(listOf("A", "B"), slot = 2, current = 1, busy = false, saved = mapOf(9 to 0), savedNames = mapOf(9 to "Meu Timbre"))
        assertEquals("10 · Meu Timbre", NamAuditionText.slotLabel(9, names, ui))
    }
}
