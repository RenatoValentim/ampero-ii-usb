package com.renatovalentim.amperousb.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.renatovalentim.amperousb.protocol.AmperoMessage
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.transport.AmperoConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** A parameter the user can control: slot/param as used by the protocol (slot is 0-based). */
data class ParamControl(val slot: Int, val param: Int, val value: Float, val min: Float, val max: Float)

data class UiState(
    val connected: Boolean = false,
    val deviceName: String? = null,
    val currentIndex: Int? = null,
    val names: List<String> = emptyList(),
    val edited: Boolean = false,
    val params: List<ParamControl> = emptyList(),
    val log: List<String> = emptyList(),
)

class AmperoViewModel(app: Application) : AndroidViewModel(app), AmperoConnection.Listener {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private val prefs = app.getSharedPreferences("ampero", Context.MODE_PRIVATE)
    private val connection = AmperoConnection(app, this)

    init {
        val cached = prefs.getString("names", null)?.split('\n')
        if (cached != null && cached.size == Commands.PRESET_COUNT) _state.update { it.copy(names = cached) }
        loadSavedParams()
        connection.start()
    }

    override fun onCleared() {
        connection.stop()
    }

    // ---------------------------------------------------------------- actions

    fun reconnect() = connection.scan()

    fun selectPatch(index: Int) {
        val i = index.mod(Commands.PRESET_COUNT)
        if (connection.send(Commands.selectPatch(i))) {
            _state.update { it.copy(currentIndex = i, edited = false) }
            log("→ patch ${label(i)}")
        }
    }

    fun next() = _state.value.currentIndex?.let { selectPatch(it + 1) } ?: refreshCurrent()
    fun previous() = _state.value.currentIndex?.let { selectPatch(it - 1) } ?: refreshCurrent()

    fun refreshCurrent() {
        connection.send(Commands.requestCurrentIndex())
    }

    fun loadNames() {
        log("Pedindo lista de patches…")
        connection.send(Commands.requestPresetList())
    }

    fun setParam(slot: Int, param: Int, value: Float) {
        connection.send(Commands.setParam(slot, param, value))
        upsertParam(slot, param, value, persist = false)
    }

    fun addParam(slot: Int, param: Int, min: Float, max: Float) {
        _state.update { s ->
            if (s.params.any { it.slot == slot && it.param == param }) s
            else s.copy(params = s.params + ParamControl(slot, param, min, min, max))
        }
        saveParams()
    }

    fun removeParam(slot: Int, param: Int) {
        _state.update { s -> s.copy(params = s.params.filterNot { it.slot == slot && it.param == param }) }
        saveParams()
    }

    fun clearLog() = _state.update { it.copy(log = emptyList()) }

    fun label(index: Int): String {
        val name = _state.value.names.getOrNull(index)
        return "%03d".format(index + 1) + (name?.let { " · $it" } ?: "")
    }

    // ------------------------------------------------------------- listener

    override fun onStatus(connected: Boolean, deviceName: String?) {
        _state.update { it.copy(connected = connected, deviceName = deviceName) }
        if (connected) {
            refreshCurrent()
            if (_state.value.names.isEmpty()) loadNames()
        }
    }

    override fun onMessage(msg: AmperoMessage) {
        when (msg.cmd) {
            Commands.PRESET_INDEX -> if (msg.data.size >= 4) {
                _state.update { it.copy(currentIndex = msg.u32(0)) }
            }
            Commands.PRESET_DATA -> if (msg.data.size >= 4) {
                val idx = msg.u32(0)
                val name = Commands.presetDumpName(msg.data)
                _state.update { s ->
                    val names = if (name != null && s.names.size == Commands.PRESET_COUNT)
                        s.names.toMutableList().also { it[idx.coerceIn(0, Commands.PRESET_COUNT - 1)] = name } else s.names
                    s.copy(currentIndex = idx, names = names, edited = false)
                }
            }
            Commands.PRESET_LIST -> {
                val names = Commands.parsePresetList(msg.data)
                if (names.isNotEmpty()) {
                    prefs.edit().putString("names", names.joinToString("\n")).apply()
                    _state.update { it.copy(names = names) }
                }
            }
            Commands.SLOT_PARAM -> if (msg.data.size >= 8) {
                upsertParam(msg.u16(0), msg.u16(2), msg.f32(4), persist = true)
            }
            Commands.PRESET_CHANGED -> if (msg.data.size >= 4) {
                _state.update { it.copy(edited = msg.u32(0) != 0) }
            }
        }
        if (msg.cmd != Commands.PRESET_LIST) log("← $msg") else log("← lista de patches (${msg.data.size} bytes)")
    }

    override fun onShortMidi(bytes: ByteArray) {
        log("← MIDI " + bytes.joinToString(" ") { "%02X".format(it) })
    }

    override fun onLog(line: String) = log(line)

    // -------------------------------------------------------------- helpers

    /** Knob moved on the pedal (or here): show/update a slider for it. */
    private fun upsertParam(slot: Int, param: Int, value: Float, persist: Boolean) {
        _state.update { s ->
            val existing = s.params.indexOfFirst { it.slot == slot && it.param == param }
            val list = s.params.toMutableList()
            if (existing >= 0) {
                val p = list[existing]
                list[existing] = p.copy(value = value, min = minOf(p.min, value), max = maxOf(p.max, value))
            } else {
                val (mn, mx) = guessRange(value)
                list.add(0, ParamControl(slot, param, value, mn, mx))
            }
            s.copy(params = list)
        }
        if (persist) saveParams()
    }

    private fun guessRange(v: Float): Pair<Float, Float> = when {
        v < 0f -> -20f to 20f // dB-like
        v <= 1f && v == v.toInt().toFloat() -> 0f to 1f // switch
        v <= 100f -> 0f to 100f
        else -> 0f to maxOf(1000f, v)
    }

    private fun saveParams() {
        prefs.edit().putString("params", _state.value.params.joinToString(";") { "${it.slot},${it.param},${it.min},${it.max}" }).apply()
    }

    private fun loadSavedParams() {
        val saved = prefs.getString("params", null) ?: return
        val list = saved.split(';').mapNotNull { e ->
            val p = e.split(',')
            if (p.size == 4) ParamControl(p[0].toInt(), p[1].toInt(), p[2].toFloat(), p[2].toFloat(), p[3].toFloat()) else null
        }
        _state.update { it.copy(params = list) }
    }

    private fun log(line: String) {
        _state.update { it.copy(log = (listOf(line) + it.log).take(300)) }
    }
}
