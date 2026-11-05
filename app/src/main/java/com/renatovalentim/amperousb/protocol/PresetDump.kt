package com.renatovalentim.amperousb.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Full preset as sent by the pedal (cmd 0x01000000, 6410 bytes on an MP-350, firmware 1.4.0).
 *
 * u32 index, then sections [u32 type][u32 len][data]:
 *  0 @12   (10)   counts: fs 4, fsComb 3, slots 12, expModes 3, ctrl 4, scenes 4, exp 2, extExp 1, fsMidi 3, patchMidi 6
 *  1 @30   (101)  u32 version, name[17] @34, author[20], info[50], style[10] @125
 *  2 @139  (6)    quick access: target[3] (position 0..11, 12 volume, 13 tempo, 14/15 input level A/B), param[3]
 *  3 @153  (11)   footswitch click[4], hold[4], AB click[3]
 *  4 @172  (72)   chain: position->slot order[12], module[12] @184, algorithm code u32[12] @196
 *  5 @252  (5214) params f32 [scene][slot][25] @252, on/off [scene][slot] @5052, volume u16[4] @5100,
 *                 bpm u16[4] @5108, sceneUsed[4] @5116, follow bitmasks: vol @5120, bpm @5121,
 *                 on/off[12] @5122, params[12*25] @5134; scene names char[4][8] @5434
 *  6 @5474 (540)  routing (see [Routing])
 *  7 @6022 (266)  expression: state[2], target[12], param[12], min/max/curve/autoOff/offTime f32[12]
 *  8 @6296 (52)   CTRL: led[4], slots[4][12]
 *  9 @6356 (54)   MIDI [ch, cc, value]: footswitch[4][3] then patch[6]; ch 0xFF = off
 *
 * Scenes 2..4 "follow" scene 1 until edited (see [shownScene]); the edit logic mirrors the editor's.
 */
class PresetDump(raw: ByteArray) {
    private val data: ByteArray = raw.copyOf()
    private fun bb(): ByteBuffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)

    fun bytes(): ByteArray = data.copyOf()

    val index: Int get() = bb().getInt(0)
    var name: String
        get() = cString(NAME, NAME_LEN)
        set(v) = putString(NAME, NAME_LEN, v)
    var style: String
        get() = cString(STYLE, 10)
        set(v) = putString(STYLE, 10, v)

    // ------------------------------------------------------------------ chain

    /** Physical slot shown at chain position [pos] (0..5 = A1..A6, 6..11 = B1..B6). */
    fun slotAt(pos: Int): Int = (data[ORDER + pos].toInt() and 0xFF).takeIf { it < SLOTS } ?: pos
    fun order(): IntArray = IntArray(SLOTS) { slotAt(it) }
    fun setOrder(order: IntArray) { for (i in 0 until SLOTS) data[ORDER + i] = order[i].toByte() }
    fun positionOf(slot: Int): Int = (0 until SLOTS).firstOrNull { slotAt(it) == slot } ?: slot

    fun module(slot: Int): Int = data[MODULES + slot].toInt()
    fun slotCode(slot: Int): Int = bb().getInt(SLOT_TABLE + slot * 4)
    fun isEmpty(slot: Int): Boolean = slotCode(slot) == -1 || module(slot) < 0
    fun setSlot(slot: Int, module: Int, code: Int) {
        data[MODULES + slot] = module.toByte()
        bb().putInt(SLOT_TABLE + slot * 4, code)
    }

    /** Number of slots holding the given module (IR and Sound Clone are limited by the pedal). */
    fun countModule(module: Int): Int = (0 until SLOTS).count { !isEmpty(it) && module(it) == module }

    // ----------------------------------------------------------------- scenes

    fun sceneUsed(scene: Int): Boolean = scene == 0 || data[SCENE_USED + sc(scene)].toInt() == 1

    /** Scene whose stored value is shown for [scene]: 0 when the scene still follows scene 1. */
    fun shownScene(scene: Int, kind: Follow, index: Int = 0): Int {
        val s = sc(scene)
        if (s == 0 || data[SCENE_USED + s].toInt() != 1) return 0
        val bit = 1 shl s
        return if (followMask(kind, index) and bit == bit) 0 else s
    }

    private fun followOffset(kind: Follow, index: Int): Int = when (kind) {
        Follow.VOLUME -> FOLLOW
        Follow.BPM -> FOLLOW + 1
        Follow.STATE -> FOLLOW + 2 + index
        Follow.PARAM -> FOLLOW + 2 + SLOTS + index
    }
    private fun followMask(kind: Follow, index: Int): Int = data[followOffset(kind, index)].toInt() and 0xFF
    private fun setFollow(scene: Int, kind: Follow, index: Int, follow: Boolean) {
        val o = followOffset(kind, index)
        val bit = 1 shl scene
        val v = data[o].toInt() and 0xFF
        data[o] = (if (follow) v or bit else v and bit.inv()).toByte()
    }

    /** Before editing scene [scene] (> 0): copy scene 1 into it the first time, then mark the item. */
    private fun touchScene(scene: Int, kind: Follow, index: Int, follow: Boolean) {
        val s = sc(scene)
        if (s == 0) return
        if (data[SCENE_USED + s].toInt() != 1) {
            bb().putShort(VOLUME + s * 2, bb().getShort(VOLUME))
            bb().putShort(BPM + s * 2, bb().getShort(BPM))
            System.arraycopy(data, STATES, data, STATES + s * SLOTS, SLOTS)
            System.arraycopy(data, PARAMS, data, PARAMS + s * SCENE_STRIDE, SCENE_STRIDE)
            data[SCENE_USED + s] = 1
        }
        setFollow(s, kind, index, follow)
    }

    fun param(scene: Int, slot: Int, id: Int): Float =
        bb().getFloat(paramOffset(shownScene(scene, Follow.PARAM, slot * PARAMS_PER_SLOT + id), slot, id))

    fun setParam(scene: Int, slot: Int, id: Int, value: Float) {
        if (id !in 0 until PARAMS_PER_SLOT) return
        val s = sc(scene)
        touchScene(s, Follow.PARAM, slot * PARAMS_PER_SLOT + id, value == bb().getFloat(paramOffset(0, slot, id)))
        bb().putFloat(paramOffset(s, slot, id), value)
    }

    /** Write a parameter into every scene (used when a new model is placed in a slot). */
    fun setParamAllScenes(slot: Int, id: Int, value: Float) {
        if (id !in 0 until PARAMS_PER_SLOT) return
        for (s in 0 until SCENES) bb().putFloat(paramOffset(s, slot, id), value)
    }

    fun isOn(scene: Int, slot: Int): Boolean =
        data[STATES + shownScene(scene, Follow.STATE, slot) * SLOTS + slot].toInt() != 0
    fun states(scene: Int): BooleanArray = BooleanArray(SLOTS) { isOn(scene, it) }

    /** Turn a slot on/off in a scene; returns the 12 states to send for that scene. */
    fun setOn(scene: Int, slot: Int, on: Boolean): BooleanArray {
        val s = sc(scene)
        touchScene(s, Follow.STATE, slot, false)
        data[STATES + s * SLOTS + slot] = if (on) 1 else 0
        return BooleanArray(SLOTS) { data[STATES + s * SLOTS + it].toInt() != 0 }
    }

    /** States pushed by the pedal for a scene. */
    fun applyStates(scene: Int, states: BooleanArray) {
        val s = sc(scene)
        for (i in 0 until SLOTS) {
            val stored = data[STATES + s * SLOTS + i].toInt() != 0
            val first = data[STATES + i].toInt() != 0
            if (stored != states[i] || stored != first) touchScene(s, Follow.STATE, i, false)
            data[STATES + s * SLOTS + i] = if (states[i]) 1 else 0
        }
    }

    fun volume(scene: Int): Int = u16(VOLUME + shownScene(scene, Follow.VOLUME) * 2)
    fun setVolume(scene: Int, v: Int) {
        val s = sc(scene)
        touchScene(s, Follow.VOLUME, 0, s > 0 && v == u16(VOLUME))
        bb().putShort(VOLUME + s * 2, v.toShort())
    }
    fun bpm(scene: Int): Int = u16(BPM + shownScene(scene, Follow.BPM) * 2)
    fun setBpm(scene: Int, v: Int) {
        val s = sc(scene)
        touchScene(s, Follow.BPM, 0, s > 0 && v == u16(BPM))
        bb().putShort(BPM + s * 2, v.toShort())
    }

    fun sceneName(scene: Int): String = cString(SCENE_NAMES + sc(scene) * SCENE_NAME_LEN, SCENE_NAME_LEN)
        .ifBlank { "Scene ${scene + 1}" }
    fun sceneNames(): List<String> = (0 until SCENES).map { sceneName(it) }
    fun setSceneName(scene: Int, v: String) = putString(SCENE_NAMES + sc(scene) * SCENE_NAME_LEN, SCENE_NAME_LEN, v)

    // --------------------------------------------------------- patch settings

    /** Quick access knob [i] (0..2) target (see class doc, -1 = off) and parameter id. */
    fun quickTarget(i: Int): Int = data[QUICK + i].toInt()
    fun quickParam(i: Int): Int = data[QUICK + 3 + i].toInt()
    fun setQuick(i: Int, target: Int, param: Int) { data[QUICK + i] = target.toByte(); data[QUICK + 3 + i] = param.toByte() }

    /** Footswitch [fs] (0..3) click function (see [FsFunctions]), -1 = off. */
    fun footswitch(fs: Int): Int = data[FOOTSWITCH + fs].toInt()
    fun footswitches(): IntArray = IntArray(FOOTSWITCHES) { footswitch(it) }
    fun setFootswitch(fs: Int, v: Int) { data[FOOTSWITCH + fs] = v.toByte() }

    /** Slots (by chain position) toggled by CTRL [ctrl] (0..3). */
    fun ctrlSlots(ctrl: Int): BooleanArray = BooleanArray(SLOTS) { data[CTRL + 4 + ctrl * SLOTS + it].toInt() == 1 }
    fun setCtrlSlot(ctrl: Int, pos: Int, on: Boolean) { data[CTRL + 4 + ctrl * SLOTS + pos] = if (on) 1 else 0 }

    /** MIDI message: footswitch fs 0..3 / msg 0..2, or patch msg 0..5 (fs = -1). */
    fun midi(fs: Int, msg: Int): MidiMsg {
        val o = midiOffset(fs, msg)
        return MidiMsg(data[o].toInt(), data[o + 1].toInt() and 0xFF, data[o + 2].toInt() and 0xFF)
    }
    fun setMidi(fs: Int, msg: Int, m: MidiMsg) {
        val o = midiOffset(fs, msg)
        data[o] = m.channel.toByte(); data[o + 1] = m.cc.toByte(); data[o + 2] = m.value.toByte()
    }
    private fun midiOffset(fs: Int, msg: Int): Int = if (fs < 0) MIDI + 36 + msg * 3 else MIDI + fs * 9 + msg * 3

    /**
     * Quick access paras and EXP targets that point at chain position [pos] go back to None. The manual
     * (V1.2.0, Quick Access Para and EXP 1-3 Settings): "If the target module is edited (moved, deleted,
     * effect replaced, etc.), the quick access para / expression target will default to None."
     */
    fun clearTargetsAt(pos: Int) {
        for (i in 0 until 3) if (quickTarget(i) == pos) setQuick(i, -1, 0)
        for (e in 0 until EXPS) for (t in 0 until 4) if (expTarget(e, t) == pos) setExpTarget(e, t, -1, -1)
    }

    // ------------------------------------------------------------ expression

    fun expState(exp: Int): Int = data[EXP + exp].toInt()
    fun expTarget(exp: Int, target: Int): Int = data[EXP + 2 + exp * 4 + target].toInt()
    fun expParam(exp: Int, target: Int): Int = data[EXP + 14 + exp * 4 + target].toInt()
    fun setExpTarget(exp: Int, target: Int, obj: Int, param: Int) {
        data[EXP + 2 + exp * 4 + target] = obj.toByte(); data[EXP + 14 + exp * 4 + target] = param.toByte()
    }
    fun expRange(exp: Int, target: Int): ExpRange {
        val i = exp * 4 + target
        val b = bb()
        return ExpRange(b.getFloat(EXP + 26 + i * 4), b.getFloat(EXP + 74 + i * 4), b.getFloat(EXP + 122 + i * 4).toInt(),
            b.getFloat(EXP + 170 + i * 4) == 1f, b.getFloat(EXP + 218 + i * 4))
    }
    fun setExpRange(exp: Int, target: Int, r: ExpRange) {
        val i = exp * 4 + target
        bb().putFloat(EXP + 26 + i * 4, r.min).putFloat(EXP + 74 + i * 4, r.max).putFloat(EXP + 122 + i * 4, r.curve.toFloat())
            .putFloat(EXP + 170 + i * 4, if (r.autoOff) 1f else 0f).putFloat(EXP + 218 + i * 4, r.offTimeMs)
    }

    // ---------------------------------------------------------------- routing

    val routing: Routing get() = Routing(this)

    internal fun rByte(o: Int): Int = data[ROUTING + o].toInt()
    internal fun rShort(o: Int): Int = bb().getShort(ROUTING + o).toInt()
    internal fun rFloat(o: Int): Float = bb().getFloat(ROUTING + o).let { if (it.isNaN()) 0f else it }
    internal fun wByte(o: Int, v: Int) { data[ROUTING + o] = v.toByte() }
    internal fun wShort(o: Int, v: Int) { bb().putShort(ROUTING + o, v.toShort()) }
    internal fun wFloat(o: Int, v: Float) { bb().putFloat(ROUTING + o, v) }

    /** Replace the routing block with a template answer (cmd 0x02000000, data after id+name). */
    fun applyTemplate(t: ByteArray) {
        // template: in[2] u16, out[2] u16, inParam[2][4] f32, outParam[2][4] f32, split, mix, splitMode, mixMode, 10+10 f32
        if (t.size < 8 + 64 + 4 + 80) return
        val tb = ByteBuffer.wrap(t).order(ByteOrder.LITTLE_ENDIAN)
        for (c in 0 until 2) { wShort(c * 2, tb.getShort(c * 2).toInt()); wShort(4 + c * 2, tb.getShort(4 + c * 2).toInt()) }
        for (c in 0 until 2) for (p in 0 until 4) {
            wFloat(Routing.paramOffset(true, c, rShort(c * 2), p), tb.getFloat(8 + (c * 4 + p) * 4))
            wFloat(Routing.paramOffset(false, c, rShort(4 + c * 2), p), tb.getFloat(40 + (c * 4 + p) * 4))
        }
        for (i in 0 until 4) wByte(Routing.NODES + i, t[72 + i].toInt())
        for (i in 0 until 20) wFloat(Routing.NODES + 4 + i * 4, tb.getFloat(76 + i * 4))
    }

    // ---------------------------------------------------------------- helpers

    private fun sc(scene: Int) = scene.coerceIn(0, SCENES - 1)
    private fun u16(o: Int) = bb().getShort(o).toInt() and 0xFFFF
    private fun paramOffset(scene: Int, slot: Int, id: Int) =
        PARAMS + sc(scene) * SCENE_STRIDE + slot * PARAMS_PER_SLOT * 4 + id * 4

    private fun cString(offset: Int, max: Int): String {
        var end = offset
        while (end < minOf(data.size, offset + max) && data[end].toInt() != 0) end++
        return String(data, offset, end - offset, Charsets.ISO_8859_1).let { if (it.all { c -> c == 'ÿ' }) "" else it }
    }

    private fun putString(offset: Int, max: Int, v: String) {
        val b = v.toByteArray(Charsets.ISO_8859_1)
        for (i in 0 until max) data[offset + i] = if (i < b.size && i < max - 1) b[i] else 0
    }

    enum class Follow { VOLUME, BPM, STATE, PARAM }

    companion object {
        const val SLOTS: Int = 12
        const val SCENES: Int = 4
        const val FOOTSWITCHES: Int = 4
        const val CTRLS: Int = 4
        const val EXPS: Int = 3
        const val EXP_TARGETS: Int = 4
        const val PARAMS_PER_SLOT: Int = 25
        const val NAME_LEN: Int = 17
        const val SCENE_NAME_LEN: Int = 8
        private const val NAME = 34
        private const val STYLE = 125
        private const val QUICK = 139
        private const val FOOTSWITCH = 153
        private const val ORDER = 172
        private const val MODULES = 184
        private const val SLOT_TABLE = 196
        private const val PARAMS = 252
        private const val SCENE_STRIDE = SLOTS * PARAMS_PER_SLOT * 4 // 1200
        private const val STATES = PARAMS + SCENES * SCENE_STRIDE // 5052
        private const val VOLUME = 5100
        private const val BPM = 5108
        private const val SCENE_USED = 5116
        private const val FOLLOW = 5120
        private const val SCENE_NAMES = 5434
        const val ROUTING = 5474
        private const val EXP = 6022
        private const val CTRL = 6296
        private const val MIDI = 6356
        const val SIZE = MIDI + 54

        fun parseOrNull(data: ByteArray): PresetDump? =
            if (data.size >= SIZE && ByteBuffer.wrap(data, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int == 0) PresetDump(data) else null
    }
}

data class MidiMsg(val channel: Int, val cc: Int, val value: Int) {
    val off: Boolean get() = channel < 0 || channel == 0xFF
}

/** Expression pedal target range. curve: 0 line, 1 exp, 2 log. */
data class ExpRange(val min: Float, val max: Float, val curve: Int, val autoOff: Boolean, val offTimeMs: Float)

/**
 * Two chains (A = positions 0..5, B = 6..11). Inputs/outputs per chain, optional split node
 * (after A position `split`, 0..6) feeding chain B, optional mix node (at A position `mix`) where B
 * comes back. Output A = 2 means "into chain B" (serial); input B = 5 "from chain A", 6 none.
 */
class Routing(private val p: PresetDump) {
    fun input(chain: Int): Int = p.rShort(chain * 2)
    fun output(chain: Int): Int = p.rShort(4 + chain * 2)
    fun setInput(chain: Int, v: Int) = p.wShort(chain * 2, v)
    fun setOutput(chain: Int, v: Int) = p.wShort(4 + chain * 2, v)

    fun inputParam(chain: Int, param: Int): Float = p.rFloat(paramOffset(true, chain, input(chain), param))
    fun outputParam(chain: Int, param: Int): Float = p.rFloat(paramOffset(false, chain, output(chain), param))
    fun setInputParam(chain: Int, param: Int, v: Float) = p.wFloat(paramOffset(true, chain, input(chain), param), v)
    fun setOutputParam(chain: Int, param: Int, v: Float) = p.wFloat(paramOffset(false, chain, output(chain), param), v)

    val split: Int get() = p.rByte(NODES)
    val mix: Int get() = p.rByte(NODES + 1)
    val splitMode: Int get() = p.rByte(NODES + 2)
    val mixMode: Int get() = p.rByte(NODES + 3)
    fun setSplit(v: Int) = p.wByte(NODES, v)
    fun setMix(v: Int) = p.wByte(NODES + 1, v)
    fun setSplitMode(v: Int) = p.wByte(NODES + 2, v)
    fun splitParam(i: Int): Float = p.rFloat(NODES + 4 + i * 4)
    fun mixParam(i: Int): Float = p.rFloat(NODES + 44 + i * 4)
    fun setSplitParam(i: Int, v: Float) = p.wFloat(NODES + 4 + i * 4, v)
    fun setMixParam(i: Int, v: Float) = p.wFloat(NODES + 44 + i * 4, v)

    /** Chain A flows into chain B (U-turn line). */
    val serial: Boolean get() = output(0) == 2
    val hasSplit: Boolean get() = split in 0..6
    val hasMix: Boolean get() = mix in 0..6
    /** Chain B does nothing (no input, no split). */
    val bInactive: Boolean get() = !serial && !hasSplit && input(1) == 6

    companion object {
        const val NODES: Int = 8 + 2 * 2 * 7 * 4 * 4 // 456
        fun paramOffset(input: Boolean, chain: Int, source: Int, param: Int): Int =
            (if (input) 8 else 8 + 224) + (chain * 7 * 4 + source.coerceIn(0, 6) * 4 + param) * 4

        private fun safe(v: Float, lo: Float, hi: Float): Float = if (v.isNaN()) lo.coerceAtLeast(0f).coerceAtMost(hi) else v.coerceIn(lo, hi)

        /**
         * The pedal restarts ("Para >= GetParamMinVal") when a routing value is outside the range the editor uses,
         * so every value is clamped before it is sent. NaN becomes 0 (or the nearest bound).
         */
        fun clampSplitParam(mode: Int, i: Int, v: Float): Float =
            if (mode == 1 && (i == 1 || i == 3)) safe(v, -50f, 50f) else safe(v, 0f, 100f)
        fun clampMixParam(i: Int, v: Float): Float = when (i) {
            1, 3 -> safe(v, -50f, 50f)
            4, 6 -> safe(v, 0f, 1f)
            else -> safe(v, 0f, 100f)
        }
        /** Nearest node boundary (0..6) for a horizontal position, used when dragging Split/Mix. */
        fun snapBoundary(x: Float, left: Float, step: Float): Int =
            if (step <= 0f || x.isNaN()) 0 else Math.round((x - left) / step).coerceIn(0, 6)
        fun clampInputParam(param: Int, v: Float): Float = if (param == 0) safe(v, 0f, 3f) else safe(v, -61f, 20f)
        fun clampOutputParam(param: Int, v: Float): Float = if (param == 1) safe(v, -50f, 50f) else safe(v, -61f, 20f)

        val INPUT_A: List<String> = listOf("Input", "FX Return", "USB Out 3/4", "USB Out 5/6", "USB Out 7/8")
        val INPUT_B: List<String> = INPUT_A + listOf("Chain A", "None")
        val INPUT_CHANNEL: List<String> = listOf("L", "R", "Sum", "Stereo")
        /** Output destinations as (code, label). */
        val OUTPUT_A: List<Pair<Int, String>> = listOf(0 to "All Outputs", 1 to "FX Send", 2 to "Chain B", 4 to "Unbalanced", 5 to "Balanced & Phones")
        val OUTPUT_B: List<Pair<Int, String>> = listOf(0 to "All Outputs", 1 to "FX Send", 3 to "None", 4 to "Unbalanced", 5 to "Balanced & Phones")
        val TEMPLATES: List<String> = listOf("Parallel", "Split → Mix", "A/B → Y", "Y → A/B", "Serial")
    }
}
