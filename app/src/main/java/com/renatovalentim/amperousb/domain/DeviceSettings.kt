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

/** Settings of the pedal (drum, global, EXP jack, EQ) and of the app (language, patches per bank, FX view). */
class DeviceSettings(private val core: AppCore) {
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

    /** FX Select shows names in a list (true) or pictures in a grid (false); remembered across launches. */
    var fxListView: Boolean
        get() = prefs.getBoolean("fxListView", false)
        set(v) { prefs.edit().putBoolean("fxListView", v).apply() }

    /** Re-reads the phone language (it may change while the app runs) and applies the saved choice. */
    fun refreshLang(phone: java.util.Locale = java.util.Locale.getDefault()) {
        val choice = com.renatovalentim.amperousb.i18n.LangChoice.values()
            .firstOrNull { it.name == prefs.getString("lang", null) } ?: com.renatovalentim.amperousb.i18n.LangChoice.AUTO
        val l = com.renatovalentim.amperousb.i18n.I18n.resolve(choice, phone)
        com.renatovalentim.amperousb.i18n.I18n.lang = l
        _state.update { it.copy(langChoice = choice, lang = l) }
    }

    fun setLangChoice(choice: com.renatovalentim.amperousb.i18n.LangChoice) {
        prefs.edit().putString("lang", choice.name).apply()
        refreshLang()
    }

    fun setPerBank(n: Int) {
        prefs.edit().putInt("perBank", n).apply()
        _state.update { it.copy(perBank = n) }
    }

    // --------------------------------------------------------------------- drum

    fun drumPlay(play: Boolean) { if (edit(Commands.drumPlay(play))) _state.update { it.copy(drum = it.drum.copy(playing = play)) } }
    fun drumBpm(v: Int) { if (edit(Commands.drumBpm(v))) _state.update { it.copy(drum = it.drum.copy(bpm = v)) } }
    fun drumVolume(v: Int) { if (edit(Commands.drumVolume(v))) _state.update { it.copy(drum = it.drum.copy(volume = v)) } }
    fun drumSync(on: Boolean) { if (edit(Commands.drumSync(on))) _state.update { it.copy(drum = it.drum.copy(sync = on)) } }
    fun drumStyle(i: Int) { if (edit(Commands.drumStyle(i))) _state.update { it.copy(drum = it.drum.copy(style = i)) } }
    fun drumRefresh() = send(Commands.requestDrum())

    // ------------------------------------------------------------------- global

    fun requestGlobal(group: Int) = send(Commands.requestGlobal(group))

    fun setGlobal(group: Int, field: Int, value: Int) {
        if (!edit(Commands.setGlobal(group, field, value))) return
        _state.update { s ->
            val g = s.global
            fun upd(a: IntArray) = a.copyOf().also { if (field - 1 in it.indices) it[field - 1] = value }
            s.copy(global = when (group) {
                Commands.G_IO -> g.copy(io = upd(g.io))
                Commands.G_USB -> g.copy(usb = upd(g.usb))
                Commands.G_MIDI -> g.copy(midi = upd(g.midi))
                Commands.G_DISPLAY -> g.copy(display = upd(g.display))
                else -> g
            })
        }
    }

    fun setJackType(v: Int) {
        if (edit(Commands.setExpJack(Commands.EXP_JACK_TYPE, 0, v))) _state.update { it.copy(global = it.global.copy(jackType = v)) }
    }
    fun setJackSingle(v: Int) {
        if (edit(Commands.setExpJack(Commands.EXP_JACK_SINGLE, 0, v))) _state.update { it.copy(global = it.global.copy(jackSingle = v)) }
    }
    fun setJackDual(i: Int, v: Int) {
        if (edit(Commands.setExpJack(Commands.EXP_JACK_DUAL, i, v)))
            _state.update { it.copy(global = it.global.copy(jackDual = it.global.jackDual.copyOf().also { a -> a[i] = v })) }
    }
    fun setPatchFsFunc(v: Int) {
        if (edit(Commands.setPatchFsFunction(v))) _state.update { it.copy(global = it.global.copy(patchFsFunc = v)) }
    }
    fun setGlobalTempo(on: Boolean) {
        if (edit(Commands.setGlobal(Commands.G_CONTROL, 6, if (on) 1 else 0))) _state.update { it.copy(global = it.global.copy(globalTempo = on)) }
    }

    fun eqSwitch(on: Boolean) { if (edit(Commands.eqSwitch(on))) _state.update { it.copy(global = it.global.copy(eqOn = on)) } }
    fun eqOutput(o: Int) { if (edit(Commands.eqOutput(o))) _state.update { it.copy(global = it.global.copy(eqOutput = o)) } }
    fun eqValue(i: Int, v: Float) {
        if (edit(Commands.eqValue(i, v))) _state.update { it.copy(global = it.global.copy(eq = it.global.eq.copyOf().also { a -> a[i] = v })) }
    }
    fun eqReset() { if (send(Commands.eqReset())) main.postDelayed({ requestGlobal(Commands.G_EQ) }, 300) }
}
