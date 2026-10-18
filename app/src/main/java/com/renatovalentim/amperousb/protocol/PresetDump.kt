package com.renatovalentim.amperousb.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Full preset as sent by the pedal (cmd 0x01000000, ~6410 bytes). Layout confirmed on an MP-350:
 *  0      u32  preset index
 *  34     char name (NUL-terminated)
 *  196    u32  algorithm code of each of the 12 slots (0xFFFFFFFF = empty)
 *  252    f32  parameters: 252 + scene*1200 + slot*100 + paramId*4  (4 scenes, 12 slots, 25 params)
 *  5052   u8   slot on/off: 5052 + scene*12 + slot
 *  5434   char scene names
 */
class PresetDump(raw: ByteArray) {
    private val data: ByteArray = raw.copyOf()
    private fun bb(): ByteBuffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)

    val index: Int get() = bb().getInt(0)
    val name: String get() = cString(NAME, 32)

    fun slotCode(slot: Int): Int = bb().getInt(SLOT_TABLE + slot * 4)
    fun isEmpty(slot: Int): Boolean = slotCode(slot) == -1
    fun setSlotCode(slot: Int, code: Int) { bb().putInt(SLOT_TABLE + slot * 4, code) }

    fun param(scene: Int, slot: Int, id: Int): Float = bb().getFloat(paramOffset(scene, slot, id))
    fun setParam(scene: Int, slot: Int, id: Int, value: Float) {
        if (id in 0 until PARAMS_PER_SLOT) bb().putFloat(paramOffset(scene, slot, id), value)
    }

    fun isOn(scene: Int, slot: Int): Boolean = data[STATES + scene * SLOTS + slot].toInt() != 0
    fun states(scene: Int): BooleanArray = BooleanArray(SLOTS) { isOn(scene, it) }
    fun setStates(scene: Int, states: BooleanArray) {
        for (s in 0 until SLOTS) data[STATES + scene * SLOTS + s] = if (states[s]) 1 else 0
    }

    /** Patch volume and tempo per scene (u16 at 5100 / 5108). */
    fun volume(scene: Int): Int = bb().getShort(STATES + SCENES * SLOTS + scene * 2).toInt() and 0xFFFF
    fun bpm(scene: Int): Int = bb().getShort(STATES + SCENES * SLOTS + SCENES * 2 + scene * 2).toInt() and 0xFFFF

    fun sceneNames(): List<String> {
        val names = ArrayList<String>()
        val limit = minOf(data.size, SCENE_NAMES + 128)
        var i = SCENE_NAMES
        while (names.size < SCENES && i < limit) {
            var end = i
            while (end < limit && data[end].toInt() != 0) end++
            if (end > i) names += String(data, i, end - i, Charsets.ISO_8859_1)
            i = end + 1
        }
        while (names.size < SCENES) names += "Scene ${names.size + 1}"
        return names
    }

    private fun paramOffset(scene: Int, slot: Int, id: Int) =
        PARAMS + scene.coerceIn(0, SCENES - 1) * SCENE_STRIDE + slot * PARAMS_PER_SLOT * 4 + id * 4

    private fun cString(offset: Int, max: Int): String {
        var end = offset
        while (end < minOf(data.size, offset + max) && data[end].toInt() != 0) end++
        return String(data, offset, end - offset, Charsets.ISO_8859_1)
    }

    companion object {
        const val SLOTS: Int = 12
        const val SCENES: Int = 4
        const val PARAMS_PER_SLOT: Int = 25
        private const val NAME = 34
        private const val SLOT_TABLE = 196
        private const val PARAMS = 252
        private const val SCENE_STRIDE = SLOTS * PARAMS_PER_SLOT * 4 // 1200
        private const val STATES = PARAMS + SCENES * SCENE_STRIDE // 5052
        private const val SCENE_NAMES = 5434
        private const val MIN_SIZE = SCENE_NAMES + 8

        fun parseOrNull(data: ByteArray): PresetDump? = if (data.size >= MIN_SIZE) PresetDump(data) else null
    }
}
