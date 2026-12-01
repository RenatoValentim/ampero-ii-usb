package com.renatovalentim.amperousb.audio

import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf

/*
 * TEMPORARY (USB audio test): checks whether the phone receives the Ampero's USB audio and plays it on the
 * phone's own output (headphones, Bluetooth). Everything for it lives in this file and in ui/UsbAudioTest.kt,
 * plus the RECORD_AUDIO permission and one button in the My screen, so it can be removed in one go.
 */

/** What the phone reports about one audio device. Plain data so the rules below are testable. */
data class AudioDev(
    val id: Int, val type: Int, val name: String, val isSource: Boolean,
    val channelCounts: List<Int>, val sampleRates: List<Int>,
)

/** Which Ampero USB input pair to listen to (manual: 1/2 = chain A + AUX processed, 7/8 = dry input). */
enum class UsbPair(val label: String, val firstChannel: Int) { WET("USB 1/2", 0), CHAIN_B("USB 3/4", 2), DRY("USB 7/8", 6) }

object UsbAudioRules {
    val USB_TYPES: Set<Int> = setOf(AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY)

    fun typeName(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> tr("Alto-falante")
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> tr("Auricular")
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> tr("Microfone")
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> tr("Fone com fio")
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> tr("Fone com fio (mic)")
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> tr("Bluetooth (chamada)")
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB"
        AudioDeviceInfo.TYPE_USB_HEADSET -> tr("Fone USB")
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> tr("Acessório USB")
        26 -> "Bluetooth LE" // TYPE_BLE_HEADSET (API 31)
        else -> trf("Tipo %d", type)
    }

    /** The Ampero's USB input: a USB source, the one with the most channels (it offers 8). */
    fun amperoInput(devs: List<AudioDev>): AudioDev? =
        devs.filter { it.isSource && it.type in USB_TYPES }.maxByOrNull { it.channelCounts.maxOrNull() ?: 2 }

    /** Where the phone can play: every output except the Ampero itself; Bluetooth / wired first. */
    fun outputs(devs: List<AudioDev>, ampero: AudioDev?): List<AudioDev> =
        devs.filter { !it.isSource && it.type != AudioDeviceInfo.TYPE_BUILTIN_EARPIECE && it.type != AudioDeviceInfo.TYPE_BLUETOOTH_SCO &&
            !(ampero != null && it.type in USB_TYPES && it.name == ampero.name) }
            .sortedBy { if (it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) 1 else 0 }

    /** Pairs this input can give: 3/4 and 7/8 need the 8-channel stream. */
    fun pairs(input: AudioDev?): List<UsbPair> {
        val max = input?.channelCounts?.maxOrNull() ?: 2
        return UsbPair.values().filter { it.firstChannel + 2 <= maxOf(max, 2) }
    }

    /** Channel index mask for the pair (bits = device channels). */
    fun indexMask(pair: UsbPair): Int = 0b11 shl pair.firstChannel

    /** Output delay in ms from a play timestamp: frames written but not heard yet, plus time since the stamp. */
    fun outputDelayMs(framesWritten: Long, stampFrame: Long, stampNanos: Long, nowNanos: Long, rate: Int): Double =
        (framesWritten - stampFrame) * 1000.0 / rate - (nowNanos - stampNanos) / 1e6

    fun describe(d: AudioDev): String =
        "${typeName(d.type)} · ${d.name} · ${tr("canais")} ${d.channelCounts.ifEmpty { listOf(0) }.joinToString("/")} · " +
            "${d.sampleRates.ifEmpty { listOf(0) }.joinToString("/") { if (it == 0) tr("qualquer") else "${it / 1000.0}k" }} Hz"
}

fun AudioDeviceInfo.toDev(): AudioDev = AudioDev(id, type, productName?.toString().orEmpty(), isSource, channelCounts.toList(), sampleRates.toList())

/**
 * Pass-through Ampero USB input → chosen phone output on a plain thread (AudioRecord → AudioTrack, low latency).
 * [onStats] gets the input peak (0..1) and the output delay estimate; [onError] a message. Stop with [stop].
 */
class UsbMonitor(
    private val input: AudioDeviceInfo, private val output: AudioDeviceInfo, private val pair: UsbPair,
    private val onStats: (peak: Float, delayMs: Double) -> Unit, private val onError: (String) -> Unit,
) {
    @Volatile private var running = false
    private var thread: Thread? = null

    @android.annotation.SuppressLint("MissingPermission") // asked by the screen before starting
    fun start() {
        running = true
        thread = Thread({ loop() }, "usb-monitor").apply { priority = Thread.MAX_PRIORITY; start() }
    }

    fun stop() { running = false; thread?.join(500); thread = null }

    @android.annotation.SuppressLint("MissingPermission")
    private fun loop() {
        val rate = input.sampleRates.firstOrNull { it == 48000 } ?: input.sampleRates.maxOrNull()?.takeIf { it > 0 } ?: 48000
        val inFormat = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).apply {
            if (pair == UsbPair.WET) setChannelMask(AudioFormat.CHANNEL_IN_STEREO) else setChannelIndexMask(UsbAudioRules.indexMask(pair))
        }.build()
        val source = if (Build.VERSION.SDK_INT >= 29) MediaRecorder.AudioSource.VOICE_PERFORMANCE else MediaRecorder.AudioSource.UNPROCESSED
        val minIn = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(1024)
        var rec: AudioRecord? = null
        var track: AudioTrack? = null
        try {
            rec = AudioRecord.Builder().setAudioSource(source).setAudioFormat(inFormat).setBufferSizeInBytes(minIn * 2).build()
            if (rec.state != AudioRecord.STATE_INITIALIZED) { onError(tr("A entrada USB não abriu")); return }
            rec.setPreferredDevice(input)
            val minOut = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            track = AudioTrack.Builder()
                .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(minOut).setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setTransferMode(AudioTrack.MODE_STREAM).build()
            track.setPreferredDevice(output)
            rec.startRecording(); track.play()
            val buf = ShortArray(256 * 2) // 256 frames ≈ 5 ms at 48 kHz
            var written = 0L
            val stamp = AudioTimestamp()
            var lastReport = 0L
            var peak = 0f
            while (running) {
                val n = rec.read(buf, 0, buf.size)
                if (n < 0) { onError(trf("Leitura USB falhou (%d)", n)); break }
                for (i in 0 until n) { val v = Math.abs(buf[i].toInt()) / 32768f; if (v > peak) peak = v }
                track.write(buf, 0, n)
                written += n / 2
                val now = System.nanoTime()
                if (now - lastReport > 200_000_000L) {
                    val delay = if (track.getTimestamp(stamp)) UsbAudioRules.outputDelayMs(written, stamp.framePosition, stamp.nanoTime, now, rate) else Double.NaN
                    onStats(peak, delay + n / 2 * 1000.0 / rate)
                    peak = 0f; lastReport = now
                }
            }
        } catch (e: Exception) {
            onError(e.javaClass.simpleName + ": " + e.message.orEmpty())
        } finally {
            runCatching { rec?.stop() }; rec?.release()
            runCatching { track?.stop() }; track?.release()
        }
    }
}

fun audioDevices(am: AudioManager): Pair<List<AudioDeviceInfo>, List<AudioDev>> {
    val all = am.getDevices(AudioManager.GET_DEVICES_INPUTS).toList() + am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
    return all to all.map { it.toDev() }
}
