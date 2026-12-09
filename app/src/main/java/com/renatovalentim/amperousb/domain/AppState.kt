package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.data.Alg
import com.renatovalentim.amperousb.data.AlgCatalog
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.FsFunctions
import com.renatovalentim.amperousb.protocol.Modules
import com.renatovalentim.amperousb.protocol.PresetDump

// State shown by the screens and the pure rules around it (moved from ui/AmperoViewModel.kt, unchanged).

/** One block of the signal chain as shown on screen. */
data class SlotView(
    val pos: Int, // chain position 0..11 (A1..B6)
    val slot: Int, // physical slot used in commands
    val code: Int,
    val module: String,
    val alg: Alg?,
    val on: Boolean,
) {
    val empty: Boolean get() = code == -1 || module.isEmpty()
}

data class DrumState(
    val playing: Boolean = false,
    val bpm: Int = 120,
    val volume: Int = 30,
    val sync: Boolean = false,
    val style: Int = 0,
)

/** Raw global setting groups (byte n-1 = field n) plus the EXP/CTRL jack block and the global EQ. */
data class GlobalState(
    val io: IntArray = IntArray(18),
    val usb: IntArray = IntArray(9),
    val midi: IntArray = IntArray(9),
    val display: IntArray = IntArray(13),
    val jackType: Int = 0,
    val jackSingle: Int = FsFunctions.TAP,
    val jackDual: IntArray = intArrayOf(FsFunctions.BANK_PREV, FsFunctions.BANK_NEXT),
    val patchFsFunc: Int = 51,
    val globalTempo: Boolean = false,
    val globalBpm: Int = 120,
    val eqOn: Boolean = false,
    val eqOutput: Int = 0,
    val eq: FloatArray = FloatArray(35),
    val loaded: Set<Int> = emptySet(),
)

data class UiState(
    val connected: Boolean = false,
    val deviceName: String? = null,
    val firmware: String? = null,
    val currentIndex: Int? = null,
    val names: List<String> = emptyList(),
    val styles: List<String> = emptyList(),
    val edited: Boolean = false,
    val preset: PresetDump? = null,
    val presetVersion: Int = 0, // bumps whenever the preset content changes
    val scene: Int = 0,
    val selectedPos: Int? = null,
    val log: List<String> = emptyList(),
    val perBank: Int = 4,
    val langChoice: com.renatovalentim.amperousb.i18n.LangChoice = com.renatovalentim.amperousb.i18n.LangChoice.AUTO,
    val lang: com.renatovalentim.amperousb.i18n.Lang = com.renatovalentim.amperousb.i18n.Lang.EN,
    val drum: DrumState = DrumState(),
    val global: GlobalState = GlobalState(),
    val userTemplates: List<String> = emptyList(),
    val irNames: List<String> = emptyList(),
    val toneNames: List<String> = emptyList(),
    val namNames: List<String> = emptyList(),
    /** Last Sound Clone / NAM read back from the pedal, waiting to be saved as a file. */
    val export: com.renatovalentim.amperousb.protocol.ModelExport? = null,
    /** Captures of the tone picked on TONE3000 being tried on the pedal before one is kept. */
    val t3k: T3kAuditionUi? = null,
    /** IR test round (files from the phone / Drive, or TONE3000), null when none is open. */
    val irAudition: IrAuditionUi? = null,
    val clipboard: SlotClip? = null,
    val toast: String? = null,
) {
    val currentName: String? get() = preset?.name ?: currentIndex?.let { names.getOrNull(it) }

    fun slots(catalog: AlgCatalog): List<SlotView> {
        val p = preset ?: return emptyList()
        return (0 until PresetDump.SLOTS).map { pos ->
            val slot = p.slotAt(pos)
            val empty = p.isEmpty(slot)
            val code = if (empty) -1 else p.slotCode(slot)
            val module = if (empty) "" else catalog.moduleOf(code).ifEmpty { Modules.name(p.module(slot)) }
            SlotView(pos, slot, code, module, catalog[code], !empty && p.isOn(scene, slot))
        }
    }
}

/** A copied block (for paste into another position or patch). */
data class SlotClip(val module: Int, val code: Int, val on: Boolean, val params: FloatArray, val name: String)

/** Plain-text copy of the communication log: the screen shows newest first, the copy reads top to bottom in time. */
object LogExport {
    fun text(newestFirst: List<String>, appVersion: String, firmware: String?): String =
        (listOf("Ampero USB $appVersion · firmware ${firmware ?: "?"}") + newestFirst.asReversed()).joinToString("\n")
}

fun positionLabel(pos: Int): String = if (pos < 6) "A${pos + 1}" else "B${pos - 5}"

/** A .nam (JSON) is converted to the pedal's native blob first; a .bman exported from the pedal goes as is. */
/** Audition list: capture names, the NAM slot used, the capture loaded now and whether work is running. */
data class T3kAuditionUi(
    val names: List<String>, val slot: Int, val current: Int?, val busy: Boolean,
    /** NAM slot → capture index saved there in this round. */
    val saved: Map<Int, Int> = emptyMap(),
    /** Name of the NAM the test slot held before the round (null when it was empty). */
    val originalName: String? = null,
    /** The slot's current NAM is being read back (taps are queued, downloads already run). */
    val readingSlot: Boolean = false,
    /** NAM slot → name it was saved with (the TONE3000 name or the one typed). */
    val savedNames: Map<Int, String> = emptyMap(),
)

/** Pure decisions of the TONE3000 audition (tested without a pedal). */
object NamAudition {
    class Target(val pos: Int, val place: Boolean)

    enum class End { LEAVE, RELOAD_KEPT, RESTORE_BACKUP, CLEAR }

    /** Time the pedal needs to take a NAM import before the block can reload it. */
    const val IMPORT_SETTLE_MS: Long = 1500

    /** Order the captures are fetched in the background: the list from the top. */
    fun prefetchOrder(count: Int): List<Int> = (0 until count).toList()

    /** NAM names on the pedal: printable ASCII, at most 16 characters. */
    const val NAME_MAX: Int = 16
    /** Accents are dropped, not the letters ("Ação" → "Acao"); anything else outside ASCII goes away. */
    fun cleanName(name: String): String = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD)
        .filter { it >= ' ' && it.code < 127 }.trim().take(NAME_MAX).trim()

    /** What the test slot needs when the round ends. */
    fun finish(keptIndex: Int?, loadedIndex: Int?, hasBackup: Boolean): End = when {
        keptIndex != null -> if (keptIndex == loadedIndex) End.LEAVE else End.RELOAD_KEPT
        hasBackup -> End.RESTORE_BACKUP
        else -> End.CLEAR
    }

    /** Saving over a slot that holds a NAM not saved in this round asks first. */
    fun needsConfirm(namNames: List<String>, target: Int, savedThisRound: Map<Int, Int>, testSlot: Int, testSlotOriginal: String?): Boolean = when {
        target in savedThisRound -> false
        target == testSlot -> testSlotOriginal != null // the NAM it held before the round would be lost
        else -> !slotIsEmpty(namNames, target)
    }

    /** Name shown when asking to replace [target]. */
    fun replacedName(namNames: List<String>, target: Int, testSlot: Int, testSlotOriginal: String?): String =
        if (target == testSlot) testSlotOriginal.orEmpty() else namNames.getOrNull(target).orEmpty()

    /** An unused NAM slot reads back as the default "NAM n" name (see Commands.parseNamNames). */
    fun slotIsEmpty(namNames: List<String>, slot: Int): Boolean = namNames.getOrNull(slot)?.let { it == "NAM ${slot + 1}" } ?: true

    /** First NAM block of the patch (any slot), else the first free position (a block is placed there), else null. */
    fun target(p: PresetDump, namModule: Int): Target? {
        (0 until PresetDump.SLOTS).firstOrNull { pos -> p.slotAt(pos).let { !p.isEmpty(it) && p.module(it) == namModule } }?.let { return Target(it, false) }
        return (0 until PresetDump.SLOTS).firstOrNull { pos -> p.isEmpty(p.slotAt(pos)) }?.let { Target(it, true) }
    }
}

internal fun namImportFrames(slot: Int, fileName: String, file: ByteArray, name: String? = null): List<ByteArray> {
    val (n, blob) = namBlob(fileName, file, name)
    return Commands.importNam(slot, n, blob)
}

/** Name and pedal blob of a .nam / .bman file: a .nam is converted to the pedal's BMAN format. */
internal fun namBlob(fileName: String, file: ByteArray, name: String? = null): Pair<String, ByteArray> {
    val clean = com.renatovalentim.amperousb.protocol.ToneCatch.cleanName(fileName)
    val chosen = name?.let { NamAudition.cleanName(it) }?.ifBlank { null } // a name the user typed wins over the file's
    if (!com.renatovalentim.amperousb.protocol.NamConverter.looksLikeNam(file)) return (chosen ?: clean) to file
    val c = com.renatovalentim.amperousb.protocol.NamConverter.convert(String(file, Charsets.UTF_8))
    return (chosen ?: c.name.ifBlank { clean }) to c.blob
}

/** "A30-5" style label. */
fun patchLabel(index: Int, perBank: Int): String = "A%02d-%d".format(index / perBank + 1, index % perBank + 1)


/** IR test round on screen: [slot] is the free user IR slot used to play each candidate. */
data class IrAuditionUi(
    val names: List<String>,
    val slot: Int,
    val current: Int? = null,
    val busy: Boolean = false,
    /** Saved so far: user IR slot → candidate index. */
    val saved: Map<Int, Int> = emptyMap(),
    val savedNames: Map<Int, String> = emptyMap(),
    /** Candidates that are not usable WAVs (or failed to download). */
    val failed: Set<Int> = emptySet(),
)

/** User IR slots that hold nothing (the pedal names them "User IR n" or leaves them blank). */
fun irSlotIsEmpty(irNames: List<String>, slot: Int): Boolean =
    irNames.getOrNull(slot)?.trim().let { it.isNullOrEmpty() || it.startsWith("User IR") }
