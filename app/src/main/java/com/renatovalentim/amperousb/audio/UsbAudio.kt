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

    /** 6 ms 2 kHz burst with a fade, loud enough for the mic, short enough not to bother. */
    fun click(rate: Int): ShortArray {
        val n = rate * 6 / 1000
        return ShortArray(n) { i ->
            val env = minOf(1.0, minOf(i, n - i) / (n * 0.15))
            (Math.sin(2 * Math.PI * 2000 * i / rate) * env * 16000).toInt().toShort()
        }
    }

    /** Adds the click to the start of an interleaved stereo block (clipped to 16 bits). */
    fun mixClick(buf: ShortArray, count: Int, click: ShortArray) {
        val frames = minOf(count / 2, click.size)
        for (f in 0 until frames) for (c in 0..1) {
            val i = f * 2 + c
            buf[i] = (buf[i] + click[f]).coerceIn(-32768, 32767).toShort()
        }
    }

    fun describe(d: AudioDev): String =
        "${typeName(d.type)} · ${d.name} · ${tr("canais")} ${d.channelCounts.ifEmpty { listOf(0) }.joinToString("/")} · " +
            "${d.sampleRates.ifEmpty { listOf(0) }.joinToString("/") { if (it == 0) tr("qualquer") else "${it / 1000.0}k" }} Hz"
}

/**
 * Finds note attacks in a stream: the level jumps well above the recent noise floor after a quiet gap.
 * Fed block by block with the capture time of the block's first frame; returns attack times (ns).
 */
class OnsetDetector(private val rate: Int, private val minLevel: Float = 0.02f, private val ratio: Float = 8f,
                    private val quietMs: Int = 250) {
    private var floor = 0.001f
    private var lastAboveNs = Long.MIN_VALUE / 2

    /** [samples]: interleaved 16-bit, [channels] per frame; [firstFrameNs]: capture time of frame 0. */
    fun feed(samples: ShortArray, count: Int, channels: Int, firstFrameNs: Long): List<Long> {
        val out = ArrayList<Long>(1)
        val frames = count / channels
        val quietNs = quietMs * 1_000_000L
        for (f in 0 until frames) {
            var v = 0f
            for (c in 0 until channels) v = maxOf(v, Math.abs(samples[f * channels + c].toInt()) / 32768f)
            val t = firstFrameNs + f * 1_000_000_000L / rate
            val threshold = maxOf(minLevel, floor * ratio)
            if (v >= threshold) {
                if (t - lastAboveNs > quietNs) out.add(t) // attack after silence
                lastAboveNs = t
            } else if (t - lastAboveNs > quietNs) {
                floor = floor * 0.999f + v * 0.001f // floor follows only the quiet parts
            }
        }
        return out
    }
}

/** Pairs each USB attack with the first mic attack 15..800 ms later; keeps the last measurements. */
class LatencyPairer(private val keep: Int = 9) {
    private val usb = ArrayDeque<Long>()
    private val results = ArrayDeque<Double>()

    @Synchronized fun usbOnset(t: Long) { usb.addLast(t); while (usb.size > 8) usb.removeFirst() }

    /** Returns the new measurement in ms, or null when the mic attack matches no note. */
    @Synchronized fun micOnset(t: Long): Double? {
        while (usb.isNotEmpty() && t - usb.first() > MAX_NS) usb.removeFirst()
        val note = usb.firstOrNull { t - it in MIN_NS..MAX_NS } ?: return null
        while (usb.isNotEmpty() && usb.first() <= note) usb.removeFirst()
        val ms = (t - note) / 1e6
        results.addLast(ms); while (results.size > keep) results.removeFirst()
        return ms
    }

    @Synchronized fun median(): Double? = results.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }
    @Synchronized fun count(): Int = results.size

    companion object { const val MIN_NS: Long = 15_000_000; const val MAX_NS: Long = 800_000_000 }
}

/** Capture time of frames from an AudioRecord timestamp; falls back to "now minus what was buffered". */
internal class CaptureClock(private val rate: Int) {
    private val ts = AudioTimestamp()
    var exact = false; private set

    fun firstFrameNs(rec: AudioRecord, framesBefore: Long, framesInBlock: Int): Long {
        if (Build.VERSION.SDK_INT >= 24 && rec.getTimestamp(ts, AudioTimestamp.TIMEBASE_MONOTONIC) == AudioRecord.SUCCESS) {
            exact = true
            return ts.nanoTime + (framesBefore - ts.framePosition) * 1_000_000_000L / rate
        }
        exact = false
        return System.nanoTime() - framesInBlock * 1_000_000_000L / rate
    }
}

fun AudioDeviceInfo.toDev(): AudioDev = AudioDev(id, type, productName?.toString().orEmpty(), isSource, channelCounts.toList(), sampleRates.toList())

/**
 * Where the pass-through delay goes: [inputMs] how old a USB block is when the app reads it, [appQueueMs] what
 * the app wrote but the player has not taken yet, [outputMs] from the player to the sound (mixer, Bluetooth as
 * far as the phone reports it). The real total is measured with the mic click.
 */
data class MonitorStats(val peak: Float, val inputMs: Double, val appQueueMs: Double, val outputMs: Double)

/**
 * Pass-through Ampero USB input → chosen phone output on a plain thread (AudioRecord → AudioTrack, low latency).
 * [onStats] gets the input peak (0..1) and the output delay estimate; [onError] a message. Stop with [stop].
 */
class UsbMonitor(
    private val input: AudioDeviceInfo, private val output: AudioDeviceInfo, private val pair: UsbPair,
    private val onStats: (MonitorStats) -> Unit, private val onError: (String) -> Unit,
    /** Phone's own mic for the total delay (headphone held against it); null = no measuring. */
    private val mic: AudioDeviceInfo? = null,
    /** New total delay in ms, the median so far, the count, and whether capture times were exact. */
    private val onMeasure: (last: Double, median: Double, count: Int, exact: Boolean) -> Unit = { _, _, _, _ -> },
) {
    @Volatile private var running = false
    private var thread: Thread? = null
    private var micThread: Thread? = null
    private val pairer = LatencyPairer()

    companion object { const val CLICK_EVERY_NS: Long = 1_500_000_000L }

    @android.annotation.SuppressLint("MissingPermission") // asked by the screen before starting
    fun start() {
        running = true
        thread = Thread({ loop() }, "usb-monitor").apply { priority = Thread.MAX_PRIORITY; start() }
        if (mic != null) micThread = Thread({ micLoop(mic) }, "usb-monitor-mic").apply { start() }
    }

    fun stop() { running = false; thread?.join(500); micThread?.join(500); thread = null; micThread = null }

    /** Reads the phone mic (no echo cancelling / gain, which would hide the click) and pairs its attacks. */
    @android.annotation.SuppressLint("MissingPermission")
    private fun micLoop(dev: AudioDeviceInfo) {
        val rate = 48000
        val src = if (Build.VERSION.SDK_INT >= 24) MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.VOICE_RECOGNITION
        var rec: AudioRecord? = null
        try {
            val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(1024)
            fun open(source: Int) = AudioRecord.Builder().setAudioSource(source).setBufferSizeInBytes(min * 2)
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()).build()
            val r: AudioRecord = runCatching { open(src) }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                ?: open(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            rec = r
            if (r.state != AudioRecord.STATE_INITIALIZED) { onError(tr("O microfone do celular não abriu")); return }
            r.setPreferredDevice(dev) // the phone's mic, not the Bluetooth headset's
            r.startRecording()
            val clock = CaptureClock(rate)
            val det = OnsetDetector(rate, minLevel = 0.01f)
            val buf = ShortArray(256)
            var frames = 0L
            while (running) {
                val n = r.read(buf, 0, buf.size)
                if (n < 0) { onError(trf("Leitura do microfone falhou (%d)", n)); break }
                val t0 = clock.firstFrameNs(r, frames, n)
                frames += n
                for (t in det.feed(buf, n, 1, t0)) pairer.micOnset(t)?.let { onMeasure(it, pairer.median() ?: it, pairer.count(), clock.exact) }
            }
        } catch (e: Exception) {
            onError(e.javaClass.simpleName + ": " + e.message.orEmpty())
        } finally {
            runCatching { rec?.stop() }; rec?.release()
        }
    }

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
            val clock = CaptureClock(rate)
            var frames = 0L
            var inputLag = 0.0
            var nextClick = System.nanoTime() + 1_000_000_000L
            val click = UsbAudioRules.click(rate)
            while (running) {
                val n = rec.read(buf, 0, buf.size)
                if (n < 0) { onError(trf("Leitura USB falhou (%d)", n)); break }
                val t0 = clock.firstFrameNs(rec, frames, n / 2)
                frames += n / 2
                val now = System.nanoTime()
                // how old the block already is when it reaches the app (input side of the delay)
                if (clock.exact) inputLag = (now - t0) / 1e6
                for (i in 0 until n) { val v = Math.abs(buf[i].toInt()) / 32768f; if (v > peak) peak = v }
                if (mic != null && now >= nextClick) {
                    // measuring: a short click is mixed in; the mic hears it through the headphone
                    UsbAudioRules.mixClick(buf, n, click)
                    pairer.usbOnset(t0)
                    nextClick = now + CLICK_EVERY_NS
                }
                track.write(buf, 0, n)
                written += n / 2
                if (now - lastReport > 200_000_000L) {
                    val queued = (written - (track.playbackHeadPosition.toLong() and 0xFFFFFFFFL)) * 1000.0 / rate
                    val out = if (track.getTimestamp(stamp)) UsbAudioRules.outputDelayMs(written, stamp.framePosition, stamp.nanoTime, now, rate) else Double.NaN
                    onStats(MonitorStats(peak, inputLag, queued, out))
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
