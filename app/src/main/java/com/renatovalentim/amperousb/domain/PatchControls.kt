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

/** Patch settings: footswitches, CTRL, MIDI, quick access knobs and EXP targets. */
class PatchControls(private val core: AppCore) {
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

    // ------------------------------------------------------------ patch settings

    fun setFootswitch(fs: Int, function: Int) {
        val p = _state.value.preset ?: return
        val fns = p.footswitches().also { it[fs] = function }
        if (edit(Commands.setFootswitches(fns))) withPreset { it.setFootswitch(fs, function) }
    }

    /** Toggle a slot (chain position) in the CTRL of footswitch [fs]; the footswitch becomes "Ctrl". */
    fun toggleCtrlSlot(fs: Int, pos: Int) {
        val p = _state.value.preset ?: return
        val slots = p.ctrlSlots(fs).also { it[pos] = !it[pos] }
        if (edit(Commands.setCtrl(fs, slots))) {
            p.setCtrlSlot(fs, pos, slots[pos])
            if (p.footswitch(fs) != FsFunctions.ctrl(fs)) setFootswitch(fs, FsFunctions.ctrl(fs)) else bump()
        }
    }

    fun setFsMidi(fs: Int, msg: Int, m: MidiMsg) {
        if (edit(Commands.setFsMidi(fs, msg, m))) withPreset { it.setMidi(fs, msg, m) }
    }

    fun setPatchMidi(msg: Int, m: MidiMsg) {
        if (edit(Commands.setPatchMidi(msg, m))) withPreset { it.setMidi(-1, msg, m) }
    }

    private fun targetSlotInfo(p: PresetDump, target: Int): Pair<Int, Int> =
        if (target in 0 until PresetDump.SLOTS) p.slotAt(target).let { if (p.isEmpty(it)) -1 to -1 else p.module(it) to p.slotCode(it) }
        else -1 to -1

    fun setQuickTarget(knob: Int, target: Int) {
        val p = _state.value.preset ?: return
        val (module, code) = targetSlotInfo(p, target)
        val param = if (target in 0 until PresetDump.SLOTS) 0 else -1
        if (edit(Commands.setQuick(knob, target, module, code, param, false))) withPreset { it.setQuick(knob, target, param) }
    }

    fun setQuickParam(knob: Int, param: Int) {
        val p = _state.value.preset ?: return
        val target = p.quickTarget(knob)
        val (module, code) = targetSlotInfo(p, target)
        if (edit(Commands.setQuick(knob, target, module, code, param, true))) withPreset { it.setQuick(knob, target, param) }
    }

    fun setExpTarget(exp: Int, ctrl: Int, target: Int) {
        val p = _state.value.preset ?: return
        val old = p.expTarget(exp, ctrl)
        val (module, code) = targetSlotInfo(p, target)
        val param = if (target in 0 until PresetDump.SLOTS) 0 else -1
        val range = defaultExpRange(p, target, 0, if (old == target) p.expRange(exp, ctrl) else null)
        if (edit(Commands.setExpTarget(exp, ctrl, target, module, code, param))) {
            p.setExpTarget(exp, ctrl, target, param)
            p.setExpRange(exp, ctrl, range)
            bump()
        }
    }

    fun setExpParam(exp: Int, ctrl: Int, param: Int) {
        val p = _state.value.preset ?: return
        val target = p.expTarget(exp, ctrl)
        val (module, code) = targetSlotInfo(p, target)
        val range = defaultExpRange(p, target, param, p.expRange(exp, ctrl))
        if (edit(Commands.setExpTarget(exp, ctrl, target, module, code, param))) {
            p.setExpTarget(exp, ctrl, target, param)
            p.setExpRange(exp, ctrl, range)
            bump()
        }
    }

    private fun defaultExpRange(p: PresetDump, target: Int, param: Int, keep: ExpRange?): ExpRange {
        var min = 0f; var max = 100f
        if (target == 13) { min = 40f; max = 300f }
        if (target in 0 until PresetDump.SLOTS) {
            val slot = p.slotAt(target)
            catalog[p.slotCode(slot)]?.widgets?.firstOrNull { it.id == param }?.let { min = it.min; max = it.max }
        }
        return ExpRange(min, max, keep?.curve ?: 0, keep?.autoOff ?: false, keep?.offTimeMs ?: 600f)
    }

    fun setExpRange(exp: Int, ctrl: Int, r: ExpRange) {
        if (edit(Commands.setExpRange(exp, ctrl, r))) withPreset { it.setExpRange(exp, ctrl, r) }
    }
}
