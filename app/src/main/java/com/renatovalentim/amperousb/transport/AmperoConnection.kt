package com.renatovalentim.amperousb.transport

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.Looper
import com.renatovalentim.amperousb.protocol.AmperoMessage
import com.renatovalentim.amperousb.protocol.MidiStreamParser
import com.renatovalentim.amperousb.protocol.Reassembler

/**
 * USB MIDI link to the Ampero through android.media.midi (works with a plain USB-C cable:
 * the phone becomes USB host automatically; no USB permission needed for class-compliant MIDI).
 */
class AmperoConnection(context: Context, private val listener: Listener) {

    interface Listener {
        fun onStatus(connected: Boolean, deviceName: String?)
        fun onMessage(msg: AmperoMessage)
        fun onShortMidi(bytes: ByteArray)
        fun onLog(line: String)
    }

    private val midiManager: MidiManager = context.getSystemService(MidiManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var device: MidiDevice? = null
    private var sendPort: MidiInputPort? = null
    private var receivePort: MidiOutputPort? = null
    private val reassembler = Reassembler()
    /** Set by [stop]: late MIDI callbacks must not touch the (cleared) listener nor keep ports open. */
    @Volatile private var stopped: Boolean = false

    private val parser = MidiStreamParser(
        onSysex = { sx -> reassembler.feed(sx)?.let { m -> main.post { if (!stopped) listener.onMessage(m) } } },
        onShort = { b -> main.post { if (!stopped) listener.onShortMidi(b) } },
    )

    private val receiver = object : MidiReceiver() {
        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            parser.feed(msg, offset, count)
        }
    }

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(info: MidiDeviceInfo) {
            if (device == null && isAmpero(info)) open(info)
        }

        override fun onDeviceRemoved(info: MidiDeviceInfo) {
            if (device?.info?.id == info.id) {
                close()
                listener.onStatus(false, null)
                listener.onLog(tr("Ampero desconectada"))
            }
        }
    }

    val isConnected: Boolean get() = sendPort != null

    @Suppress("DEPRECATION")
    fun start() {
        stopped = false
        midiManager.registerDeviceCallback(deviceCallback, main)
        scan()
    }

    @Suppress("DEPRECATION")
    fun scan() {
        if (device != null) return
        val all = midiManager.devices
        listener.onLog("Dispositivos MIDI: " + all.joinToString { describe(it) }.ifEmpty { "nenhum" })
        val target = all.firstOrNull { isAmpero(it) }
            ?: all.singleOrNull { it.type == MidiDeviceInfo.TYPE_USB && it.inputPortCount > 0 && it.outputPortCount > 0 }
        if (target != null) open(target) else listener.onStatus(false, null)
    }

    fun stop() {
        stopped = true
        @Suppress("DEPRECATION")
        midiManager.unregisterDeviceCallback(deviceCallback)
        close()
        // pending deliveries hold the listener (the ViewModel): drop them so it can be collected
        main.removeCallbacksAndMessages(null)
    }

    fun send(frames: List<ByteArray>): Boolean {
        val port = sendPort ?: return false
        return try {
            for (f in frames) port.send(f, 0, f.size)
            true
        } catch (e: Exception) {
            listener.onLog(trf("Erro ao enviar: %s", e.message))
            false
        }
    }

    private fun isAmpero(info: MidiDeviceInfo): Boolean {
        val name = describe(info).lowercase()
        val hasPorts = info.inputPortCount > 0 && info.outputPortCount > 0
        return hasPorts && (name.contains("ampero") || name.contains("hotone"))
    }

    private fun describe(info: MidiDeviceInfo): String {
        val p = info.properties
        return listOfNotNull(
            p.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER),
            p.getString(MidiDeviceInfo.PROPERTY_PRODUCT) ?: p.getString(MidiDeviceInfo.PROPERTY_NAME),
        ).joinToString(" ").ifEmpty { "MIDI #${info.id}" }
    }

    private fun open(info: MidiDeviceInfo) {
        listener.onLog(trf("Abrindo %s…", describe(info)))
        midiManager.openDevice(info, { dev ->
            // the device may open after stop(): close it at once, or the ports (and this object) stay alive
            if (stopped) { try { dev?.close() } catch (_: Exception) {}; return@openDevice }
            if (dev == null) {
                listener.onLog(tr("Falha ao abrir o dispositivo"))
                listener.onStatus(false, null)
                return@openDevice
            }
            device = dev
            val inIdx = info.ports.firstOrNull { it.type == MidiDeviceInfo.PortInfo.TYPE_INPUT }?.portNumber ?: 0
            val outIdx = info.ports.firstOrNull { it.type == MidiDeviceInfo.PortInfo.TYPE_OUTPUT }?.portNumber ?: 0
            sendPort = dev.openInputPort(inIdx)
            receivePort = dev.openOutputPort(outIdx)?.also { it.connect(receiver) }
            if (sendPort == null || receivePort == null) {
                listener.onLog(tr("Portas MIDI indisponíveis (outro app usando a Ampero?)"))
                close()
                listener.onStatus(false, null)
            } else {
                listener.onLog(trf("Conectado: %s", describe(info)))
                listener.onStatus(true, describe(info))
            }
        }, main)
    }

    private fun close() {
        try {
            receivePort?.disconnect(receiver)
        } catch (_: Exception) {
        }
        listOf(sendPort, receivePort, device).forEach {
            try {
                it?.close()
            } catch (_: Exception) {
            }
        }
        sendPort = null; receivePort = null; device = null
    }
}
