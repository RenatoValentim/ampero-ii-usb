package com.renatovalentim.amperousb.audio

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsbAudioRulesTest {
    private val amperoIn = AudioDev(10, AudioDeviceInfo.TYPE_USB_DEVICE, "Ampero II Audio", true, listOf(2, 8), listOf(44100, 48000))
    private val amperoOut = AudioDev(11, AudioDeviceInfo.TYPE_USB_DEVICE, "Ampero II Audio", false, listOf(2, 8), listOf(48000))
    private val mic = AudioDev(1, AudioDeviceInfo.TYPE_BUILTIN_MIC, "phone", true, listOf(1, 2), listOf())
    private val speaker = AudioDev(2, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "phone", false, listOf(2), listOf())
    private val earpiece = AudioDev(3, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, "phone", false, listOf(1), listOf())
    private val bt = AudioDev(4, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "Buds", false, listOf(2), listOf())

    @Test fun findsTheAmperoInputNotTheMic() {
        assertEquals(amperoIn, UsbAudioRules.amperoInput(listOf(mic, amperoIn, speaker, amperoOut)))
        assertNull(UsbAudioRules.amperoInput(listOf(mic, speaker)))
    }

    @Test fun outputsSkipTheAmperoAndEarpieceAndPutHeadphonesFirst() {
        assertEquals(listOf(bt, speaker), UsbAudioRules.outputs(listOf(speaker, earpiece, amperoOut, bt, mic), amperoIn))
    }

    @Test fun otherPairsNeedTheEightChannelStream() {
        assertEquals(UsbPair.values().toList(), UsbAudioRules.pairs(amperoIn))
        assertEquals(listOf(UsbPair.WET), UsbAudioRules.pairs(amperoIn.copy(channelCounts = listOf(2))))
        assertEquals(listOf(UsbPair.WET), UsbAudioRules.pairs(null))
    }

    @Test fun pairMasksFollowTheManualRouting() {
        assertEquals(0b11, UsbAudioRules.indexMask(UsbPair.WET))          // USB 1/2: chain A + AUX
        assertEquals(0b1100, UsbAudioRules.indexMask(UsbPair.CHAIN_B))    // USB 3/4: chain B
        assertEquals(0b11000000, UsbAudioRules.indexMask(UsbPair.DRY))    // USB 7/8: dry input L/R
    }

    @Test fun outputDelayCountsUnplayedFrames() {
        // 4800 frames written, the stamp heard frame 2400 10 ms ago, 48 kHz: 50 ms queued - 10 ms elapsed
        assertEquals(40.0, UsbAudioRules.outputDelayMs(4800, 2400, 0, 10_000_000, 48000), 1e-6)
    }

    @Test fun monitorIsStoppedWhenTheScreenGoes() {
        // regression guard: the pass-through thread must never outlive the screen (battery, mic in use, leak)
        val ui = java.io.File("src/main/java/com/renatovalentim/amperousb/ui/UsbAudioTest.kt").readText()
        assertTrue(ui.contains("onDispose { monitor?.stop()"))
    }
}
