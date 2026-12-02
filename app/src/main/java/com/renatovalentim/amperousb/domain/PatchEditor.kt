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

/** Editing the patch on screen: scenes, volume/BPM and the signal chain blocks. */
class PatchEditor(private val core: AppCore) {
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

    // ------------------------------------------------------------------- scenes

    fun selectScene(scene: Int) {
        if (edit(Commands.selectScene(scene))) {
            _state.update { it.copy(scene = scene, presetVersion = it.presetVersion + 1) }
            log("→ cena ${scene + 1}")
        }
    }

    fun renameScene(scene: Int, name: String) {
        if (edit(Commands.setSceneName(scene, name))) withPreset { it.setSceneName(scene, name) }
    }

    fun setPatchVolume(v: Int) {
        val s = _state.value
        if (edit(Commands.setPatchVolume(s.scene, v))) withPreset { it.setVolume(s.scene, v) }
    }

    fun setPatchBpm(v: Int) {
        val s = _state.value
        if (s.global.globalTempo) {
            if (edit(Commands.setGlobalBpm(v))) _state.update { it.copy(global = it.global.copy(globalBpm = v)) }
            return
        }
        if (edit(Commands.setPatchBpm(s.scene, v))) withPreset { it.setBpm(s.scene, v) }
    }

    fun shownBpm(s: UiState): Int? = if (s.global.globalTempo) s.global.globalBpm else s.preset?.bpm(s.scene)


    fun selectPos(pos: Int?): Unit = _state.update { it.copy(selectedPos = pos) }

    fun toggleSlot(slot: Int) {
        val s = _state.value
        val p = s.preset ?: return
        if (p.isEmpty(slot)) return
        val states = p.setOn(s.scene, slot, !p.isOn(s.scene, slot))
        edit(Commands.setSlotStates(s.scene, states))
        bump()
        log("→ bloco ${p.positionOf(slot) + 1} ${if (states[slot]) "ligado" else "desligado"}")
    }

    fun setParam(slot: Int, id: Int, value: Float) {
        val s = _state.value
        if (edit(Commands.setParam(slot, id, value))) withPreset { it.setParam(s.scene, slot, id, value) }
    }

    /** IR + Sound Clone blocks are limited to 2 per patch. */
    fun canPlace(pos: Int, module: Int): Boolean {
        val p = _state.value.preset ?: return false
        if (module != 7 && module != 16) return true
        val slot = p.slotAt(pos)
        val current = if (!p.isEmpty(slot) && (p.module(slot) == 7 || p.module(slot) == 16)) 1 else 0
        return p.countModule(7) + p.countModule(16) - current < 2
    }

    /** Put an effect model at a chain position (scene 1 only, like the editor). */
    fun placeAlg(pos: Int, alg: Alg) {
        val s = _state.value
        val p = s.preset ?: return
        if (s.scene != 0) { toast(tr("Troque de efeito na Cena 1")); return }
        val module = Modules.byteFor(alg.module, alg.code)
        if (module < 0) return
        if (!canPlace(pos, module)) { toast(tr("Máximo de 2 blocos IR/Clone por patch")); return }
        val slot = p.slotAt(pos)
        if (edit(Commands.setAlgorithm(slot, module, alg.code, true))) {
            p.setSlot(slot, module, alg.code)
            alg.widgets.forEach { w -> p.setParamAllScenes(slot, w.id, w.default) }
            p.setOn(0, slot, true)
            // effect replaced: quick access / EXP targets on this block go back to None (manual V1.2.0)
            p.clearTargetsAt(pos)
            _state.update { it.copy(selectedPos = pos, edited = true, presetVersion = it.presetVersion + 1) }
            log("→ ${positionLabel(pos)}: ${alg.name}")
        }
    }

    fun clearPos(pos: Int) {
        val s = _state.value
        val p = s.preset ?: return
        if (s.scene != 0) { toast(tr("Remova blocos na Cena 1")); return }
        val slot = p.slotAt(pos)
        if (edit(Commands.clearSlot(s.scene, slot))) {
            p.setSlot(slot, -1, -1)
            p.clearTargetsAt(pos) // deleted: quick access and EXP targets go back to None
            _state.update { it.copy(edited = true, presetVersion = it.presetVersion + 1) }
            log("→ ${positionLabel(pos)}: removido")
        }
    }

    /** Drag a block from one chain position to another (list move, like the editor). */
    fun moveBlock(from: Int, to: Int) {
        val s = _state.value
        val p = s.preset ?: return
        if (from == to || s.scene != 0) return
        val order = p.order().toMutableList()
        val item = order.removeAt(from)
        order.add(to, item)
        if (edit(Commands.setChainOrder(order.toIntArray()))) {
            p.clearTargetsAt(from) // moved: its quick access and EXP targets go back to None (manual V1.2.0)
            p.setOrder(order.toIntArray())
            _state.update { it.copy(selectedPos = to, edited = true, presetVersion = it.presetVersion + 1) }
            log("→ mover bloco ${positionLabel(from)} para ${positionLabel(to)}")
        }
    }

    fun copyBlock(pos: Int) {
        val s = _state.value
        val p = s.preset ?: return
        val slot = p.slotAt(pos)
        if (p.isEmpty(slot)) return
        val params = FloatArray(PresetDump.PARAMS_PER_SLOT) { p.param(s.scene, slot, it) }
        _state.update { it.copy(clipboard = SlotClip(p.module(slot), p.slotCode(slot), p.isOn(s.scene, slot), params,
            catalog[p.slotCode(slot)]?.name ?: "")) }
        toast(tr("Bloco copiado"))
    }

    fun pasteBlock(pos: Int) {
        val s = _state.value
        val p = s.preset ?: return
        val clip = s.clipboard ?: return
        if (s.scene != 0) { toast(tr("Cole blocos na Cena 1")); return }
        if (!canPlace(pos, clip.module)) { toast(tr("Máximo de 2 blocos IR/Clone por patch")); return }
        val slot = p.slotAt(pos)
        if (edit(Commands.copySlotTo(slot, clip.module, clip.on, clip.code, clip.params))) {
            p.setSlot(slot, clip.module, clip.code)
            clip.params.forEachIndexed { i, v -> p.setParamAllScenes(slot, i, v) }
            p.setOn(0, slot, clip.on)
            _state.update { it.copy(selectedPos = pos, edited = true, presetVersion = it.presetVersion + 1) }
        }
    }

    /** Put back the block that was at [pos] before FX Select (Cancel). */
    fun restoreBlock(pos: Int, clip: SlotClip) {
        val p = _state.value.preset ?: return
        val slot = p.slotAt(pos)
        if (edit(Commands.copySlotTo(slot, clip.module, clip.on, clip.code, clip.params))) {
            p.setSlot(slot, clip.module, clip.code)
            clip.params.forEachIndexed { i, v -> p.setParamAllScenes(slot, i, v) }
            p.setOn(0, slot, clip.on)
            bump()
        }
    }
}
