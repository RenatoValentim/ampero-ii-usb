package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.data.DeviceSession
import com.renatovalentim.amperousb.data.UserModels
import com.renatovalentim.amperousb.i18n.LangChoice
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.NamModel
import com.renatovalentim.amperousb.protocol.ToneCatch
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** What the pedal reports, the user model library and the saved settings. */
class SessionAndSettingsTest {
    private fun u32(v: Int) = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

    @Test fun connectingAsksForEverythingAndShowsTheCachedNamesFirst() {
        val cached = (0 until Commands.PRESET_COUNT).map { if (it == 0) "Clean" else if (it == 1) "Lead" else "P$it" }
        val settings = MapSettings().apply { putString(DeviceSession.namesKey("Ampero II"), cached.joinToString("\n")) }
        val h = Harness(connect = false, settings = settings)
        h.app.session.onStatus(true, "Ampero II")
        assertTrue(h.s.connected); assertEquals("Ampero II", h.s.deviceName)
        assertEquals("Clean", h.s.names[0]); assertEquals("Lead", h.s.names[1])
        assertNull(h.s.preset) // the offline patch is not the pedal's
        assertEquals(listOf(hex(Commands.requestFirmware()), hex(Commands.requestCurrentIndex()), hex(Commands.requestScene()),
            hex(Commands.requestPresetList())), h.pedal.take())
        h.main.advance(400)
        assertEquals(listOf(hex(Commands.requestDrum()), hex(Commands.requestGlobal(Commands.G_CONTROL)),
            hex(Commands.requestIrNames()), hex(Commands.requestToneNames()), hex(Commands.requestNamNames())), h.pedal.take())
    }

    @Test fun anotherPedalReplacesTheData() {
        val h = Harness()
        h.app.core.state.update { it.copy(irNames = listOf("x"), currentIndex = 4) }
        h.app.session.onStatus(false, null); h.app.session.onStatus(true, "Ampero II") // same pedal back: data kept
        assertEquals(listOf("x"), h.s.irNames)
        h.app.session.onStatus(true, "Other pedal")
        assertEquals(emptyList<String>(), h.s.irNames); assertNull(h.s.currentIndex)
    }

    @Test fun patchDataFromThePedalIsShownAndSceneAsked() {
        val h = Harness()
        h.push(Commands.PRESET_DATA, TestData.emptyPatchBytes)
        val p = h.s.preset!!
        assertEquals(p.index, h.s.currentIndex); assertEquals(false, h.s.edited)
        assertEquals(listOf(hex(Commands.requestScene())), h.pedal.take())
        assertTrue(h.s.log.first().startsWith("← preset "))
    }

    @Test fun indexPushLoadsADifferentPatch() {
        val h = Harness()
        h.push(Commands.PRESET_INDEX, u32(12))
        assertEquals(12, h.s.currentIndex)
        assertEquals(listOf(hex(Commands.loadPatchData(12))), h.pedal.take())
    }

    @Test fun listChangeReloadsNamesAfterAMoment() {
        val h = Harness()
        h.push(Commands.LIST_CHANGED, ByteArray(12))
        assertTrue(h.pedal.sent.isEmpty())
        h.main.advance(200); assertEquals(listOf(hex(Commands.requestPresetList())), h.pedal.take())
    }

    @Test fun sceneAndFirmwareAndGlobalControl() {
        val h = Harness()
        h.push(Commands.SCENE, byteArrayOf(2))
        assertEquals(2, h.s.scene)
        h.push(Commands.FIRMWARE, "V1.4.0".toByteArray() + ByteArray(6))
        assertEquals("V1.4.0", h.s.firmware)
        // 0x00070000: jack type, single, dual x2, ..., patch FS func, global tempo, global BPM (u16)
        h.push(Commands.G_CONTROL shl 16, byteArrayOf(1, 13, 5, 6, 0, 0, 0, 51, 1, 120, 0))
        assertEquals(1, h.s.global.jackType); assertEquals(true, h.s.global.globalTempo); assertEquals(120, h.s.global.globalBpm)
        assertTrue(Commands.G_CONTROL in h.s.global.loaded)
    }

    @Test fun namExportOutsideAnAuditionIsOfferedAsAFile() {
        val h = Harness()
        h.push(Commands.NAM_TOTAL, namExport(4, "Kept", bman()))
        assertEquals(4, h.s.export!!.slot); assertEquals("Kept", h.s.export!!.name)
        h.app.models.clearExport(); assertNull(h.s.export)
    }

    @Test fun importsCheckTheFileFirst() {
        val h = Harness()
        assertNotNull(h.app.models.importIr(0, "x.wav", ByteArray(10)))
        assertNotNull(h.app.models.importNam(0, "x.bman", ByteArray(10)))
        assertTrue(h.pedal.sent.isEmpty())
        assertNull(h.app.models.importNam(3, "Lead.bman", bman()))
        assertEquals(listOf(hex(namImportFrames(3, "Lead.bman", bman()))), h.pedal.take())
        h.main.advance(1500); assertEquals(listOf(hex(Commands.requestNamNames())), h.pedal.take())
    }

    @Test fun renameAndDeleteRefreshTheNames() {
        val h = Harness()
        h.app.models.renameNam(1, "Edge"); h.app.models.deleteTone(2)
        assertEquals(listOf(hex(Commands.renameNam(1, "Edge")), hex(Commands.deleteTone(2))), h.pedal.take())
        h.main.advance(400); assertEquals(listOf(hex(Commands.requestNamNames()), hex(Commands.requestToneNames())), h.pedal.take())
    }

    @Test fun blockNamesUseTheUserModelNames() {
        val h = Harness()
        h.app.core.state.update { it.copy(namNames = List(UserModels.TONE_COUNT) { i -> if (i == 0) "Plexi" else "NAM ${i + 1}" }) }
        assertEquals("Plexi", h.app.models.nameOf(h.s, UserModels.NAM_BASE))
    }

    @Test fun settingsAreSavedAndReadBackOnTheNextStart() {
        val settings = MapSettings()
        val h = Harness(connect = false, settings = settings)
        h.app.settings.setPerBank(5); h.app.settings.fxListView = true; h.app.settings.setLangChoice(LangChoice.PT)
        h.app.tone3000.tone3000ClientId = "  pk_123 "
        val again = Harness(connect = false, settings = settings)
        assertEquals(5, again.s.perBank); assertTrue(again.app.settings.fxListView)
        assertEquals(LangChoice.PT, again.s.langChoice); assertEquals("pk_123", again.app.tone3000.tone3000ClientId)
        again.app.settings.setLangChoice(LangChoice.AUTO)
        com.renatovalentim.amperousb.i18n.I18n.lang = com.renatovalentim.amperousb.i18n.Lang.EN // other tests read English
    }

    @Test fun startDropsTheOldDevicelessCache() {
        val settings = MapSettings().apply { putString(DeviceSession.LEGACY_KEY, "old") }
        Harness(connect = false, settings = settings)
        assertNull(settings.getString(DeviceSession.LEGACY_KEY))
    }

    @Test fun globalDrumAndEq() {
        val h = Harness()
        h.app.settings.setGlobal(Commands.G_IO, 3, 1)
        assertEquals(listOf(hex(Commands.setGlobal(Commands.G_IO, 3, 1))), h.pedal.take()); assertEquals(1, h.s.global.io[2])
        h.app.settings.drumBpm(98); assertEquals(98, h.s.drum.bpm); h.pedal.take()
        h.app.settings.eqReset()
        assertEquals(listOf(hex(Commands.eqReset())), h.pedal.take())
        h.main.advance(300); assertEquals(listOf(hex(Commands.requestGlobal(Commands.G_EQ))), h.pedal.take())
    }

    @Test fun logIsNewestFirstAndCapped() {
        val h = Harness()
        repeat(450) { h.app.session.onLog("line $it") }
        assertEquals(400, h.s.log.size); assertEquals("line 449", h.s.log.first())
        assertTrue(h.app.session.logText("1.0").lines().last() == "line 449")
        h.app.session.clearLog(); assertTrue(h.s.log.isEmpty())
    }

    companion object {
        fun bman(): ByteArray = NamModel.MAGIC.toByteArray() + ByteArray(100)

        /** Reply to a NAM export request: sum16 u16, 0 u16, slot u32, name[20], 1 u32, file. */
        fun namExport(slot: Int, name: String, file: ByteArray): ByteArray {
            val body = ByteBuffer.allocate(4 + ToneCatch.NAME_BYTES + 4 + file.size).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(slot).put(name.toByteArray().copyOf(ToneCatch.NAME_BYTES)).putInt(1).put(file).array()
            val head = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putShort(ToneCatch.sum16(body).toShort()).putShort(0).array()
            return head + body
        }

        /** NAM name list: 30 x 17 bytes, 0xFF = empty slot. */
        fun namNames(vararg used: Pair<Int, String>): ByteArray {
            val d = ByteArray(UserModels.TONE_COUNT * UserModels.TONE_NAME_LEN + UserModels.TONE_COUNT) { 0xFF.toByte() }
            used.forEach { (slot, n) -> n.toByteArray().copyOf(UserModels.TONE_NAME_LEN).copyInto(d, slot * UserModels.TONE_NAME_LEN) }
            return d
        }
    }
}
