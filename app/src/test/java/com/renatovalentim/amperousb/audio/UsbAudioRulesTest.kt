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

class LatencyMeasureTest {
    private val rate = 48000
    private fun ns(ms: Double) = (ms * 1e6).toLong()

    /** Silence, then a burst at [atMs], fed in 256-frame blocks like the real loop. */
    private fun attacks(atMs: List<Int>, totalMs: Int, channels: Int, noise: Int = 30): List<Long> {
        val det = OnsetDetector(rate)
        val frames = totalMs * rate / 1000
        val out = ArrayList<Long>()
        var f = 0
        val rnd = java.util.Random(1)
        while (f < frames) {
            val n = minOf(256, frames - f)
            val buf = ShortArray(n * channels)
            for (i in 0 until n) {
                val ms = (f + i) * 1000 / rate
                val loud = atMs.any { ms in it until it + 80 }
                val v = if (loud) 12000 else rnd.nextInt(noise * 2) - noise
                for (c in 0 until channels) buf[i * channels + c] = v.toShort()
            }
            out += det.feed(buf, buf.size, channels, f * 1_000_000_000L / rate)
            f += n
        }
        return out
    }

    @Test fun onsetFoundOncePerNoteAtTheAttack() {
        val found = attacks(listOf(500, 1500), 2500, 2)
        assertEquals(2, found.size)
        assertEquals(500.0, found[0] / 1e6, 1.0)
        assertEquals(1500.0, found[1] / 1e6, 1.0)
    }

    @Test fun pairerMeasuresUsbToMic() {
        val p = LatencyPairer()
        p.usbOnset(ns(1000.0))
        assertEquals(230.0, p.micOnset(ns(1230.0))!!, 1e-6) // Bluetooth-like delay
        p.usbOnset(ns(3000.0))
        assertEquals(250.0, p.micOnset(ns(3250.0))!!, 1e-6)
        assertEquals(2, p.count())
    }

    @Test fun micSoundWithoutANoteIsIgnored() {
        val p = LatencyPairer()
        assertNull(p.micOnset(ns(500.0)))           // room noise, no note sent
        p.usbOnset(ns(1000.0))
        assertNull(p.micOnset(ns(1005.0)))          // too soon to be the same note
        assertNull(p.micOnset(ns(2500.0)))          // too late (> 800 ms)
        assertEquals(0, p.count())
    }

    @Test fun medianIgnoresOneOddMeasure() {
        val p = LatencyPairer()
        listOf(220.0, 230.0, 600.0, 225.0, 228.0).forEachIndexed { i, d ->
            val t = 10_000.0 * (i + 1); p.usbOnset(ns(t)); p.micOnset(ns(t + d))
        }
        assertEquals(228.0, p.median()!!, 1e-6)
    }
}

class ClickTest {
    @Test fun clickIsShortAndFaded() {
        val c = UsbAudioRules.click(48000)
        assertEquals(288, c.size)                          // 6 ms
        assertTrue(Math.abs(c[0].toInt()) < 2000)          // fades in: no pop
        assertTrue(c.maxOf { Math.abs(it.toInt()) } > 10000) // loud enough for the mic
    }

    @Test fun mixAddsToBothChannelsAndClips() {
        val buf = ShortArray(8) { 32000 }
        UsbAudioRules.mixClick(buf, 8, shortArrayOf(1000, -1000))
        assertEquals(listOf<Short>(32767, 32767, 31000, 31000, 32000, 32000, 32000, 32000), buf.toList())
    }

    @Test fun clickDetectedByTheMicDetector() {
        // the earbud click as the mic would hear it, 300 ms after it was sent
        val rate = 48000
        val det = OnsetDetector(rate, minLevel = 0.01f)
        val mic = ShortArray(rate) // 1 s of silence
        UsbAudioRules.click(rate).forEachIndexed { i, v -> mic[rate * 3 / 10 + i] = (v / 4).toShort() }
        val found = det.feed(mic, mic.size, 1, 0)
        assertEquals(1, found.size)
        assertEquals(300.0, found[0] / 1e6, 1.0)
    }
}
