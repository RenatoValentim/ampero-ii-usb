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

/** Chain routing: templates, inputs/outputs, split and mix nodes (values clamped: the pedal crashes otherwise). */
class RoutingEditor(private val core: AppCore) {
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

    // ------------------------------------------------------------------ routing

    fun applyTemplate(id: Int) {
        if (_state.value.scene != 0) { toast(tr("Mude o routing na Cena 1")); return }
        if (send(Commands.applyTemplate(id))) log("→ routing: ${com.renatovalentim.amperousb.protocol.Routing.TEMPLATES.getOrElse(id) { "user ${id - 4}" }}")
    }

    fun saveUserTemplate(slot: Int, name: String) {
        if (send(Commands.saveUserTemplate(slot, name))) main.postDelayed({ send(Commands.requestTemplateList()) }, 300)
    }

    fun requestTemplates(): Boolean = send(Commands.requestTemplateList())

    fun setRouteInput(chain: Int, source: Int) {
        if (edit(Commands.setRouteInput(chain, source))) withPreset { it.routing.setInput(chain, source) }
    }

    fun setRouteOutput(chain: Int, dest: Int) {
        if (edit(Commands.setRouteOutput(chain, dest))) withPreset { it.routing.setOutput(chain, dest) }
    }

    fun setRouteInputParam(chain: Int, param: Int, value: Float) {
        val v = com.renatovalentim.amperousb.protocol.Routing.clampInputParam(param, value)
        if (edit(Commands.setRouteInputParam(chain, param, v))) withPreset { it.routing.setInputParam(chain, param, v) }
    }

    fun setRouteOutputParam(chain: Int, param: Int, value: Float) {
        val v = com.renatovalentim.amperousb.protocol.Routing.clampOutputParam(param, value)
        if (edit(Commands.setRouteOutputParam(chain, param, v))) withPreset { it.routing.setOutputParam(chain, param, v) }
    }

    fun setSplitNode(addr: Int) { if (edit(Commands.setSplitNode(addr))) withPreset { it.routing.setSplit(addr) } }
    fun setMixNode(addr: Int) { if (edit(Commands.setMixNode(addr))) withPreset { it.routing.setMix(addr) } }
    fun setSplitMode(mode: Int) {
        if (edit(Commands.setSplitMode(mode))) withPreset { p ->
            p.routing.setSplitMode(mode)
            val d = if (mode == 0) floatArrayOf(100f, 100f, 46f) else floatArrayOf(100f, 0f, 100f, 0f)
            for (i in 0 until 10) p.routing.setSplitParam(i, d.getOrElse(i) { 0f })
        }
    }
    /** The pedal crashes on out-of-range routing values, so they are always clamped to the editor's ranges. */
    fun setSplitParam(i: Int, v: Float) {
        val mode = _state.value.preset?.routing?.splitMode ?: 0
        val c = com.renatovalentim.amperousb.protocol.Routing.clampSplitParam(mode, i, v)
        if (edit(Commands.setSplitParam(i, c))) withPreset { it.routing.setSplitParam(i, c) }
    }
    fun setMixParam(i: Int, v: Float) {
        val c = com.renatovalentim.amperousb.protocol.Routing.clampMixParam(i, v)
        if (edit(Commands.setMixParam(i, c))) withPreset { it.routing.setMixParam(i, c) }
    }
}
