package com.renatovalentim.amperousb.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.renatovalentim.amperousb.data.Alg
import com.renatovalentim.amperousb.data.AlgCatalog
import com.renatovalentim.amperousb.protocol.AmperoMessage
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.PresetDump
import com.renatovalentim.amperousb.transport.AmperoConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** One block of the signal chain as shown on screen. */
data class SlotView(
    val slot: Int,
    val code: Int,
    val module: String,
    val alg: Alg?,
    val on: Boolean,
) {
    val empty: Boolean get() = code == -1
}

data class DrumState(
    val playing: Boolean = false,
    val bpm: Int = 120,
    val volume: Int = 30,
    val sync: Boolean = false,
    val style: Int = 0,
)

data class UiState(
    val connected: Boolean = false,
    val deviceName: String? = null,
    val currentIndex: Int? = null,
    val names: List<String> = emptyList(),
    val edited: Boolean = false,
    val preset: PresetDump? = null,
    val presetVersion: Int = 0, // bumps whenever the preset content changes
    val scene: Int = 0,
    val selectedSlot: Int? = null,
    val log: List<String> = emptyList(),
    val perBank: Int = 4,
    val drum: DrumState = DrumState(),
) {
    val currentName: String? get() = preset?.name ?: currentIndex?.let { names.getOrNull(it) }

    fun slots(catalog: AlgCatalog): List<SlotView> {
        val p = preset ?: return emptyList()
        return (0 until PresetDump.SLOTS).map { s ->
            val code = p.slotCode(s)
            SlotView(s, code, if (code == -1) "" else catalog.moduleOf(code), catalog[code], p.isOn(scene, s))
        }
    }
}

class AmperoViewModel(app: Application) : AndroidViewModel(app), AmperoConnection.Listener {

    val catalog: AlgCatalog = AlgCatalog.load(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private val prefs = app.getSharedPreferences("ampero", Context.MODE_PRIVATE)
    private val connection = AmperoConnection(app, this)
    private var slotStatesTail: ByteArray? = null

    init {
        val cached = prefs.getString("names", null)?.split('\n')
        if (cached != null && cached.size == Commands.PRESET_COUNT) _state.update { it.copy(names = cached) }
        _state.update { it.copy(perBank = prefs.getInt("perBank", 4)) }
        connection.start()
    }

    override fun onCleared() = connection.stop()

    // ---------------------------------------------------------------- actions

    fun reconnect() = connection.scan()

    /** Loads the patch on the pedal; the pedal answers with the full preset. */
    fun selectPatch(index: Int) {
        val i = index.mod(Commands.PRESET_COUNT)
        if (connection.send(Commands.loadPatchData(i))) {
            _state.update { it.copy(currentIndex = i, edited = false) }
            log("→ patch ${label(i)}")
        }
    }

    fun next() = _state.value.currentIndex?.let { selectPatch(it + 1) } ?: refreshAll()
    fun previous() = _state.value.currentIndex?.let { selectPatch(it - 1) } ?: refreshAll()

    fun refreshAll() {
        connection.send(Commands.requestCurrentIndex())
        connection.send(Commands.requestScene())
    }

    fun loadNames() {
        log("Pedindo lista de patches…")
        connection.send(Commands.requestPresetList())
    }

    fun selectSlot(slot: Int?) = _state.update { it.copy(selectedSlot = slot) }

    fun selectScene(scene: Int) {
        if (connection.send(Commands.selectScene(scene))) {
            _state.update { it.copy(scene = scene, presetVersion = it.presetVersion + 1) }
            log("→ cena ${scene + 1}")
        }
    }

    fun toggleSlot(slot: Int) {
        val s = _state.value
        val p = s.preset ?: return
        if (p.isEmpty(slot)) return
        val states = p.states(s.scene)
        states[slot] = !states[slot]
        if (connection.send(Commands.setSlotStates(s.scene, states, slotStatesTail))) {
            p.setStates(s.scene, states)
            _state.update { it.copy(presetVersion = it.presetVersion + 1) }
            log("→ bloco ${slot + 1} ${if (states[slot]) "ligado" else "desligado"}")
        }
    }

    fun setParam(slot: Int, id: Int, value: Float) {
        val s = _state.value
        if (connection.send(Commands.setParam(slot, id, value))) {
            s.preset?.setParam(s.scene, slot, id, value)
            _state.update { it.copy(presetVersion = it.presetVersion + 1) }
        }
    }

    /** Experimental: put another effect model in a slot (edit buffer only, not saved). */
    fun changeAlg(slot: Int, code: Int) {
        if (connection.send(Commands.changeAlg(slot, code))) {
            log("→ bloco ${slot + 1}: ${catalog[code]?.name ?: "0x%08X".format(code)}")
            // mirror locally (the pedal resets the new model to its defaults)
            _state.value.preset?.let { p ->
                p.setSlotCode(slot, code)
                catalog[code]?.widgets?.forEach { w -> for (sc in 0 until PresetDump.SCENES) p.setParam(sc, slot, w.id, w.default) }
            }
            _state.update { it.copy(presetVersion = it.presetVersion + 1, selectedSlot = slot) }
        }
    }

    fun setPerBank(n: Int) {
        prefs.edit().putInt("perBank", n).apply()
        _state.update { it.copy(perBank = n) }
    }

    // drum machine (experimental)
    fun drumPlay(play: Boolean) = drum(Commands.DRUM_STATE, if (play) 1 else 0) { it.copy(playing = play) }
    fun drumBpm(v: Int) = drum(Commands.DRUM_BPM, v) { it.copy(bpm = v) }
    fun drumVolume(v: Int) = drum(Commands.DRUM_VOLUME, v) { it.copy(volume = v) }
    fun drumSync(on: Boolean) = drum(Commands.DRUM_SYNC, if (on) 1 else 0) { it.copy(sync = on) }
    fun drumStyle(i: Int) = drum(Commands.DRUM_STYLE, i) { it.copy(style = i) }
    fun drumRefresh() = connection.send(Commands.requestDrum())

    private fun drum(cmd: Int, value: Int, upd: (DrumState) -> DrumState) {
        if (connection.send(Commands.drum(cmd, value))) {
            _state.update { it.copy(drum = upd(it.drum)) }
            log("→ drum ${Commands.name(cmd)} = $value")
        }
    }

    fun clearLog() = _state.update { it.copy(log = emptyList()) }

    fun label(index: Int): String {
        val name = _state.value.names.getOrNull(index)
        return patchLabel(index, _state.value.perBank) + (name?.let { " · $it" } ?: "")
    }

    // ------------------------------------------------------------- listener

    override fun onStatus(connected: Boolean, deviceName: String?) {
        _state.update { it.copy(connected = connected, deviceName = deviceName) }
        if (connected) {
            refreshAll()
            if (_state.value.names.isEmpty()) loadNames()
        }
    }

    override fun onMessage(msg: AmperoMessage) {
        when (msg.cmd) {
            Commands.PRESET_INDEX -> if (msg.data.size >= 4) {
                val idx = msg.u32(0)
                val known = _state.value.preset?.index
                _state.update { it.copy(currentIndex = idx) }
                if (known != idx) connection.send(Commands.loadPatchData(idx)) // same patch: just fetch it
            }
            Commands.PRESET_DATA -> PresetDump.parseOrNull(msg.data)?.let { p ->
                val idx = p.index
                _state.update { s ->
                    val names = if (s.names.size == Commands.PRESET_COUNT && idx in s.names.indices)
                        s.names.toMutableList().also { it[idx] = p.name } else s.names
                    val sel = s.selectedSlot?.takeIf { !p.isEmpty(it) } ?: (0 until PresetDump.SLOTS).firstOrNull { !p.isEmpty(it) }
                    s.copy(currentIndex = idx, names = names, preset = p, edited = false,
                        selectedSlot = sel, presetVersion = s.presetVersion + 1)
                }
            }
            Commands.PRESET_LIST -> {
                val names = Commands.parsePresetList(msg.data)
                if (names.isNotEmpty()) {
                    prefs.edit().putString("names", names.joinToString("\n")).apply()
                    _state.update { it.copy(names = names) }
                }
            }
            Commands.SCENE -> if (msg.data.size >= 4) {
                _state.update { it.copy(scene = msg.u32(0).coerceIn(0, PresetDump.SCENES - 1), presetVersion = it.presetVersion + 1) }
            }
            Commands.SLOT_PARAM -> if (msg.data.size >= 8) {
                val s = _state.value
                s.preset?.setParam(s.scene, msg.u16(0), msg.u16(2), msg.f32(4))
                _state.update { it.copy(presetVersion = it.presetVersion + 1) }
            }
            Commands.SLOT_STATES -> if (msg.data.size >= 13) {
                val scene = (msg.data[0].toInt() and 0xFF).coerceIn(0, PresetDump.SCENES - 1)
                slotStatesTail = msg.data.copyOfRange(13, msg.data.size)
                _state.value.preset?.setStates(scene, BooleanArray(PresetDump.SLOTS) { msg.data[1 + it].toInt() != 0 })
                _state.update { it.copy(presetVersion = it.presetVersion + 1) }
            }
            Commands.ALL_SLOT_STATES -> if (msg.data.size >= PresetDump.SCENES * PresetDump.SLOTS) {
                val p = _state.value.preset
                for (sc in 0 until PresetDump.SCENES) {
                    p?.setStates(sc, BooleanArray(PresetDump.SLOTS) { msg.data[sc * PresetDump.SLOTS + it].toInt() != 0 })
                }
                _state.update { it.copy(presetVersion = it.presetVersion + 1) }
            }
            Commands.PRESET_CHANGED -> if (msg.data.size >= 4) {
                _state.update { it.copy(edited = msg.u32(0) != 0) }
            }
        }
        log(
            when (msg.cmd) {
                Commands.PRESET_LIST -> "← lista de patches (${msg.data.size} bytes)"
                Commands.PRESET_DATA -> "← preset ${PresetDump.parseOrNull(msg.data)?.let { "${it.index + 1} ${it.name}" } ?: "?"}"
                else -> "← $msg"
            }
        )
    }

    override fun onShortMidi(bytes: ByteArray) {
        log("← MIDI " + bytes.joinToString(" ") { "%02X".format(it) })
    }

    override fun onLog(line: String) = log(line)

    private fun log(line: String) {
        _state.update { it.copy(log = (listOf(line) + it.log).take(400)) }
    }
}
