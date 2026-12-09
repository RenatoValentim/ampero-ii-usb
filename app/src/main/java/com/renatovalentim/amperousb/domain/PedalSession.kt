package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import com.renatovalentim.amperousb.data.Alg
import com.renatovalentim.amperousb.data.AlgCatalog
import com.renatovalentim.amperousb.data.UserModels
import com.renatovalentim.amperousb.protocol.AmperoMessage
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.ExpRange
import com.renatovalentim.amperousb.protocol.FsFunctions
import com.renatovalentim.amperousb.protocol.MidiMsg
import com.renatovalentim.amperousb.protocol.Modules
import com.renatovalentim.amperousb.protocol.PresetDump
import kotlinx.coroutines.flow.update
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Inbound side: connection status and every message from the pedal, folded into the screen state. */
class PedalSession(private val core: AppCore, private val patches: Patches, private val models: UserModelLibrary, private val t3k: Tone3000Flow) : PedalEvents {
    private val _state get() = core.state
    private val main get() = core.main
    private val catalog: AlgCatalog get() = core.catalog
    private val prefs = Prefs(core.settings)
    private val cleared: Boolean get() = core.closed
    private fun send(frames: List<ByteArray>): Boolean = core.send(frames)
    private fun edit(frames: List<ByteArray>): Boolean = core.edit(frames)
    private fun bump() = core.bump()
    private inline fun withPreset(block: (PresetDump) -> Unit) = core.withPreset(block)
    private fun toast(msg: String?) = core.toast(msg)
    private fun log(line: String) = core.log(line)
    private fun label(index: Int): String = core.label(index)
    private fun refreshAll() = patches.refreshAll()
    private fun loadNames() = patches.loadNames()
    private fun requestModelNames() = models.refreshModelNames() // a screen may have asked already
    private fun auditionBackup(e: com.renatovalentim.amperousb.protocol.ModelExport): Boolean = t3k.auditionBackup(e)

    fun clearLog() = _state.update { it.copy(log = emptyList()) }

    /** Whole log as plain text for the clipboard (oldest first, with the app and pedal versions). */
    fun logText(appVersion: String): String = LogExport.text(_state.value.log, appVersion, _state.value.firmware)

    // ------------------------------------------------------------- listener

    /** Pedal whose data is on screen (patch names, user models); another pedal replaces all of it. */
    private var sessionDevice: String? = null

    override fun onStatus(connected: Boolean, deviceName: String?) {
        _state.update { it.copy(connected = connected, deviceName = deviceName) }
        models.forgetNames() // what a pedal said before this (re)connection is not trusted
        if (connected) {
            if (com.renatovalentim.amperousb.data.DeviceSession.isNewDevice(sessionDevice, deviceName)) {
                sessionDevice = deviceName
                val cached = com.renatovalentim.amperousb.data.DeviceSession.cachedNames(
                    prefs.getString(com.renatovalentim.amperousb.data.DeviceSession.namesKey(deviceName), null), Commands.PRESET_COUNT)
                _state.update { it.copy(names = cached, styles = emptyList(), preset = null, currentIndex = null,
                    irNames = emptyList(), toneNames = emptyList(), namNames = emptyList(), presetVersion = it.presetVersion + 1) }
            }
            send(Commands.requestFirmware())
            refreshAll()
            loadNames() // always: the list on screen must be the connected pedal's
            main.postDelayed({
                send(Commands.requestDrum())
                send(Commands.requestGlobal(Commands.G_CONTROL))
                requestModelNames()
            }, 400)
        }
    }

    override fun onMessage(msg: AmperoMessage) {
        val d = msg.data
        fun u8(i: Int) = d[i].toInt() and 0xFF
        fun s8(i: Int) = d[i].toInt()
        when (msg.cmd) {
            Commands.PRESET_INDEX -> if (d.size >= 2) {
                val idx = msg.u16(0)
                _state.update { it.copy(currentIndex = idx) }
                if (_state.value.preset?.index != idx) send(Commands.loadPatchData(idx))
            }
            Commands.PRESET_DATA -> PresetDump.parseOrNull(d)?.let { p ->
                val idx = p.index
                _state.update { s ->
                    val names = if (s.names.size == Commands.PRESET_COUNT && idx in s.names.indices)
                        s.names.toMutableList().also { it[idx] = p.name } else s.names
                    val sel = s.selectedPos?.takeIf { !p.isEmpty(p.slotAt(it)) }
                        ?: (0 until PresetDump.SLOTS).firstOrNull { !p.isEmpty(p.slotAt(it)) }
                    s.copy(currentIndex = idx, names = names, preset = p, edited = false, selectedPos = sel,
                        presetVersion = s.presetVersion + 1)
                }
                send(Commands.requestScene())
            }
            Commands.PRESET_LIST -> {
                val names = Commands.parsePresetList(d)
                if (names.isNotEmpty()) {
                    prefs.edit().putString(com.renatovalentim.amperousb.data.DeviceSession.namesKey(_state.value.deviceName), names.joinToString("\n")).apply()
                    val base = Commands.PRESET_COUNT * (2 + Commands.NAME_LEN + 20 + 50)
                    val styles = if (d.size >= base + Commands.PRESET_COUNT * 10)
                        (0 until Commands.PRESET_COUNT).map { Commands.cString(d, base + it * 10, 10) } else emptyList()
                    _state.update { it.copy(names = names, styles = styles) }
                }
            }
            Commands.SCENE -> if (d.isNotEmpty()) {
                val sc = (if (d.size >= 2) msg.u16(0) else u8(0)).coerceIn(0, PresetDump.SCENES - 1)
                _state.update { it.copy(scene = sc, presetVersion = it.presetVersion + 1) }
            }
            Commands.SLOT_PARAM -> if (d.size >= 8) withPreset { it.setParam(_state.value.scene, msg.u16(0), msg.u16(2), msg.f32(4)) }
            Commands.SLOT_STATES -> if (d.size >= 13) withPreset { p ->
                p.applyStates(u8(0), BooleanArray(PresetDump.SLOTS) { d[1 + it].toInt() != 0 })
            }
            Commands.ALL_SLOT_STATES -> if (d.size >= 48) withPreset { p ->
                for (sc in 0 until PresetDump.SCENES) p.applyStates(sc, BooleanArray(PresetDump.SLOTS) { d[sc * 12 + it].toInt() != 0 })
            }
            Commands.SLOT_ALG -> if (d.size >= 7) withPreset { p ->
                val slot = u8(0)
                p.setSlot(slot, s8(1), msg.u32(2))
                if (s8(1) >= 0) p.setOn(_state.value.scene, slot, d[6].toInt() != 0)
            }
            Commands.CHAIN_ORDER -> if (d.size >= 12) withPreset { it.setOrder(IntArray(12) { i -> u8(i) }) }
            Commands.SLOT_COPY_TO -> if (d.size >= 108) withPreset { p ->
                val slot = msg.u16(0)
                p.setSlot(slot, s8(2), msg.u32(4))
                for (i in 0 until 25) p.setParamAllScenes(slot, i, msg.f32(8 + i * 4))
            }
            Commands.PATCH_VOLUME -> if (d.size >= 4) withPreset { it.setVolume(msg.u16(0), msg.u16(2)) }
            Commands.PATCH_BPM -> if (d.size >= 4) withPreset { if (msg.u16(2) in 40..300) it.setBpm(msg.u16(0), msg.u16(2)) }
            Commands.SCENE_NAME -> if (d.size >= 12) withPreset { it.setSceneName(msg.u32(0), Commands.cString(d, 4, 8)) }
            Commands.QUICK_SET -> if (d.size >= 8) withPreset { it.setQuick(s8(0), s8(1), s8(7)) }
            Commands.EXP_TARGET -> if (d.size >= 9) withPreset { it.setExpTarget(s8(0), s8(1), s8(2), s8(8)) }
            Commands.EXP_RANGE -> if (d.size >= 24) withPreset {
                it.setExpRange(msg.u16(0), msg.u16(2), ExpRange(msg.f32(4), msg.f32(8), msg.f32(12).toInt(), msg.f32(16) == 1f, msg.f32(20)))
            }
            Commands.CTRL_SET -> if (d.size >= 13) withPreset { p -> for (i in 0 until 12) p.setCtrlSlot(u8(0), i, d[1 + i].toInt() == 1) }
            Commands.FS_SET -> if (d.size >= 4) withPreset { p -> for (i in 0 until 4) p.setFootswitch(i, s8(i)) }
            Commands.FS_MIDI -> if (d.size >= 11) withPreset { it.setMidi(msg.u32(0), msg.u32(4), MidiMsg(s8(8), u8(9), u8(10))) }
            Commands.PATCH_MIDI -> if (d.size >= 7) withPreset { it.setMidi(-1, msg.u32(0), MidiMsg(s8(4), u8(5), u8(6))) }
            Commands.ROUTE_INPUT -> if (d.size >= 4) withPreset { it.routing.setInput(msg.u16(0), msg.u16(2)) }
            Commands.ROUTE_OUTPUT -> if (d.size >= 4) withPreset { it.routing.setOutput(msg.u16(0), msg.u16(2)) }
            Commands.ROUTE_STATE -> if (d.size >= 10) withPreset { p ->
                for (c in 0 until 2) { p.routing.setInput(c, msg.u16(c * 2)); p.routing.setOutput(c, msg.u16(4 + c * 2)) }
                p.routing.setSplit(s8(8)); p.routing.setMix(s8(9))
            }
            Commands.ROUTE_SPLIT_NODE -> if (d.size >= 4) withPreset { it.routing.setSplit(msg.u32(0)) }
            Commands.ROUTE_MIX_NODE -> if (d.size >= 4) withPreset { it.routing.setMix(msg.u32(0)) }
            Commands.TEMPLATE_DATA -> if (d.size > 16) withPreset { it.applyTemplate(d.copyOfRange(16, d.size)) }
            Commands.TEMPLATE_LIST -> _state.update { s -> s.copy(userTemplates = (0 until d.size / 12).map { Commands.cString(d, it * 12, 12) }) }
            Commands.PRESET_CHANGED -> if (d.size >= 4) _state.update { it.copy(edited = msg.u32(0) != 0) }
            Commands.LIST_CHANGED -> main.postDelayed({ loadNames() }, 200)
            Commands.FIRMWARE -> _state.update { it.copy(firmware = Commands.cString(d, 0, d.size)) }
            Commands.IR_LIST -> { models.namesArrived(UserModelLibrary.IR); _state.update { s -> s.copy(irNames = Commands.parseIrNames(d)) } }
            Commands.TONE_NAMES -> { models.namesArrived(UserModelLibrary.CLONE); _state.update { s -> s.copy(toneNames = Commands.parseToneNames(d)) } }
            Commands.TONE_TOTAL -> com.renatovalentim.amperousb.protocol.ModelExchange.parse(d, false)?.let { e -> _state.update { it.copy(export = e) } }
            Commands.NAM_TOTAL -> com.renatovalentim.amperousb.protocol.ModelExchange.parse(d, true)?.let { e -> if (!auditionBackup(e)) _state.update { it.copy(export = e) } }
            Commands.NAM_NAMES -> { models.namesArrived(UserModelLibrary.NAM); _state.update { s -> s.copy(namNames = Commands.parseNamNames(d)) } }
            Commands.DRUM -> if (d.size >= 6) _state.update {
                it.copy(drum = DrumState(playing = u8(5) == 1, bpm = msg.u16(2), volume = u8(1), sync = u8(0) == 1, style = u8(4)))
            }
            Commands.DRUM_STATE -> if (d.isNotEmpty()) _state.update { it.copy(drum = it.drum.copy(playing = u8(0) == 1)) }
            Commands.DRUM_BPM -> if (d.size >= 2) _state.update { it.copy(drum = it.drum.copy(bpm = msg.u16(0))) }
            Commands.DRUM_VOLUME -> if (d.isNotEmpty()) _state.update { it.copy(drum = it.drum.copy(volume = u8(0))) }
            Commands.DRUM_SYNC -> if (d.isNotEmpty()) _state.update { it.copy(drum = it.drum.copy(sync = u8(0) == 1)) }
            Commands.DRUM_STYLE -> if (d.isNotEmpty()) _state.update { it.copy(drum = it.drum.copy(style = u8(0))) }
            Commands.EQ_SWITCH -> if (d.size >= 4) _state.update { it.copy(global = it.global.copy(eqOn = msg.u32(0) == 1)) }
            Commands.EQ_OUTPUT -> if (d.size >= 4) _state.update { it.copy(global = it.global.copy(eqOutput = msg.u32(0))) }
            Commands.EQ_VALUE -> if (d.size >= 8) _state.update { s ->
                val i = msg.u32(0)
                s.copy(global = s.global.copy(eq = s.global.eq.copyOf().also { if (i in it.indices) it[i] = msg.f32(4) }))
            }
            else -> handleGlobal(msg)
        }
        log(when (msg.cmd) {
            Commands.PRESET_LIST -> "← lista de patches (${d.size} bytes)"
            Commands.PRESET_DATA -> "← preset ${PresetDump.parseOrNull(d)?.let { "${it.index + 1} ${it.name}" } ?: "?"}"
            else -> "← $msg"
        })
    }

    /** Little-endian number of 1, 2 or 4 bytes (the pedal echoes some settings with fewer bytes). */
    private fun num(d: ByteArray): Int = when {
        d.size >= 4 -> ByteBuffer.wrap(d, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
        d.size >= 2 -> ByteBuffer.wrap(d, 0, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
        else -> d[0].toInt() and 0xFF
    }

    private fun handleGlobal(msg: AmperoMessage) {
        val d = msg.data
        val group = msg.cmd ushr 16
        val field = msg.cmd and 0xFFFF
        if (msg.cmd ushr 24 != 0 || d.isEmpty()) return
        _state.update { s ->
            val g = s.global
            fun merge(a: IntArray): IntArray = a.copyOf().also { arr ->
                if (field == 0) for (i in 0 until minOf(arr.size, d.size)) arr[i] = d[i].toInt()
                else if (field - 1 in arr.indices) arr[field - 1] = d[0].toInt()
            }
            val ng = when (group) {
                Commands.G_IO -> g.copy(io = merge(g.io))
                Commands.G_USB -> g.copy(usb = merge(g.usb))
                Commands.G_MIDI -> g.copy(midi = merge(g.midi))
                Commands.G_DISPLAY -> g.copy(display = merge(g.display))
                Commands.G_CONTROL -> when (field) {
                    0 -> if (d.size >= 11) g.copy(jackType = d[0].toInt(), jackSingle = d[1].toInt(),
                        jackDual = intArrayOf(d[2].toInt(), d[3].toInt()), patchFsFunc = d[7].toInt() and 0xFF,
                        globalTempo = d[8].toInt() == 1,
                        globalBpm = ByteBuffer.wrap(d, 9, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()) else g
                    5 -> g.copy(patchFsFunc = num(d))
                    6 -> g.copy(globalTempo = num(d) == 1)
                    7 -> if (num(d) in 40..300) g.copy(globalBpm = num(d)) else g
                    else -> g
                }
                Commands.G_EQ -> if (field == 0 && d.size >= 148) {
                    val bb = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN)
                    g.copy(eqOn = bb.getFloat(0) == 1f, eq = FloatArray(35) { bb.getFloat(4 + it * 4) },
                        eqOutput = bb.getFloat(144).toInt())
                } else g
                else -> return@update s
            }
            s.copy(global = ng.copy(loaded = ng.loaded + group))
        }
    }

    override fun onShortMidi(bytes: ByteArray) {
        log("← MIDI " + bytes.joinToString(" ") { "%02X".format(it) })
    }

    override fun onLog(line: String) = log(line)
}
