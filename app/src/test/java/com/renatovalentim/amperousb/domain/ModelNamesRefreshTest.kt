package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.protocol.Commands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Model name lists are asked again only when stale (screens asked for all three every time they appeared). */
class ModelNamesRefreshTest {
    private val all = listOf(hex(Commands.requestIrNames()), hex(Commands.requestToneNames()), hex(Commands.requestNamNames()))

    private fun answerAll(h: Harness) {
        h.push(Commands.IR_LIST, ByteArray(1600))
        h.push(Commands.TONE_NAMES, SessionAndSettingsTest.namNames())
        h.push(Commands.NAM_NAMES, SessionAndSettingsTest.namNames())
    }

    @Test fun screensRightAfterConnectingDoNotAskAgain() {
        val h = Harness(connect = false)
        h.app.session.onStatus(true, "Ampero II"); h.pedal.take()
        h.app.models.refreshModelNames()                 // FX select appears
        assertEquals(all, h.pedal.take())
        repeat(3) { h.app.models.refreshModelNames() }   // the Models tabs appear
        h.main.advance(400)                              // the connection's own request
        assertEquals("one burst only", listOf(hex(Commands.requestDrum()), hex(Commands.requestGlobal(Commands.G_CONTROL))), h.pedal.take())
    }

    @Test fun answeredListsStayFreshForAWhile() {
        val h = Harness(); answerAll(h); h.pedal.take()
        h.main.advance(UserModelLibrary.FRESH_MS - 1)
        h.app.models.refreshModelNames(); assertTrue(h.pedal.sent.isEmpty())
        h.main.advance(1)
        h.app.models.refreshModelNames(); assertEquals(all, h.pedal.take())
    }

    @Test fun onlyTheStaleListIsAsked() {
        val h = Harness(); answerAll(h); h.pedal.take()
        h.main.advance(UserModelLibrary.FRESH_MS)
        h.push(Commands.IR_LIST, ByteArray(1600)); h.push(Commands.TONE_NAMES, SessionAndSettingsTest.namNames())
        h.app.models.refreshModelNames()
        assertEquals(listOf(hex(Commands.requestNamNames())), h.pedal.take())
    }

    @Test fun anUnansweredRequestIsRetried() {
        val h = Harness(); h.pedal.take()
        h.main.advance(UserModelLibrary.IN_FLIGHT_MS) // the connection's request got no answer
        h.app.models.refreshModelNames(); assertEquals(all, h.pedal.take())
    }

    @Test fun changesFromTheAppAlwaysAsk() {
        val h = Harness(); answerAll(h); h.pedal.take()
        h.app.models.renameNam(1, "Edge"); h.pedal.take()
        h.main.advance(400)
        assertEquals(listOf(hex(Commands.requestNamNames())), h.pedal.take())
    }

    @Test fun reconnectingForgetsWhatWasKnown() {
        val h = Harness(); answerAll(h); h.pedal.take()
        h.app.session.onStatus(false, null); h.app.session.onStatus(true, "Ampero II"); h.pedal.take()
        h.main.advance(400)
        assertTrue(h.pedal.take().containsAll(all))
    }

    @Test fun screensUseTheRefresh() {
        listOf("OtherScreens.kt", "ModelsScreen.kt").forEach { f ->
            val src = java.io.File("src/main/java/com/renatovalentim/amperousb/ui/$f").readText()
            assertTrue(f, src.contains("vm.refreshModelNames()") && !src.contains("vm.requestModelNames()"))
        }
    }
}
