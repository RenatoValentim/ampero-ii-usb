package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import com.renatovalentim.amperousb.protocol.Commands
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Patch list flows: exact frames to the pedal and their timing (characterizes the code moved out of the ViewModel). */
class PatchesTest {
    private fun names(h: Harness) = h.app.core.state.update { it.copy(names = (0 until Commands.PRESET_COUNT).map { i -> "P$i" }) }

    @Test fun selectPatchSendsSelectThenLoadsTheDataLater() {
        val h = Harness()
        h.app.patches.selectPatch(5)
        assertEquals(listOf(hex(Commands.selectPatch(5))), h.pedal.take())
        assertEquals(5, h.s.currentIndex); assertEquals(0, h.s.scene); assertEquals(false, h.s.edited)
        h.main.advance(199); assertEquals(emptyList<String>(), h.pedal.take())
        h.main.advance(1); assertEquals(listOf(hex(Commands.loadPatchData(5))), h.pedal.take())
    }

    @Test fun selectPatchWrapsAround() {
        val h = Harness()
        h.app.patches.selectPatch(-1)
        assertEquals(listOf(hex(Commands.selectPatch(Commands.PRESET_COUNT - 1))), h.pedal.take())
    }

    @Test fun selectPatchWithoutPedalChangesNothing() {
        val h = Harness(); h.pedal.connected = false
        h.app.patches.selectPatch(3)
        assertNull(h.s.currentIndex); h.main.advance(1000); assertEquals(0, h.pedal.sent.size)
    }

    @Test fun nextWithoutAPatchAsksTheCurrentOne() {
        val h = Harness()
        h.app.patches.next()
        assertEquals(listOf(hex(Commands.requestCurrentIndex()), hex(Commands.requestScene())), h.pedal.take())
    }

    @Test fun nextAndPreviousMoveFromTheCurrentPatch() {
        val h = Harness(); h.app.patches.selectPatch(10); h.main.advance(500); h.pedal.take()
        h.app.patches.next(); assertEquals(hex(Commands.selectPatch(11)), h.pedal.take().first())
        h.app.patches.previous(); assertEquals(hex(Commands.selectPatch(10)), h.pedal.take().first())
    }

    @Test fun saveOverTheCurrentPatchRenamesItAndReloadsTheList() {
        val h = Harness(); names(h); h.app.patches.selectPatch(2); h.main.advance(500); h.pedal.take()
        h.withPatch()
        h.app.patches.savePatch(2, "Lead")
        assertEquals(listOf(hex(Commands.savePatch(2, "Lead"))), h.pedal.take())
        assertEquals("Lead", h.s.names[2]); assertEquals("Lead", h.s.preset!!.name); assertEquals(false, h.s.edited)
        assertEquals(trf("Patch salvo em %s", patchLabel(2, 4)), h.s.toast)
        h.main.advance(600); assertEquals(listOf(hex(Commands.requestPresetList())), h.pedal.take())
    }

    @Test fun saveToAnotherPatchSelectsItAfterwards() {
        val h = Harness(); names(h); h.app.patches.selectPatch(2); h.main.advance(500); h.pedal.take()
        h.app.patches.savePatch(7, "Clean")
        assertEquals(listOf(hex(Commands.savePatch(7, "Clean"))), h.pedal.take())
        h.main.advance(300); assertEquals(listOf(hex(Commands.selectPatch(7))), h.pedal.take())
        h.main.advance(200); assertEquals(listOf(hex(Commands.loadPatchData(7))), h.pedal.take())
        h.main.advance(100); assertEquals(listOf(hex(Commands.requestPresetList())), h.pedal.take())
    }

    @Test fun renameCopyMoveDelete() {
        val h = Harness(); names(h)
        h.app.patches.renamePatch(4, "Solo")
        assertEquals(listOf(hex(Commands.renamePatch(4, "Solo"))), h.pedal.take()); assertEquals("Solo", h.s.names[4])

        h.app.patches.copyPatch(9, 4)
        assertEquals(listOf(hex(Commands.copyPatch(9, 4))), h.pedal.take()); assertEquals("Solo", h.s.names[9])
        h.main.advance(500); assertEquals(listOf(hex(Commands.requestPresetList())), h.pedal.take())

        h.app.patches.movePatch(1, 9)
        assertEquals(listOf(hex(Commands.movePatch(1, 9))), h.pedal.take())
        h.main.advance(500)
        assertEquals(listOf(hex(Commands.requestPresetList()), hex(Commands.requestCurrentIndex()), hex(Commands.requestScene())), h.pedal.take())

        h.app.patches.deletePatch(9)
        assertEquals(listOf(hex(Commands.deletePatch(9))), h.pedal.take()); assertEquals("Empty", h.s.names[9])
        h.main.advance(600); assertEquals(listOf(hex(Commands.requestPresetList())), h.pedal.take())
    }

    @Test fun deletingTheCurrentPatchReloadsIt() {
        val h = Harness(); names(h); h.app.patches.selectPatch(3); h.main.advance(500); h.pedal.take()
        h.app.patches.deletePatch(3)
        h.pedal.take()
        h.main.advance(300); assertEquals(listOf(hex(Commands.loadPatchData(3))), h.pedal.take())
        h.main.advance(300); assertEquals(listOf(hex(Commands.requestPresetList())), h.pedal.take())
    }

    @Test fun styleAndReconnect() {
        val h = Harness(); h.app.core.state.update { it.copy(styles = List(Commands.PRESET_COUNT) { "" }) }
        h.app.patches.setStyle(0, "Rock")
        assertEquals(listOf(hex(Commands.setStyle(0, "Rock"))), h.pedal.take()); assertEquals("Rock", h.s.styles[0])
        h.app.patches.reconnect(); assertEquals(1, h.pedal.scans)
    }

    @Test fun factoryResetRefreshesAfterThreeSeconds() {
        val h = Harness()
        h.app.patches.factoryReset(1)
        assertEquals(listOf(hex(Commands.factoryReset(1))), h.pedal.take())
        assertEquals(tr("Restaurando padrão de fábrica…"), h.s.toast)
        h.main.advance(2999); assertTrue(h.pedal.sent.isEmpty())
        h.main.advance(1); assertEquals(listOf(hex(Commands.requestCurrentIndex()), hex(Commands.requestScene())), h.pedal.take())
    }

    @Test fun nothingRunsAfterClose() {
        // regression guard (leak): delayed sends must not outlive the core
        val h = Harness()
        h.app.patches.selectPatch(1); h.pedal.take()
        h.app.close()
        h.main.advance(10_000)
        assertTrue(h.pedal.sent.isEmpty()); assertTrue(h.app.core.closed)
    }
}
