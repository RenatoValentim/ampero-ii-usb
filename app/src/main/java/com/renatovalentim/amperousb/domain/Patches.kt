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

/** Patch list on the pedal: select, save, rename, copy, move, delete, factory reset. */
class Patches(private val core: AppCore) {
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

    fun reconnect() { core.pedal.scan() }

    /** Loads a patch like the editor: select, then fetch its data. */
    fun selectPatch(index: Int) {
        val i = index.mod(Commands.PRESET_COUNT)
        if (send(Commands.selectPatch(i))) {
            _state.update { it.copy(currentIndex = i, edited = false, scene = 0) }
            main.postDelayed({ send(Commands.loadPatchData(i)) }, 250)
            log("→ patch ${label(i)}")
        }
    }

    fun next(): Unit = _state.value.currentIndex?.let { selectPatch(it + 1) } ?: refreshAll()
    fun previous(): Unit = _state.value.currentIndex?.let { selectPatch(it - 1) } ?: refreshAll()

    fun refreshAll() {
        send(Commands.requestCurrentIndex())
        send(Commands.requestScene())
    }

    fun loadNames() {
        log("Pedindo lista de patches…")
        send(Commands.requestPresetList())
    }

    fun savePatch(index: Int, name: String) {
        if (send(Commands.savePatch(index, name))) {
            log("→ salvar em ${label(index)} \"$name\"")
            val cur = _state.value.currentIndex
            _state.update { s ->
                s.copy(edited = false, names = s.names.toMutableList().also { if (index in it.indices) it[index] = name })
            }
            if (index == cur) withPreset { it.name = name } else main.postDelayed({ selectPatch(index) }, 300)
            main.postDelayed({ loadNames() }, 600)
            toast(trf("Patch salvo em %s", patchLabel(index, _state.value.perBank)))
        }
    }

    fun renamePatch(index: Int, name: String) {
        if (send(Commands.renamePatch(index, name))) {
            _state.update { s -> s.copy(names = s.names.toMutableList().also { if (index in it.indices) it[index] = name }) }
            if (index == _state.value.currentIndex) withPreset { it.name = name }
            log("→ renomear ${label(index)} \"$name\"")
        }
    }

    fun setStyle(index: Int, style: String) {
        if (send(Commands.setStyle(index, style))) {
            _state.update { s -> s.copy(styles = s.styles.toMutableList().also { if (index in it.indices) it[index] = style }) }
        }
    }

    fun copyPatch(dst: Int, src: Int) {
        if (send(Commands.copyPatch(dst, src))) {
            _state.update { s -> s.copy(names = s.names.toMutableList().also { if (dst in it.indices && src in it.indices) it[dst] = it[src] }) }
            log("→ copiar ${label(src)} para ${patchLabel(dst, _state.value.perBank)}")
            main.postDelayed({ loadNames() }, 500)
        }
    }

    fun movePatch(dst: Int, src: Int) {
        if (send(Commands.movePatch(dst, src))) {
            log("→ mover ${label(src)} para ${patchLabel(dst, _state.value.perBank)}")
            main.postDelayed({ loadNames(); refreshAll() }, 500)
        }
    }

    fun deletePatch(index: Int) {
        if (send(Commands.deletePatch(index))) {
            _state.update { s -> s.copy(names = s.names.toMutableList().also { if (index in it.indices) it[index] = "Empty" }) }
            log("→ apagar ${patchLabel(index, _state.value.perBank)}")
            if (index == _state.value.currentIndex) main.postDelayed({ send(Commands.loadPatchData(index)) }, 300)
            main.postDelayed({ loadNames() }, 600)
        }
    }

    /** 0 = global settings, 1 = all patches, 2 = everything (0x05000006). */
    fun factoryReset(kind: Int) {
        if (send(Commands.factoryReset(kind))) {
            toast(tr("Restaurando padrão de fábrica…"))
            main.postDelayed({ refreshAll() }, 3000)
        }
    }
}
