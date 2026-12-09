package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.cloud.Http
import com.renatovalentim.amperousb.cloud.Tone3000
import com.renatovalentim.amperousb.data.UserModels
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.Modules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** IR test round: free test slot, block lets go before each write, nothing kept unless saved. */
class IrAuditionTest {
    companion object {
        /** 24-bit mono WAV with a few samples (distinct per [seed]). */
        fun wav(seed: Int, bits: Int = 24): ByteArray {
            val n = 64; val bytes = bits / 8
            val data = ByteBuffer.allocate(n * bytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until n) { val v = (seed * 1000 + i) shl (bits - 16); for (b in 0 until bytes) data.put(((v shr (8 * b)) and 0xFF).toByte()) }
            val bb = ByteBuffer.allocate(44 + data.capacity()).order(ByteOrder.LITTLE_ENDIAN)
            bb.put("RIFF".toByteArray()).putInt(36 + data.capacity()).put("WAVE".toByteArray())
            bb.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(48000).putInt(48000 * bytes).putShort(bytes.toShort()).putShort(bits.toShort())
            bb.put("data".toByteArray()).putInt(data.capacity()).put(data.array())
            return bb.array()
        }

        /** IR name list as the pedal sends it: 50 x 32 bytes, 0xFF = empty. */
        fun irList(vararg used: Pair<Int, String>): ByteArray {
            val d = ByteArray(UserModels.IR_USER_COUNT * 32) { 0xFF.toByte() }
            used.forEach { (slot, n) -> n.toByteArray().copyOf(32).copyInto(d, slot * 32) }
            return d
        }
    }

    private fun harness(http: Http = NoHttp, vararg used: Pair<Int, String> = arrayOf(0 to "Cab A")): Harness =
        Harness(http = http).also { it.withPatch(); it.push(Commands.IR_LIST, irList(*used)); it.pedal.take() }

    private val items = listOf(AuditionItem("V30 SM57.wav") { wav(1) }, AuditionItem("Greenback.wav") { wav(2) })

    private fun irAlg(h: Harness, slot: Int, pos: Int = 0): String {
        val code = UserModels.IR_USER_BASE + slot
        val alg = TestData.catalog[code]!!
        return hex(Commands.setAlgorithm(h.s.preset!!.slotAt(pos), Modules.byteFor(alg.module, code), code, true))
    }

    @Test fun usesTheFirstFreeSlotAndReadsInTheBackground() {
        val h = harness()
        assertTrue(h.app.irAudition.start(items))
        assertEquals(1, h.s.irAudition!!.slot)
        assertEquals(listOf("V30 SM57", "Greenback"), h.s.irAudition!!.names)
        assertTrue("ir-prefetch" in h.worker.names)
        assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun noFreeSlotNoRound() {
        val h = harness(used = Array(UserModels.IR_USER_COUNT) { it to "IR $it" })
        assertFalse(h.app.irAudition.start(items))
        assertNull(h.s.irAudition)
        assertEquals(tr("Nenhum slot de IR livre para o teste; apague um IR e tente de novo"), h.s.toast)
    }

    @Test fun tryThenFinishLeavesTheSlotEmpty() {
        val h = harness(); h.app.irAudition.start(items)
        h.app.irAudition.tryItem(0); h.main.advance(0)
        assertEquals(listOf(hex(Commands.importUserIr(1, "V30 SM57.wav", wav(1)))), h.pedal.take())
        h.main.advance(IrAudition.IR_SETTLE_MS)
        assertEquals(listOf(irAlg(h, 1), hex(Commands.requestIrNames())), h.pedal.take())
        assertEquals(0, h.s.irAudition!!.current); assertFalse(h.s.irAudition!!.busy)

        val slot0 = h.s.preset!!.slotAt(0)
        h.app.irAudition.finish()
        assertNull(h.s.irAudition)
        assertEquals("block first", listOf(hex(Commands.clearSlot(0, slot0))), h.pedal.take())
        h.main.advance(ModelSlotGuard.DETACH_MS); assertEquals(listOf(hex(Commands.deleteUserIr(1))), h.pedal.take())
        assertEquals(tr("Slot de IR de teste liberado"), h.s.toast)
    }

    @Test fun nextIrIsNeverWrittenUnderTheBlockPlayingIt() {
        val h = harness(); h.app.irAudition.start(items)
        h.app.irAudition.tryItem(0); h.main.advance(0); h.main.advance(IrAudition.IR_SETTLE_MS); h.pedal.take()
        val p = h.s.preset!!; val slot = p.slotAt(0)
        val putBack = hex(Commands.copySlotTo(slot, p.module(slot), p.isOn(0, slot), UserModels.IR_USER_BASE + 1, FloatArray(25) { p.param(0, slot, it) }))
        h.app.irAudition.tryItem(1); h.main.advance(0)
        assertEquals(listOf(hex(Commands.clearSlot(0, slot))), h.pedal.take())
        h.main.advance(ModelSlotGuard.DETACH_MS)
        assertEquals(listOf(hex(Commands.importUserIr(1, "Greenback.wav", wav(2)))), h.pedal.take())
        h.main.advance(IrAudition.IR_SETTLE_MS)
        assertEquals(listOf(putBack, hex(Commands.requestIrNames())), h.pedal.take())
    }

    @Test fun unusableFileIsMarkedAndTheListStaysUsable() {
        val h = harness(); h.app.irAudition.start(listOf(AuditionItem("song.mp3") { ByteArray(500) }) + items)
        h.app.irAudition.tryItem(0); h.main.advance(0)
        assertTrue(0 in h.s.irAudition!!.failed); assertFalse(h.s.irAudition!!.busy)
        assertTrue(h.pedal.sent.isEmpty())
        h.app.irAudition.tryItem(1); h.main.advance(0)
        assertEquals(listOf(hex(Commands.importUserIr(1, "V30 SM57.wav", wav(1)))), h.pedal.take())
    }

    @Test fun sixteenBitWavsAreAccepted() {
        val h = harness(); h.app.irAudition.start(listOf(AuditionItem("drive.wav") { wav(3, bits = 16) }))
        h.app.irAudition.tryItem(0); h.main.advance(0)
        assertEquals(1, h.pedal.take().size); assertTrue(h.s.irAudition!!.failed.isEmpty())
    }

    @Test fun saveToAnotherSlotAndKeepInTheTestSlot() {
        val h = harness(); h.app.irAudition.start(items)
        h.app.irAudition.tryItem(0); h.main.advance(0); h.main.advance(IrAudition.IR_SETTLE_MS); h.pedal.take()

        h.app.irAudition.saveTo(5, "Meu IR")
        assertEquals(listOf(hex(Commands.importUserIr(5, "Meu IR", wav(1)))), h.pedal.take())
        h.main.advance(IrAudition.IR_SETTLE_MS)
        assertEquals(listOf(hex(Commands.requestIrNames())), h.pedal.take())
        assertEquals(trf("IR \"%s\" salvo no slot %d", "Meu IR", 6), h.s.toast)

        h.app.irAudition.saveTo(1)
        assertEquals(listOf(hex(Commands.renameUserIr(1, "V30 SM57"))), h.pedal.take())
        h.main.advance(400); h.pedal.take()
        h.app.irAudition.finish()
        assertTrue("kept: nothing deleted", h.pedal.take().isEmpty())
        assertEquals(trf("%d IR(s) salvo(s)", 2), h.s.toast)
    }

    @Test fun thePatchsOwnIrBlockIsGivenBack() {
        val h = harness()
        h.app.editor.placeAlg(2, TestData.catalog[UserModels.IR_USER_BASE]!!); h.pedal.take() // the patch plays "Cab A"
        val p = h.s.preset!!; val slot = p.slotAt(2)
        val before = hex(Commands.copySlotTo(slot, p.module(slot), p.isOn(0, slot), UserModels.IR_USER_BASE, FloatArray(25) { p.param(0, slot, it) }))
        h.app.irAudition.start(items)
        h.app.irAudition.tryItem(0); h.main.advance(0); h.main.advance(IrAudition.IR_SETTLE_MS); h.pedal.take()
        assertEquals(UserModels.IR_USER_BASE + 1, p.slotCode(slot))
        h.app.irAudition.finish()
        assertEquals(listOf(before), h.pedal.take()); assertEquals(UserModels.IR_USER_BASE, p.slotCode(slot))
        h.main.advance(ModelSlotGuard.DETACH_MS); assertEquals(listOf(hex(Commands.deleteUserIr(1))), h.pedal.take())
    }

    @Test fun cancelWithoutTrying() {
        val h = harness(); h.app.irAudition.start(items)
        h.app.irAudition.finish()
        assertEquals(tr("Teste de IRs cancelado"), h.s.toast); h.main.advance(3000); assertTrue(h.pedal.sent.isEmpty())
    }

    @Test fun tone3000IrRoundUsesFormatIrWithoutArchitecture() {
        val calls = mutableListOf<String>()
        val site = object : Http {
            override fun request(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> {
                calls += url
                return when {
                    url.endsWith("/oauth/token") -> 200 to """{"access_token":"T"}""".toByteArray()
                    url.contains("/models?") -> 200 to ("""[{"id":1,"name":"4x12 V30","size":"standard","model_url":"https://cdn.test/a.wav","architecture_version":null},""" +
                        """{"id":2,"name":"2x12 Blue","size":"standard","model_url":"https://cdn.test/b.wav","architecture_version":null}]""").toByteArray()
                    url == "https://cdn.test/a.wav" -> 200 to wav(7)
                    else -> 200 to wav(8)
                }
            }
        }
        val h = harness(site)
        h.app.tone3000.tone3000ClientId = "pk"
        val url = h.app.tone3000.tone3000StartIr()!!
        assertTrue(url.contains("format=ir")); assertFalse(url.contains("architecture"))
        h.app.tone3000.tone3000Callback("amperousb://tone3000?code=C&state=${h.settings.getString("t3kState")}&tone_id=9")
        h.main.advance(0)
        assertTrue(calls.any { it.contains("/models?tone_id=9") && !it.contains("architecture") })
        assertNull("not the NAM round", h.s.t3k)
        assertEquals(listOf("4x12 V30", "2x12 Blue"), h.s.irAudition!!.names)
        h.app.irAudition.tryItem(1); h.main.advance(0)
        assertEquals(listOf(hex(Commands.importUserIr(1, "2x12 Blue.wav", wav(8)))), h.pedal.take())
    }

    @Test fun namAuthorizeStillAsksForA2() {
        val url = Tone3000.authorizeUrl("pk", "v", "s")
        assertTrue(url.contains("format=nam") && url.contains("architecture=2"))
    }
}
