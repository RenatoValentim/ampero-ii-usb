package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.data.Alg
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.FsFunctions
import com.renatovalentim.amperousb.protocol.Modules
import com.renatovalentim.amperousb.protocol.PresetDump
import com.renatovalentim.amperousb.protocol.Routing
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Editing the patch: online edits go to the pedal, offline ones only change the screen. */
class PatchEditorTest {
    private val catalog = TestData.catalog
    private fun algOf(moduleByte: Int): Alg = catalog.all().first { Modules.byteFor(it.module, it.code) == moduleByte }
    private val drive: Alg get() = catalog.all().first { it.module == "DRV" }
    private fun scene(h: Harness, n: Int) = h.app.core.state.update { it.copy(scene = n) }

    @Test fun offlineEditsChangeTheScreenOnly() {
        val h = Harness(connect = false)
        assertFalse(h.s.connected)
        h.app.editor.setPatchVolume(77)
        assertTrue(h.pedal.sent.isEmpty())
        assertEquals(77, h.s.preset!!.volume(0))
    }

    @Test fun onlineEditsGoToThePedal() {
        val h = Harness(); h.withPatch()
        val v0 = h.s.presetVersion
        h.app.editor.setPatchVolume(55)
        assertEquals(listOf(hex(Commands.setPatchVolume(0, 55))), h.pedal.take())
        assertEquals(55, h.s.preset!!.volume(0)); assertTrue(h.s.presetVersion > v0)
    }

    @Test fun bpmFollowsGlobalTempoWhenOn() {
        val h = Harness(); h.withPatch()
        h.app.core.state.update { it.copy(global = it.global.copy(globalTempo = true)) }
        h.app.editor.setPatchBpm(140)
        assertEquals(listOf(hex(Commands.setGlobalBpm(140))), h.pedal.take())
        assertEquals(140, h.s.global.globalBpm); assertEquals(140, h.app.editor.shownBpm(h.s))
    }

    @Test fun sceneSelectAndRename() {
        val h = Harness(); h.withPatch()
        h.app.editor.selectScene(2)
        assertEquals(listOf(hex(Commands.selectScene(2))), h.pedal.take()); assertEquals(2, h.s.scene)
        h.app.editor.renameScene(2, "Solo")
        assertEquals(listOf(hex(Commands.setSceneName(2, "Solo"))), h.pedal.take())
    }

    @Test fun placeAlgSetsTheBlockWithDefaultsAndSelectsIt() {
        val h = Harness(); val p = h.withPatch()
        val alg = drive; val module = Modules.byteFor(alg.module, alg.code)
        h.app.editor.placeAlg(3, alg)
        val slot = p.slotAt(3)
        assertEquals(listOf(hex(Commands.setAlgorithm(slot, module, alg.code, true))), h.pedal.take())
        assertEquals(alg.code, p.slotCode(slot)); assertTrue(p.isOn(0, slot))
        alg.widgets.forEach { w -> assertEquals(w.default, p.param(0, slot, w.id), 0f) }
        assertEquals(3, h.s.selectedPos); assertTrue(h.s.edited)
    }

    @Test fun blocksChangeOnlyInSceneOne() {
        val h = Harness(); h.withPatch(); scene(h, 1)
        h.app.editor.placeAlg(0, drive); assertEquals(tr("Troque de efeito na Cena 1"), h.s.toast)
        h.app.editor.clearPos(0); assertEquals(tr("Remova blocos na Cena 1"), h.s.toast)
        h.app.editor.moveBlock(0, 1)
        assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun atMostTwoIrOrCloneBlocks() {
        val h = Harness(); h.withPatch()
        val ir = algOf(7)
        h.app.editor.placeAlg(0, ir); h.app.editor.placeAlg(1, ir); h.pedal.take()
        assertFalse(h.app.editor.canPlace(2, 7)); assertTrue(h.app.editor.canPlace(1, 7)) // replacing one is fine
        h.app.editor.placeAlg(2, ir)
        assertEquals(tr("Máximo de 2 blocos IR/Clone por patch"), h.s.toast); assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun clearMoveToggle() {
        val h = Harness(); val p = h.withPatch()
        h.app.editor.placeAlg(0, drive); h.pedal.take()
        val slot = p.slotAt(0)

        val expected = TestData.emptyPatch().also { q -> q.setSlot(slot, Modules.byteFor(drive.module, drive.code), drive.code); q.setOn(0, slot, true) }
            .setOn(0, slot, false)
        h.app.editor.toggleSlot(slot)
        assertEquals(listOf(hex(Commands.setSlotStates(0, expected))), h.pedal.take()); assertFalse(p.isOn(0, slot))

        val order = p.order().toMutableList().also { val x = it.removeAt(0); it.add(4, x) }.toIntArray()
        h.app.editor.moveBlock(0, 4)
        assertEquals(listOf(hex(Commands.setChainOrder(order))), h.pedal.take()); assertEquals(4, h.s.selectedPos)

        h.app.editor.clearPos(4)
        assertEquals(listOf(hex(Commands.clearSlot(0, p.slotAt(4)))), h.pedal.take()); assertTrue(p.isEmpty(p.slotAt(4)))
    }

    @Test fun copyAndPasteABlock() {
        val h = Harness(); val p = h.withPatch()
        h.app.editor.placeAlg(0, drive); h.pedal.take()
        h.app.editor.copyBlock(0)
        val clip = h.s.clipboard!!
        assertEquals(drive.code, clip.code); assertEquals(tr("Bloco copiado"), h.s.toast)
        h.app.editor.pasteBlock(5)
        assertEquals(listOf(hex(Commands.copySlotTo(p.slotAt(5), clip.module, clip.on, clip.code, clip.params))), h.pedal.take())
        assertEquals(drive.code, p.slotCode(p.slotAt(5))); assertEquals(5, h.s.selectedPos)
    }

    @Test fun replacingABlockResetsItsTargets() {
        // manual V1.2.0: quick access / EXP targets on a replaced block go back to None
        val h = Harness(); val p = h.withPatch()
        h.app.editor.placeAlg(0, drive)
        h.app.controls.setQuickTarget(0, 0); assertEquals(0, p.quickTarget(0))
        h.app.editor.placeAlg(0, drive)
        assertTrue(p.quickTarget(0) != 0)
    }

    @Test fun ctrlToggleTurnsTheFootswitchIntoCtrl() {
        val h = Harness(); val p = h.withPatch()
        val slots = p.ctrlSlots(1).also { it[2] = !it[2] }
        val fns = p.footswitches().also { it[1] = FsFunctions.ctrl(1) }
        h.app.controls.toggleCtrlSlot(1, 2)
        assertEquals(listOf(hex(Commands.setCtrl(1, slots)), hex(Commands.setFootswitches(fns))), h.pedal.take())
        assertEquals(FsFunctions.ctrl(1), p.footswitch(1))
    }

    @Test fun expOnBpmUsesTheTempoRange() {
        val h = Harness(); val p = h.withPatch()
        h.app.controls.setExpTarget(0, 0, 13)
        assertEquals(listOf(hex(Commands.setExpTarget(0, 0, 13, -1, -1, -1))), h.pedal.take())
        val r = p.expRange(0, 0)
        assertEquals(40f, r.min, 0f); assertEquals(300f, r.max, 0f)
    }

    @Test fun routingChangesOnlyInSceneOneAndIsClamped() {
        val h = Harness(); val p = h.withPatch()
        h.app.routing.setSplitParam(0, 9999f)
        val c = Routing.clampSplitParam(p.routing.splitMode, 0, 9999f)
        assertEquals(listOf(hex(Commands.setSplitParam(0, c))), h.pedal.take())
        scene(h, 2)
        h.app.routing.applyTemplate(1)
        assertEquals(tr("Mude o routing na Cena 1"), h.s.toast); assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun userTemplateSaveRefreshesTheList() {
        val h = Harness()
        h.app.routing.saveUserTemplate(0, "Wet/Dry")
        assertEquals(listOf(hex(Commands.saveUserTemplate(0, "Wet/Dry"))), h.pedal.take())
        h.main.advance(300); assertEquals(listOf(hex(Commands.requestTemplateList())), h.pedal.take())
    }

    @Test fun selectingAPositionNeedsNoPedal() {
        val h = Harness(connect = false)
        h.app.editor.selectPos(4); assertEquals(4, h.s.selectedPos)
        h.app.editor.selectPos(null); assertNull(h.s.selectedPos)
    }

    @Test fun emptyPatchHasRoomForANam() {
        assertEquals(0, NamAudition.target(TestData.emptyPatch(), Modules.byteFor("NAM", 0x10000000))!!.pos)
        assertTrue(PresetDump.SLOTS == 12)
    }
}
