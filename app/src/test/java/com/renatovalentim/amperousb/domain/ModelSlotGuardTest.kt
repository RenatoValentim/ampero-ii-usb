package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.data.UserModels
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.protocol.Commands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A user model that a block of the open patch is running is never replaced or deleted under it. */
class ModelSlotGuardTest {
    private fun patchPlayingNam(h: Harness, namSlot: Int, pos: Int = 1): Int {
        h.withPatch()
        h.app.editor.placeAlg(pos, TestData.catalog[UserModels.NAM_BASE + namSlot]!!)
        h.pedal.take()
        return h.s.preset!!.slotAt(pos)
    }

    @Test fun importIntoAFreeSlotGoesStraightAway() {
        val h = Harness(); patchPlayingNam(h, 0)
        assertEquals(null, h.app.models.importNam(4, "x.bman", SessionAndSettingsTest.bman()))
        assertEquals(listOf(hex(namImportFrames(4, "x.bman", SessionAndSettingsTest.bman()))), h.pedal.take())
    }

    @Test fun importIntoTheSlotThePatchPlaysDetachesAndPutsTheBlockBack() {
        val h = Harness(); val slot = patchPlayingNam(h, 0)
        val p = h.s.preset!!
        val putBack = hex(Commands.copySlotTo(slot, p.module(slot), p.isOn(0, slot), UserModels.NAM_BASE, FloatArray(25) { p.param(0, slot, it) }))
        assertEquals(null, h.app.models.importNam(0, "x.bman", SessionAndSettingsTest.bman()))
        assertEquals(listOf(hex(Commands.clearSlot(0, slot))), h.pedal.take())
        h.main.advance(ModelSlotGuard.DETACH_MS)
        assertEquals(listOf(hex(namImportFrames(0, "x.bman", SessionAndSettingsTest.bman()))), h.pedal.take())
        h.main.advance(1500)
        assertEquals(listOf(putBack, hex(Commands.requestNamNames())), h.pedal.take())
        assertEquals(UserModels.NAM_BASE, p.slotCode(slot))
    }

    @Test fun deleteOfThePlayedSlotAlsoWaitsForTheBlock() {
        val h = Harness(); val slot = patchPlayingNam(h, 0)
        h.app.models.deleteNam(0)
        assertEquals(listOf(hex(Commands.clearSlot(0, slot))), h.pedal.take())
        h.main.advance(ModelSlotGuard.DETACH_MS); assertEquals(listOf(hex(Commands.deleteNam(0))), h.pedal.take())
    }

    @Test fun cloneAndIrSlotsAreGuardedToo() {
        val h = Harness(); h.withPatch()
        h.app.editor.placeAlg(0, TestData.catalog[UserModels.CLONE_BASE + 2]!!); h.pedal.take()
        h.app.models.deleteTone(2)
        assertEquals(listOf(hex(Commands.clearSlot(0, h.s.preset!!.slotAt(0)))), h.pedal.take())
        h.main.advance(ModelSlotGuard.DETACH_MS); assertEquals(listOf(hex(Commands.deleteTone(2))), h.pedal.take())
    }

    @Test fun perSceneValuesAreNotThrownAway() {
        val h = Harness(); val slot = patchPlayingNam(h, 0)
        h.s.preset!!.setParam(2, slot, 0, 0.123f) // scene 3 differs from scene 1
        val msg = h.app.models.importNam(0, "x.bman", SessionAndSettingsTest.bman())
        assertEquals(tr("Esse modelo está em uso no patch aberto com valores diferentes por cena. Abra outro patch e tente de novo."), msg)
        h.main.advance(5000); assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun withoutPedalNothingIsSent() {
        val h = Harness(); patchPlayingNam(h, 0)
        h.app.session.onStatus(false, null)
        assertEquals(tr("Pedaleira desconectada"), h.app.models.importNam(0, "x.bman", SessionAndSettingsTest.bman()))
        assertTrue(h.pedal.sent.isEmpty())
    }
}
