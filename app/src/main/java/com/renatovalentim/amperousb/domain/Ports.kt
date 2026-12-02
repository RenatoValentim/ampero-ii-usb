package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.data.AlgCatalog
import com.renatovalentim.amperousb.protocol.AmperoMessage
import com.renatovalentim.amperousb.protocol.PresetDump
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/*
 * Ports of the app core (hexagonal / ports and adapters). The core (this package) is plain Kotlin: it only
 * talks to the outside through these interfaces. Android adapters live in ui/ (ViewModel wiring) and
 * transport/ (USB MIDI); tests plug in fakes and run every flow without a pedal, a phone or a clock.
 */

/** Outbound: the pedal. [send] returns false when it is not connected. */
interface PedalPort {
    fun send(frames: List<ByteArray>): Boolean
    fun scan()
}

/** Inbound: what the pedal connection reports (the core implements it, the USB adapter calls it). */
interface PedalEvents {
    fun onStatus(connected: Boolean, deviceName: String?)
    fun onMessage(msg: AmperoMessage)
    fun onShortMidi(bytes: ByteArray)
    fun onLog(line: String)
}

/** Runs work on the UI thread, now or later (Android: a main-thread Handler). Same shape as Handler. */
interface Scheduler {
    fun post(action: () -> Unit)
    fun postDelayed(action: () -> Unit, delayMs: Long)
    /** Drops everything still pending (nothing may run after the app core is closed). */
    fun cancelAll()
}

/** Runs slow work (network, conversion) off the UI thread. */
interface Worker {
    fun run(name: String, daemon: Boolean, block: () -> Unit)
}

/** Small persistent key/value settings (Android: SharedPreferences). */
interface Settings {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun getInt(key: String, default: Int): Int
    fun putInt(key: String, value: Int)
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun remove(vararg keys: String)
}

/**
 * What every use case shares: the screen state, the pedal and the infrastructure ports.
 * [edit] is a change made in the editor: sent when connected, applied only on screen otherwise.
 */
class AppCore(
    val pedal: PedalPort,
    val main: Scheduler,
    val worker: Worker,
    val settings: Settings,
    val catalog: AlgCatalog,
    val now: () -> Long = System::currentTimeMillis,
) {
    val state: MutableStateFlow<UiState> = MutableStateFlow(UiState())

    /** True after [close]: background work must not post back into a closed core. */
    @Volatile var closed: Boolean = false
        private set

    fun close() {
        closed = true
        main.cancelAll()
    }

    fun send(frames: List<ByteArray>): Boolean = pedal.send(frames)

    /**
     * A change the user makes in the editor: sent to the pedal when connected, applied only on screen
     * otherwise (like the Stage app, everything can be explored without the pedal). Things that only
     * exist on the pedal (patch list, save, models, factory reset) keep using [send].
     */
    fun edit(frames: List<ByteArray>): Boolean = if (state.value.connected) send(frames) else true

    fun bump() = state.update { it.copy(presetVersion = it.presetVersion + 1) }

    inline fun withPreset(block: (PresetDump) -> Unit) { state.value.preset?.let { block(it); bump() } }

    fun toast(msg: String?): Unit = state.update { it.copy(toast = msg) }

    fun log(line: String) {
        state.update { it.copy(log = (listOf(line) + it.log).take(400)) }
    }

    fun label(index: Int): String {
        val name = state.value.names.getOrNull(index)
        return patchLabel(index, state.value.perBank) + (name?.let { " · $it" } ?: "")
    }
}

/** SharedPreferences-shaped view of [Settings] (the moved code keeps its `prefs.edit()…apply()` calls as they were). */
class Prefs(private val s: Settings) {
    fun getString(key: String, default: String?): String? = s.getString(key) ?: default
    fun getInt(key: String, default: Int): Int = s.getInt(key, default)
    fun getBoolean(key: String, default: Boolean): Boolean = s.getBoolean(key, default)
    fun edit(): Editor = Editor()

    inner class Editor {
        private val ops = mutableListOf<() -> Unit>()
        fun putString(key: String, value: String): Editor = apply { ops += { s.putString(key, value) } }
        fun putInt(key: String, value: Int): Editor = apply { ops += { s.putInt(key, value) } }
        fun putBoolean(key: String, value: Boolean): Editor = apply { ops += { s.putBoolean(key, value) } }
        fun remove(key: String): Editor = apply { ops += { s.remove(key) } }
        fun apply() { ops.forEach { it() } }
    }
}
