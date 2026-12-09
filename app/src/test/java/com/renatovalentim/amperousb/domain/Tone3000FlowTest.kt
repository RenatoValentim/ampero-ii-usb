package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.cloud.Http
import com.renatovalentim.amperousb.data.UserModels
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.Modules
import com.renatovalentim.amperousb.protocol.NamModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The whole TONE3000 round against a fake site and a fake pedal: sign-in, try captures, save, finish. */
class Tone3000FlowTest {
    private fun blob(id: Int): ByteArray = NamModel.MAGIC.toByteArray() + ByteArray(100) { id.toByte() }

    private class Site(val fileStatus: Int = 200) : Http {
        val calls = mutableListOf<String>()
        override fun request(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> {
            calls += "$method $url"
            return when {
                method == "POST" && url.endsWith("/oauth/token") -> 200 to """{"access_token":"T"}""".toByteArray()
                url.contains("/models?tone_id=7") -> 200 to ("[" + listOf(1 to "A", 2 to "B").joinToString(",") { (id, n) ->
                    """{"id":$id,"name":"$n","size":"lite","model_url":"https://cdn.test/m$id.nam","architecture_version":2}""" } + "]").toByteArray()
                url.startsWith("https://cdn.test/m") -> fileStatus to (NamModel.MAGIC.toByteArray() + ByteArray(100) { url.substringAfter("/m").substringBefore(".").toInt().toByte() })
                else -> 404 to ByteArray(0)
            }
        }
    }

    private fun harness(site: Site = Site()) = Harness(http = site).also { it.withPatch() }

    private fun begin(h: Harness, slot: Int) {
        h.app.tone3000.tone3000ClientId = "pk"
        assertTrue(h.app.tone3000.tone3000Start(slot)!!.contains("client_id=pk"))
        val st = h.settings.getString("t3kState")!!
        h.app.tone3000.tone3000Callback("amperousb://tone3000?code=C&state=$st&tone_id=7")
        h.main.advance(0)
    }

    private fun namSlotAlg(h: Harness, slot: Int): List<String> {
        val code = UserModels.NAM_BASE + slot
        val alg = TestData.catalog[code]!!
        val p = h.s.preset!!
        return listOf(hex(Commands.setAlgorithm(p.slotAt(0), Modules.byteFor(alg.module, code), code, true)))
    }

    @Test fun emptySlotTryThenFinishLeavesItEmptyAgain() {
        val h = harness()
        begin(h, 3)
        assertEquals(listOf("A", "B"), h.s.t3k!!.names); assertEquals(false, h.s.t3k!!.readingSlot)
        assertTrue(h.pedal.take().isEmpty())
        assertTrue("captures are fetched in the background as soon as the list opens", "t3k-prefetch" in h.worker.names)

        h.app.tone3000.auditionTry(1)
        assertEquals(true, h.s.t3k!!.busy)
        h.main.advance(0)
        assertEquals(listOf(hex(namImportFrames(3, "B.nam", blob(2)))), h.pedal.take())
        h.main.advance(NamAudition.IMPORT_SETTLE_MS)
        assertEquals(namSlotAlg(h, 3) + hex(Commands.requestNamNames()), h.pedal.take())
        assertEquals(false, h.s.t3k!!.busy); assertEquals(1, h.s.t3k!!.current); assertEquals(0, h.s.selectedPos)

        val slot0 = h.s.preset!!.slotAt(0)
        h.app.tone3000.auditionFinish()
        assertNull(h.s.t3k)
        // regression (pedal froze): the block lets go of the slot BEFORE the slot is deleted
        assertEquals(listOf(hex(Commands.clearSlot(0, slot0))), h.pedal.take())
        assertEquals(tr("Slot NAM restaurado"), h.s.toast)
        h.main.advance(ModelSlotGuard.DETACH_MS); assertEquals(listOf(hex(Commands.deleteNam(3))), h.pedal.take())
        h.main.advance(1500 - ModelSlotGuard.DETACH_MS); assertEquals(listOf(hex(Commands.requestNamNames())), h.pedal.take())
    }

    @Test fun occupiedSlotIsBackedUpFirstAndRestoredAtTheEnd() {
        val h = harness()
        h.push(Commands.NAM_NAMES, SessionAndSettingsTest.namNames(2 to "Old"))
        begin(h, 2)
        assertEquals(listOf(hex(Commands.requestNamExport(2))), h.pedal.take())
        assertEquals(true, h.s.t3k!!.readingSlot); assertEquals("Old", h.s.t3k!!.originalName)

        h.app.tone3000.auditionTry(0) // queued while the backup is read
        assertEquals(0, h.s.t3k!!.current); h.main.advance(0); assertTrue(h.pedal.sent.isEmpty())

        val old = blob(99)
        h.push(Commands.NAM_TOTAL, SessionAndSettingsTest.namExport(2, "Old", old))
        assertNull("the backup is not offered as a file", h.s.export)
        assertEquals(false, h.s.t3k!!.readingSlot)
        h.main.advance(0)
        assertEquals(listOf(hex(namImportFrames(2, "A.nam", blob(1)))), h.pedal.take())
        h.main.advance(NamAudition.IMPORT_SETTLE_MS); h.pedal.take()

        h.app.tone3000.auditionFinish()
        assertEquals(listOf(hex(Commands.clearSlot(0, h.s.preset!!.slotAt(0)))), h.pedal.take())
        h.main.advance(ModelSlotGuard.DETACH_MS)
        assertEquals(listOf(hex(Commands.importNam(2, "Old", old))), h.pedal.take())
        h.main.advance(6000) // the backup timeout of the finished round does nothing
        assertEquals(listOf(hex(Commands.requestNamNames())), h.pedal.take())
    }

    @Test fun backupThatNeverComesAbortsWithoutChanges() {
        val h = harness()
        h.push(Commands.NAM_NAMES, SessionAndSettingsTest.namNames(2 to "Old"))
        begin(h, 2); h.pedal.take()
        h.main.advance(5999); assertTrue(h.s.t3k != null)
        h.main.advance(1)
        assertNull(h.s.t3k); assertEquals(tr("Não foi possível ler o NAM atual do slot; nada foi alterado"), h.s.toast)
        assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun saveToAnotherSlotAndToTheTestSlot() {
        val h = harness()
        begin(h, 3)
        h.app.tone3000.auditionTry(0); h.main.advance(0); h.main.advance(NamAudition.IMPORT_SETTLE_MS); h.pedal.take()

        h.app.tone3000.auditionSaveTo(5)
        assertEquals(listOf(hex(Commands.importNam(5, "A", blob(1)))), h.pedal.take())
        assertEquals(mapOf(5 to 0), h.s.t3k!!.saved); assertEquals(true, h.s.t3k!!.busy)
        h.main.advance(1500)
        assertEquals(listOf(hex(Commands.requestNamNames())), h.pedal.take()); assertEquals(trf("NAM \"%s\" salvo no slot %d", "A", 6), h.s.toast)

        h.app.tone3000.auditionSaveTo(3, "Meu Ação")
        assertEquals(listOf(hex(Commands.renameNam(3, "Meu Acao"))), h.pedal.take())
        h.main.advance(400); h.pedal.take()

        h.app.tone3000.auditionFinish() // the capture kept in the test slot stays, and its block too
        assertTrue(h.pedal.take().isEmpty())
        assertEquals(trf("%d captura(s) salva(s)", 2), h.s.toast)
    }

    @Test fun finishingBeforeAnyTryIsACancel() {
        val h = harness()
        begin(h, 3)
        h.app.tone3000.auditionFinish()
        assertNull(h.s.t3k); assertEquals(tr("Seleção no TONE3000 cancelada"), h.s.toast)
        h.main.advance(5000); assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun answerFromAnotherRequestIsRefused() {
        val site = Site()
        val h = harness(site)
        h.app.tone3000.tone3000ClientId = "pk"; h.app.tone3000.tone3000Start(3)
        h.app.tone3000.tone3000Callback("amperousb://tone3000?code=C&state=forged&tone_id=7")
        assertEquals(tr("Resposta do TONE3000 não confere; tente de novo"), h.s.toast)
        assertNull(h.s.t3k); assertTrue(site.calls.isEmpty())
        assertNull("one use only", h.settings.getString("t3kState"))
    }

    @Test fun downloadErrorIsShownAndTheListStaysUsable() {
        val h = harness(Site(fileStatus = 404))
        begin(h, 3)
        h.app.tone3000.auditionTry(0)
        h.main.advance(0)
        assertEquals(trf("Download do modelo falhou (%d)", 404), h.s.toast)
        assertEquals(false, h.s.t3k!!.busy); assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun nothingPostsBackAfterClose() {
        val h = harness()
        begin(h, 3)
        h.app.tone3000.auditionTry(0)
        h.app.close()
        h.main.advance(10_000)
        assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun nextCaptureIsNeverWrittenUnderTheBlockPlayingIt() {
        // regression: the 2nd capture went into the slot while the NAM block played it; the pedal froze
        val h = harness()
        begin(h, 3)
        h.app.tone3000.auditionTry(0); h.main.advance(0); h.main.advance(NamAudition.IMPORT_SETTLE_MS); h.pedal.take()
        val p = h.s.preset!!; val slot = p.slotAt(0); val code = UserModels.NAM_BASE + 3
        val putBack = hex(Commands.copySlotTo(slot, p.module(slot), p.isOn(0, slot), code, FloatArray(25) { p.param(0, slot, it) }))

        h.app.tone3000.auditionTry(1)
        h.main.advance(0)
        assertEquals("block lets go first", listOf(hex(Commands.clearSlot(0, slot))), h.pedal.take())
        h.main.advance(ModelSlotGuard.DETACH_MS - 1); assertTrue(h.pedal.sent.isEmpty())
        h.main.advance(1)
        assertEquals(listOf(hex(namImportFrames(3, "B.nam", blob(2)))), h.pedal.take())
        h.main.advance(NamAudition.IMPORT_SETTLE_MS)
        assertEquals("block back on the slot, no second setAlgorithm", listOf(putBack, hex(Commands.requestNamNames())), h.pedal.take())
        assertEquals(false, h.s.t3k!!.busy); assertEquals(1, h.s.t3k!!.current); assertEquals(code, p.slotCode(slot))
    }

    @Test fun thePatchsOwnNamBlockIsGivenBack() {
        val h = harness()
        val own = TestData.catalog[UserModels.NAM_BASE]!! // the patch plays user NAM 1
        h.app.editor.placeAlg(2, own); h.pedal.take()
        val p = h.s.preset!!; val slot = p.slotAt(2)
        val before = hex(Commands.copySlotTo(slot, p.module(slot), p.isOn(0, slot), UserModels.NAM_BASE, FloatArray(25) { p.param(0, slot, it) }))
        begin(h, 3)
        h.app.tone3000.auditionTry(0); h.main.advance(0); h.pedal.take()
        h.main.advance(NamAudition.IMPORT_SETTLE_MS)
        assertEquals("the patch's NAM block plays the test slot", UserModels.NAM_BASE + 3, p.slotCode(slot)); h.pedal.take()

        h.app.tone3000.auditionFinish()
        assertEquals(listOf(before), h.pedal.take())
        assertEquals(UserModels.NAM_BASE, p.slotCode(slot))
        h.main.advance(ModelSlotGuard.DETACH_MS); assertEquals(listOf(hex(Commands.deleteNam(3))), h.pedal.take())
    }
}
