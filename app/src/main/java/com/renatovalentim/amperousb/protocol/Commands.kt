package com.renatovalentim.amperousb.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Command codes and payloads. Everything here was captured from the official Ampero II editor
 * talking to an MP-350 (firmware 1.4.0) over USB, unless marked (?).
 */
object Commands {
    // ---- patch / preset
    const val PRESET_INDEX: Int = 0x00090000 // push u32 = select patch; request = read current index
    const val PRESET_DATA: Int = 0x01000000 // request u32 = load patch + dump; pushed on patch change
    const val PRESET_LIST: Int = 0x01080000 // request: u16 index[300] + name[300][17] + extra
    const val PRESET_RENAME: Int = 0x01010001 // u32 index, name[17]
    const val PRESET_STYLE: Int = 0x01010003 // u32 index, style[10]
    const val PRESET_SAVE: Int = 0x05000000 // u32 index, name[17]
    const val PRESET_DELETE: Int = 0x05000001 // u32 index
    const val FACTORY_RESET: Int = 0x05000006 // u32: 0 global, 1 patches, 2 all
    const val PRESET_COPY: Int = 0x05000003 // u32 dst, u32 src
    const val PRESET_MOVE: Int = 0x05000004 // u32 dst, u32 src
    const val PRESET_CHANGED: Int = 0x03000003 // pushed: u32 1 = edited/unsaved
    const val LIST_CHANGED: Int = 0x06000000 // pushed after rename/save/delete
    const val SCENE: Int = 0x03000001 // push u8 = select; request -> u32

    const val QUICK_SET: Int = 0x01020001
    const val FS_READ: Int = 0x01030000
    const val FS_SET: Int = 0x01030001 // u8 function[4]
    const val CHAIN_ORDER: Int = 0x01040001 // u8 order[12]
    const val SLOT_ALG: Int = 0x01040002 // u8 slot, u8 module, u32 code, u8 on
    const val SLOT_PARAM: Int = 0x01040003 // u16 slot, u16 param, f32 value
    const val ROUTE_INPUT: Int = 0x01050001
    const val ROUTE_OUTPUT: Int = 0x01050002
    const val ROUTE_INPUT_PARAM: Int = 0x01050003
    const val ROUTE_OUTPUT_PARAM: Int = 0x01050004
    const val ROUTE_STATE: Int = 0x0105000B // pushed routing summary
    const val ROUTE_SPLIT_NODE: Int = 0x01050005
    const val ROUTE_MIX_NODE: Int = 0x01050006
    const val ROUTE_SPLIT_MODE: Int = 0x01050007
    const val ROUTE_MIX_MODE: Int = 0x01050008
    const val ROUTE_SPLIT_PARAM: Int = 0x01050009
    const val ROUTE_MIX_PARAM: Int = 0x0105000A
    const val EXP_STATE: Int = 0x01060001
    const val TEMPLATE_SAVE: Int = 0x02000002
    const val IR_LIST: Int = 0x04000003
    const val IR_IMPORT: Int = 0x04000000 // addr u32, name[32], 8192 B data, checksum u16
    const val IR_DELETE: Int = 0x04000001 // addr u32
    const val IR_RENAME: Int = 0x04000002 // addr u32, name[32]
    const val TONE_TOTAL: Int = 0x07000000 // Sound Clone file: request (id u32) = export; push = import
    const val TONE_DELETE: Int = 0x07000001 // id u32
    const val TONE_RENAME: Int = 0x07000002 // id u32, name[16]
    const val TONE_NAMES: Int = 0x07000003 // 30 x name[17], then 30 change flags
    const val NAM_TOTAL: Int = 0x08000000 // native NAM blob ("BMAN"): request (slot u32) = export; push = import
    const val NAM_DELETE: Int = 0x08000001 // slot u32
    const val NAM_RENAME: Int = 0x08000002 // slot u32, name[16]
    const val NAM_NAMES: Int = 0x08000003 // 30 x name[17], then 30 flags (same layout as the Sound Clone list)
    const val CTRL_READ: Int = 0x01070000
    const val EXP_JACK_TYPE: Int = 0x00070001
    const val EXP_JACK_SINGLE: Int = 0x00070002
    const val EXP_JACK_DUAL: Int = 0x00070003
    const val PATCH_FS_FUNC: Int = 0x00070005
    const val GLOBAL_TEMPO_SWITCH: Int = 0x00070006
    const val GLOBAL_BPM: Int = 0x00070007
    const val EXP_DATA: Int = 0x01060000
    const val EXP_TARGET: Int = 0x01060002
    const val EXP_RANGE: Int = 0x01060003
    const val CTRL_SET: Int = 0x01070001 // u8 fs, u8 slots[12]
    const val PATCH_VOLUME: Int = 0x01090001 // u16 scene, u16 value
    const val PATCH_BPM: Int = 0x01090002 // u16 scene, u16 value
    const val SLOT_STATES: Int = 0x01090004 // u8 scene, u8 on[12]
    const val SLOT_CLEAR: Int = 0x01090005 // u32 slot, f32[25] = -1
    const val SCENE_NAME: Int = 0x01090007 // u32 scene, name[8]
    const val ALL_SLOT_STATES: Int = 0x01090008 // pushed: [scene][12]
    const val SLOT_COPY_TO: Int = 0x010A0002 // u16 slot, u8 module, u8 on, u32 code, f32[25]
    const val SLOT_TIME: Int = 0x010A0003
    const val FS_MIDI: Int = 0x010B0001 // u32 fs, u32 msg, ch, cc, value
    const val PATCH_MIDI: Int = 0x010B0002 // u32 msg, ch, cc, value
    const val TEMPLATE_LIST: Int = 0x02000004
    const val TEMPLATE_APPLY: Int = 0x02000003 // u32 template (0..4 factory)
    const val TEMPLATE_DATA: Int = 0x02000000
    const val FIRMWARE: Int = 0x03000005

    // ---- drum
    const val DRUM: Int = 0x000A0000
    const val DRUM_SYNC: Int = 0x000A0001 // u8
    const val DRUM_VOLUME: Int = 0x000A0002 // u8
    const val DRUM_BPM: Int = 0x000A0003 // u16 (pedal answers u32)
    const val DRUM_STYLE: Int = 0x000A0004 // u8
    const val DRUM_STATE: Int = 0x000A0005 // u8 play

    // ---- global (read = group << 16; set = group << 16 | field, 1 byte; read byte field-1)
    const val G_IO: Int = 0x0001
    const val G_USB: Int = 0x0002
    const val G_EQ: Int = 0x0003
    const val G_MIDI: Int = 0x0006
    const val G_CONTROL: Int = 0x0007
    const val G_DISPLAY: Int = 0x0008
    const val EQ_SWITCH: Int = 0x00030001 // u32
    const val EQ_VALUE: Int = 0x00030002 // u32 index, f32
    const val EQ_OUTPUT: Int = 0x00030003 // u32
    const val EQ_RESET: Int = 0x00030004 // u32 0

    const val PRESET_COUNT: Int = 300
    const val NAME_LEN: Int = 17

    private val names: Map<Int, String> = mapOf(
        PRESET_INDEX to "preset.index", PRESET_DATA to "preset.data", PRESET_LIST to "preset.list",
        PRESET_RENAME to "preset.rename", PRESET_STYLE to "preset.style", PRESET_SAVE to "preset.save",
        PRESET_DELETE to "preset.delete", FACTORY_RESET to "factory.reset", PRESET_COPY to "preset.copy", PRESET_MOVE to "preset.move",
        PRESET_CHANGED to "preset.changed", LIST_CHANGED to "list.changed", SCENE to "scene",
        QUICK_SET to "quick", FS_READ to "fs", FS_SET to "fs.set", CHAIN_ORDER to "chain.order",
        SLOT_ALG to "slot.alg", SLOT_PARAM to "slot.param", ROUTE_INPUT to "route.in", ROUTE_OUTPUT to "route.out",
        ROUTE_INPUT_PARAM to "route.in.param", ROUTE_OUTPUT_PARAM to "route.out.param", ROUTE_STATE to "route",
        EXP_DATA to "exp", EXP_TARGET to "exp.target", EXP_RANGE to "exp.range", CTRL_SET to "ctrl.set",
        PATCH_VOLUME to "patch.volume", PATCH_BPM to "patch.bpm", SLOT_STATES to "slot.states",
        SLOT_CLEAR to "slot.clear", SCENE_NAME to "scene.name", ALL_SLOT_STATES to "slot.states.all",
        SLOT_TIME to "slot.time", FS_MIDI to "fs.midi", PATCH_MIDI to "patch.midi", TEMPLATE_LIST to "template.list",
        TEMPLATE_APPLY to "template.apply", TEMPLATE_DATA to "template.data", FIRMWARE to "firmware",
        DRUM to "drum", DRUM_SYNC to "drum.sync", DRUM_VOLUME to "drum.volume", DRUM_BPM to "drum.bpm",
        DRUM_STYLE to "drum.style", DRUM_STATE to "drum.play",
        EQ_SWITCH to "eq.switch", EQ_VALUE to "eq.value", EQ_OUTPUT to "eq.output", EQ_RESET to "eq.reset",
    )

    fun name(cmd: Int): String = names[cmd] ?: when (cmd ushr 16) {
        G_IO -> "global.io"; G_USB -> "global.usb"; G_EQ -> "global.eq"; G_MIDI -> "global.midi"
        G_CONTROL -> "global.control"; G_DISPLAY -> "global.display"
        else -> "?"
    } + if (cmd ushr 16 in GLOBAL_GROUPS && cmd and 0xFFFF != 0) ".${cmd and 0xFFFF}" else ""

    private val GLOBAL_GROUPS = setOf(G_IO, G_USB, G_EQ, G_MIDI, G_CONTROL, G_DISPLAY)

    // ------------------------------------------------------------- builders

    private fun le(n: Int): ByteBuffer = ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN)
    private fun push(cmd: Int, data: ByteArray = ByteArray(0)) = AmperoProtocol.buildFrames(cmd, data, AmperoProtocol.TRANS_PUSH)
    private fun request(cmd: Int, data: ByteArray = ByteArray(0)) = AmperoProtocol.buildFrames(cmd, data, AmperoProtocol.TRANS_REQUEST)
    private fun u32(v: Int) = le(4).putInt(v).array()
    private fun fixed(s: String, len: Int): ByteArray {
        val b = s.toByteArray(Charsets.ISO_8859_1)
        return ByteArray(len) { if (it < b.size && it < len - 1) b[it] else 0 }
    }

    fun selectPatch(index: Int) = push(PRESET_INDEX, u32(index))
    fun requestCurrentIndex() = request(PRESET_INDEX)
    /** Loads the patch on the pedal (it switches!) and returns its full dump. */
    fun loadPatchData(index: Int) = request(PRESET_DATA, u32(index))
    fun requestPresetList() = request(PRESET_LIST)
    fun requestScene() = request(SCENE)
    fun selectScene(scene: Int) = push(SCENE, byteArrayOf(scene.toByte()))

    fun renamePatch(index: Int, name: String) = push(PRESET_RENAME, le(4 + NAME_LEN).putInt(index).put(fixed(name, NAME_LEN)).array())
    fun savePatch(index: Int, name: String) = push(PRESET_SAVE, le(4 + NAME_LEN).putInt(index).put(fixed(name, NAME_LEN)).array())
    fun setStyle(index: Int, style: String) = push(PRESET_STYLE, le(14).putInt(index).put(fixed(style, 10)).array())
    fun deletePatch(index: Int) = push(PRESET_DELETE, u32(index))
    fun factoryReset(kind: Int) = push(FACTORY_RESET, u32(kind))
    fun copyPatch(dst: Int, src: Int) = push(PRESET_COPY, le(8).putInt(dst).putInt(src).array())
    fun movePatch(dst: Int, src: Int) = push(PRESET_MOVE, le(8).putInt(dst).putInt(src).array())

    fun setSlotStates(scene: Int, states: BooleanArray): List<ByteArray> {
        val data = ByteArray(13)
        data[0] = scene.toByte()
        for (i in 0 until 12) data[1 + i] = if (states[i]) 1 else 0
        return push(SLOT_STATES, data)
    }

    /** Put an effect model in a physical slot (module = category index, see [Modules]). */
    fun setAlgorithm(slot: Int, module: Int, code: Int, on: Boolean = true) =
        push(SLOT_ALG, le(7).put(slot.toByte()).put(module.toByte()).putInt(code).put((if (on) 1 else 0).toByte()).array())

    /** Remove the effect of a slot (the editor sends both messages). */
    fun clearSlot(scene: Int, slot: Int): List<ByteArray> {
        val clear = le(4 + 25 * 4).putShort(scene.toShort()).putShort(slot.toShort())
        repeat(25) { clear.putFloat(-1f) }
        return setAlgorithm(slot, 0xFF, -1, false) + push(SLOT_CLEAR, clear.array())
    }

    /** Write a whole slot (paste): module, on/off, algorithm and 25 parameters. */
    fun copySlotTo(slot: Int, module: Int, on: Boolean, code: Int, params: FloatArray): List<ByteArray> {
        val b = le(8 + 25 * 4).putShort(slot.toShort()).put(module.toByte()).put((if (on) 1 else 0).toByte()).putInt(code)
        for (i in 0 until 25) b.putFloat(params.getOrElse(i) { 0f })
        return push(SLOT_COPY_TO, b.array())
    }

    fun setChainOrder(order: IntArray) = push(CHAIN_ORDER, ByteArray(12) { order[it].toByte() })

    fun setParam(slot: Int, param: Int, value: Float) =
        push(SLOT_PARAM, le(8).putShort(slot.toShort()).putShort(param.toShort()).putFloat(value).array())

    fun setPatchVolume(scene: Int, v: Int) = push(PATCH_VOLUME, le(4).putShort(scene.toShort()).putShort(v.toShort()).array())
    fun setPatchBpm(scene: Int, v: Int) = push(PATCH_BPM, le(4).putShort(scene.toShort()).putShort(v.toShort()).array())
    fun setSceneName(scene: Int, name: String) = push(SCENE_NAME, le(12).putInt(scene).put(fixed(name, 8)).array())

    fun setFootswitches(functions: IntArray) = push(FS_SET, ByteArray(4) { functions[it].toByte() })
    fun setCtrl(fs: Int, slots: BooleanArray) = push(CTRL_SET, ByteArray(13) { if (it == 0) fs.toByte() else if (slots[it - 1]) 1 else 0 })
    fun setFsMidi(fs: Int, msg: Int, m: MidiMsg) =
        push(FS_MIDI, le(11).putInt(fs).putInt(msg).put(m.channel.toByte()).put(m.cc.toByte()).put(m.value.toByte()).array())
    fun setPatchMidi(msg: Int, m: MidiMsg) =
        push(PATCH_MIDI, le(7).putInt(msg).put(m.channel.toByte()).put(m.cc.toByte()).put(m.value.toByte()).array())

    /**
     * Quick access knob. target = chain position 0..11 (module/code of that slot), 12 patch volume,
     * 13 tempo, 14/15 input level A/B, -1 off. The editor sends the param as u8 when choosing the
     * target and as u16 when choosing the parameter.
     */
    fun setQuick(knob: Int, target: Int, module: Int, code: Int, param: Int, paramWide: Boolean): List<ByteArray> {
        val b = le(if (paramWide) 9 else 8).put(knob.toByte()).put(target.toByte()).put(module.toByte()).putInt(code)
        if (paramWide) b.putShort(param.toShort()) else b.put(param.toByte())
        return push(QUICK_SET, b.array())
    }

    fun setExpTarget(exp: Int, ctrl: Int, target: Int, module: Int, code: Int, param: Int) =
        push(EXP_TARGET, le(9).put(exp.toByte()).put(ctrl.toByte()).put(target.toByte()).put(module.toByte()).putInt(code).put(param.toByte()).array())
    fun setExpRange(exp: Int, ctrl: Int, r: ExpRange) =
        push(EXP_RANGE, le(24).putShort(exp.toShort()).putShort(ctrl.toShort()).putFloat(r.min).putFloat(r.max)
            .putFloat(r.curve.toFloat()).putFloat(if (r.autoOff) 1f else 0f).putFloat(r.offTimeMs).array())
    fun setExpState(exp: Int, state: Int) = push(EXP_STATE, le(4).putShort(exp.toShort()).putShort(state.toShort()).array())

    fun setSplitNode(addr: Int) = push(ROUTE_SPLIT_NODE, u32(addr))
    fun setMixNode(addr: Int) = push(ROUTE_MIX_NODE, u32(addr))
    fun setSplitMode(mode: Int) = push(ROUTE_SPLIT_MODE, u32(mode))
    fun setSplitParam(i: Int, v: Float) = push(ROUTE_SPLIT_PARAM, le(8).putInt(i).putFloat(v).array())
    fun setMixParam(i: Int, v: Float) = push(ROUTE_MIX_PARAM, le(8).putInt(i).putFloat(v).array())
    fun saveUserTemplate(slot: Int, name: String) = push(TEMPLATE_SAVE, le(16).putInt(slot + 5).put(fixed(name, 12)).array())
    fun requestTemplateList() = request(TEMPLATE_LIST)
    fun requestIrNames() = request(IR_LIST)
    fun requestToneNames() = request(TONE_NAMES)
    fun requestNamNames() = request(NAM_NAMES)
    fun requestToneExport(slot: Int) = request(TONE_TOTAL, u32(slot))
    fun requestNamExport(slot: Int) = request(NAM_TOTAL, u32(slot))
    /** Throws [ToneCatch.ToneException] when the file is not a native NAM model. */
    fun importNam(slot: Int, name: String, file: ByteArray) = push(NAM_TOTAL, NamModel.importBody(slot, name, file))
    fun renameNam(slot: Int, name: String) = push(NAM_RENAME, le(20).putInt(slot).put(fixed(name, 16)).array())
    fun deleteNam(slot: Int) = push(NAM_DELETE, u32(slot))
    fun renameTone(id: Int, name: String) = push(TONE_RENAME, le(20).putInt(id).put(fixed(name, 16)).array())
    fun deleteTone(id: Int) = push(TONE_DELETE, u32(id))
    /** Sends a Sound Clone file to slot [slot] (0..29); throws [ToneCatch.ToneException] for an invalid file. */
    fun importTone(slot: Int, name: String, file: ByteArray) = push(TONE_TOTAL, ToneCatch.importBody(slot, name, file))
    fun deleteUserIr(userSlot: Int) = push(IR_DELETE, u32(userSlot + IrImport.USER_SLOT_OFFSET))
    fun renameUserIr(userSlot: Int, name: String) =
        push(IR_RENAME, le(36).putInt(userSlot + IrImport.USER_SLOT_OFFSET).put(fixed(name, 32)).array())
    /** Throws [IrImport.WavException] when the file is not a usable WAV. */
    fun importUserIr(userSlot: Int, fileName: String, wav: ByteArray) = push(IR_IMPORT, IrImport.body(userSlot, fileName, wav))
    fun setGlobalBpm(v: Int) = push(GLOBAL_BPM, u32(v))
    fun setPatchFsFunction(v: Int) = push(PATCH_FS_FUNC, u32(v))
    /** EXP/CTRL jack: type (0 EXP, 1 single FS, 2 dual FS) and footswitch functions, as [index, value] u16. */
    fun setExpJack(cmd: Int, index: Int, value: Int) = push(cmd, le(4).putShort(index.toShort()).putShort(value.toShort()).array())

    fun setRouteInput(input: Int, source: Int) = push(ROUTE_INPUT, le(4).putShort(input.toShort()).putShort(source.toShort()).array())
    fun setRouteOutput(output: Int, dest: Int) = push(ROUTE_OUTPUT, le(4).putShort(output.toShort()).putShort(dest.toShort()).array())
    fun setRouteInputParam(input: Int, param: Int, v: Float) =
        push(ROUTE_INPUT_PARAM, le(8).putShort(input.toShort()).putShort(param.toShort()).putFloat(v).array())
    fun setRouteOutputParam(output: Int, param: Int, v: Float) =
        push(ROUTE_OUTPUT_PARAM, le(8).putShort(output.toShort()).putShort(param.toShort()).putFloat(v).array())
    fun applyTemplate(template: Int) = push(TEMPLATE_APPLY, u32(template))

    // drum
    fun drumPlay(play: Boolean) = push(DRUM_STATE, byteArrayOf(if (play) 1 else 0))
    fun drumStyle(i: Int) = push(DRUM_STYLE, byteArrayOf(i.toByte()))
    fun drumBpm(v: Int) = push(DRUM_BPM, le(2).putShort(v.toShort()).array())
    fun drumVolume(v: Int) = push(DRUM_VOLUME, byteArrayOf(v.toByte()))
    fun drumSync(on: Boolean) = push(DRUM_SYNC, byteArrayOf(if (on) 1 else 0))
    fun requestDrum() = request(DRUM)

    // global
    fun requestGlobal(group: Int) = request(group shl 16)
    fun setGlobal(group: Int, field: Int, value: Int) = push((group shl 16) or field, byteArrayOf(value.toByte()))
    fun eqSwitch(on: Boolean) = push(EQ_SWITCH, u32(if (on) 1 else 0))
    fun eqValue(index: Int, v: Float) = push(EQ_VALUE, le(8).putInt(index).putFloat(v).array())
    fun eqOutput(output: Int) = push(EQ_OUTPUT, u32(output))
    fun eqReset() = push(EQ_RESET, u32(0))
    fun requestFirmware() = request(FIRMWARE)

    // ------------------------------------------------------------- parsers

    /** Names from a PRESET_LIST answer. */
    fun parsePresetList(data: ByteArray): List<String> {
        val base = PRESET_COUNT * 2
        if (data.size < base + PRESET_COUNT * NAME_LEN) return emptyList()
        return (0 until PRESET_COUNT).map { cString(data, base + it * NAME_LEN, NAME_LEN) }
    }

    /** Sound Clone names (30 x 17 bytes); an empty slot shows "Sound Clone n" like the editor. */
    fun parseToneNames(data: ByteArray): List<String> = parseSlotNames(data, "Sound Clone")

    /** NAM names: same layout as the Sound Clone list, empty slots show "NAM n". */
    fun parseNamNames(data: ByteArray): List<String> = parseSlotNames(data, "NAM")

    private fun parseSlotNames(data: ByteArray, label: String): List<String> =
        (0 until com.renatovalentim.amperousb.data.UserModels.TONE_COUNT).map { i ->
            val o = i * com.renatovalentim.amperousb.data.UserModels.TONE_NAME_LEN
            // an empty slot comes as 17 bytes of 0xFF (seen on the real pedal), like the unused IR slots
            if (o + 1 > data.size || data[o].toInt() and 0xFF == 0xFF) "$label ${i + 1}"
            else cString(data, o, minOf(com.renatovalentim.amperousb.data.UserModels.TONE_NAME_LEN, data.size - o)).ifBlank { "$label ${i + 1}" }
        }

    /** User IR names (50 x 32 bytes); an unused slot (first byte 0xFF) shows "User IR n". */
    fun parseIrNames(data: ByteArray): List<String> =
        (0 until data.size / 32).map { i ->
            val name = if (data[i * 32].toInt() and 0xFF == 0xFF) "" else cString(data, i * 32, 32)
            // Empty slots come back as 0xFF or as overlapping "User IR N" leftovers; show a clean default.
            if (name.isEmpty() || name.startsWith("User IR") || name.any { it.code < 32 || it.code > 126 }) "User IR ${i + 1}" else name
        }

    /** Text field ending at a 0 byte; an unwritten field is 0xFF-filled flash, so 0xFF also ends it (no "ÿÿÿ"). */
    fun cString(data: ByteArray, offset: Int, max: Int): String {
        var end = offset
        while (end < minOf(data.size, offset + max) && data[end].toInt() != 0 && data[end].toInt() and 0xFF != 0xFF) end++
        return String(data, offset, end - offset, Charsets.ISO_8859_1)
    }
}

/** Effect categories in the order the editor uses for the "module" byte. */
object Modules {
    val NAMES: List<String> = listOf(
        "DYN", "FREQ", "WAH", "DRV", "AMP", "PRE AMP", "CAB", "IR", "EQ", "MOD", "DLY", "RVB",
        "FX SND", "FX RTN", "FX LOOP", "VOL", "CLONE", "NAM",
    )
    fun index(module: String): Int = NAMES.indexOf(module)
    /**
     * Module byte the pedal stores for a model. A few models the catalog lists under PRE AMP
     * belong to the amp family (code 0x07xxxxxx) and the pedal stores them as AMP (seen in dumps).
     */
    fun byteFor(module: String, code: Int): Int =
        if (module == "PRE AMP" && (code ushr 24) == 0x07) index("AMP") else index(module)
    fun name(index: Int): String = NAMES.getOrNull(index) ?: ""
}

/** Patch styles (tags) offered by the editor. */
val PATCH_STYLES: List<String> = listOf("Rock", "Metal", "Pop", "Blues", "Country", "Jazz", "Fusion", "Folk", "Funk", "Acoustic")

/** Footswitch function codes (shared by patch footswitches and the global EXP/CTRL jack). */
object FsFunctions {
    const val OFF: Int = -1
    const val TAP: Int = 13
    const val BANK_NEXT: Int = 15
    const val BANK_PREV: Int = 16
    const val LOOPER: Int = 17
    const val TUNER: Int = 18
    const val BYPASS: Int = 19
    const val UNIT_MODE: Int = 20
    const val SCENE1: Int = 27
    const val EXP: Int = 41
    const val PATCH_NEXT: Int = 38
    const val PATCH_PREV: Int = 39
    const val DRUM_ONOFF: Int = 48
    const val DRUM: Int = 50

    /** CTRL n (0-based) used by patch footswitch n when it toggles effect slots. */
    fun ctrl(n: Int): Int = if (n == 0) 12 else 31 + n
    fun ctrlIndex(code: Int): Int = when (code) { 12 -> 0; in 32..37 -> code - 31; else -> -1 }

    private val names: Map<Int, String> = buildMap {
        put(OFF, "FS OFF")
        for (i in 0..5) { put(i, "A${i + 1}"); put(6 + i, "B${i + 1}") }
        put(12, "Ctrl 1"); for (i in 2..7) put(30 + i, "Ctrl $i")
        put(TAP, "Tap Tempo"); put(BANK_NEXT, "Bank +"); put(BANK_PREV, "Bank -"); put(LOOPER, "Looper")
        put(TUNER, "Tuner"); put(BYPASS, "Bypass"); put(UNIT_MODE, "Unit Mode")
        for (i in 0..4) put(SCENE1 + i, "Scene ${i + 1}")
        put(PATCH_NEXT, "Patch +"); put(PATCH_PREV, "Patch -"); put(EXP, "EXP 1/2")
        put(42, "Looper Rec/Play"); put(43, "Looper Stop"); put(44, "Looper 1/2 Speed"); put(45, "Looper Reverse")
        put(46, "Looper FX"); put(47, "Looper Undo/Redo"); put(DRUM_ONOFF, "Drum On/Off"); put(49, "Looper Exit"); put(DRUM, "Drum")
        put(51, "Patch"); put(52, "Patch/FX Slot 1"); put(53, "Patch/Scene 2"); put(54, "Patch/Bypass")
    }

    fun name(code: Int): String = names[code] ?: "?"

    /** Options for a patch footswitch besides the effect slots (CTRL). */
    val PATCH_OPTIONS: List<Int> = listOf(SCENE1, SCENE1 + 1, SCENE1 + 2, SCENE1 + 3, TAP, EXP, BYPASS, TUNER, LOOPER, OFF)
    /** Functions with their own MIDI messages (slots, CTRLs and scenes). */
    fun hasMidi(code: Int): Boolean = code in 0..12 || code in 27..37
    /** Options for an external footswitch on the EXP/CTRL jack (MP-350 list). */
    val JACK_OPTIONS: List<Int> = listOf(42, 43, 47, 44, 45, LOOPER, 49, TUNER, DRUM, DRUM_ONOFF, BANK_NEXT, BANK_PREV, TAP,
        PATCH_NEXT, PATCH_PREV, SCENE1, SCENE1 + 1, SCENE1 + 2, SCENE1 + 3, EXP, UNIT_MODE, BYPASS) + (0..11).toList()
    val PATCH_FS_OPTIONS: List<Int> = listOf(51, 52, 53, 54)
}

/** Global settings groups: field n is set with (group << 16 | n) and read at byte n-1 of the group read. */
object GlobalFields {
    // input / output (group 1)
    const val INPUT_L = 1; const val INPUT_R = 2; const val UNBAL_OUT = 3; const val BAL_OUT = 4; const val GND_LIFT = 5
    const val UNBAL_SOURCE = 7; const val FXSEND_SOURCE = 8; const val BYPASS = 9; const val V48 = 10; const val BAL_SOURCE = 11
    const val POWER_ON = 12; const val COMBO_TRS = 13; const val NOCAB_L = 16; const val NOCAB_R = 17
    // usb audio (group 2)
    const val REC12 = 1; const val REC34 = 2; const val REC56 = 3; const val REC78 = 4; const val MONITOR = 5
    const val USB_UNBAL = 6; const val USB_FXSEND = 7; const val USB_BAL = 8
    // midi (group 6)
    const val MIDI_IN_SOURCE = 1; const val MIDI_IN_DIN = 2; const val MIDI_IN_USB = 3; const val MIDI_OUT_DIN = 4
    const val MIDI_OUT_USB = 5; const val CLOCK_OUT_DIN = 6; const val CLOCK_OUT_USB = 7; const val CLOCK_SOURCE = 8
    // display (group 8)
    const val CAB_FOLLOW = 1; const val PATCH_MODE = 2; const val UNIT_MODE = 3; const val BANK_SELECT = 4; const val COLOR = 6
    const val DISPLAY_TIME = 7; const val BRIGHTNESS = 10; const val LED_STRIP = 11; const val STOMP_MODE = 13

    val INPUT_MODES: List<String> = listOf("Electric Guitar", "Acoustic Guitar", "Line")
    val INPUT_R_XLR: List<String> = listOf("Mic", "Line")
    val OUTPUT_MODES: List<String> = listOf("Instrument", "Line")
    val ON_OFF: List<String> = listOf("OFF", "ON")
    val BYPASS_MODES: List<String> = listOf("True Bypass", "DSP Bypass")
    val SOURCES: List<String> = listOf("Normal", "USB Only", "Dry")
    val POWER_ON_MODES: List<String> = listOf("Normal", "Mute")
    val NOCAB_MODES: List<String> = listOf("OFF", "CAB Only", "IR Only", "CAB + IR")
    val USB_SOURCES: List<String> = listOf("Off", "USB Out 1/2", "USB Out 3/4", "USB Out 5/6", "USB Out 7/8")
    /** MIDI In Source: (value, label); 1 is Bluetooth on other models. */
    val MIDI_IN_SOURCES: List<Pair<Int, String>> = listOf(0 to "DIN Only", 2 to "USB Only", 3 to "Mixed")
    val MIDI_CHANNELS: List<String> = (1..16).map { it.toString() } + "Omni"
    val CLOCK_SOURCES: List<String> = listOf("Internal", "DIN", "USB Only", "External", "Mixed")
    val BANK_MODES: List<String> = listOf("Initial", "Wait")
    val JACK_TYPES: List<String> = listOf("EXP 3", "Single FS", "Dual FS")
    val DISPLAY_TIMES: List<String> = listOf("Always On", "1 Min", "5 Min", "10 Min", "20 Min", "30 Min", "40 Min", "50 Min", "60 Min")
    val LED_STRIP_MODES: List<String> = listOf("Normal", "Intensity", "Off")
    val THEME_NAMES: List<String> = listOf("Gold", "Red", "Blue", "Purple", "Cyan", "Green", "Orange")
    val THEME_COLORS: List<Long> = listOf(0xFFF4B755, 0xFFFF4848, 0xFF4F78FF, 0xFF9E55FF, 0xFF4FD3FF, 0xFF85FF48, 0xFFFF8D3B)
    val EQ_OUTPUTS: List<String> = listOf("Unbalanced Output", "Balanced Output", "All Outputs")
}

/** Drum machine pattern names, in pedal order (index = style value). */
val DRUM_STYLES: List<String> = listOf(
    "Metro 1/4", "Metro 2/4", "Metro 3/4", "Metro 4/4", "Metro 5/4", "Metro 6/4", "Metro 7/4", "Metro 6/8", "Metro 7/8", "Metro 9/8",
    "Rock n' Roll", "Classic Rock", "Pop Rock", "Slow Rock", "Rock Shuffle", "Rock Ballad", "Punk", "New Wave", "Hard Rock", "Metal",
    "Classic Funk", "Funk Rock", "Electric Funk", "Soul", "R&B", "Jazz", "Big Band", "Fusion", "Swing", "Dixieland",
    "Blues", "Country", "Country Folk", "Rockabilly", "Bluegrass", "Bossanova", "Rumba", "Samba", "Cha Cha", "Tango",
    "Reggae", "Beguine", "Latin Pop", "Latin Rock", "Latin Dance", "Hip Hop", "Trip Hop", "Techno", "Break Beat", "Drum n' Bass",
    "Waltz", "Polka", "March", "6/8 March", "Army March", "Mazurke", "Musette", "Ska", "New Age", "World",
    "8Beat1", "8Beat2", "8Beat3", "8Beat4", "8Beat5", "8Beat6", "8Beat7", "8Beat8", "8Beat9", "8Beat10",
    "16Beat1", "16Beat2", "16Beat3", "16Beat4", "16Beat5", "16Beat6", "16Beat7", "16Beat8", "16Beat9", "16Beat10",
    "4Beat1", "4Beat2", "4Beat3", "4Beat4", "4Beat5", "4Beat6", "4Beat7", "4Beat8", "4Beat9", "4Beat10",
    "3/4 Beat1", "3/4 Beat2", "6/8 Beat1", "6/8 Beat2", "5/4 Beat", "6/4 Beat", "7/4 Beat", "9/8 Beat", "10/8 Beat", "11/8 Beat",
)
