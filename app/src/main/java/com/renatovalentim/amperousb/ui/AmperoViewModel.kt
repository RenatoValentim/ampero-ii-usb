package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import com.renatovalentim.amperousb.data.Alg
import com.renatovalentim.amperousb.data.AlgCatalog
import com.renatovalentim.amperousb.protocol.AmperoMessage
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.ExpRange
import com.renatovalentim.amperousb.protocol.FsFunctions
import com.renatovalentim.amperousb.protocol.MidiMsg
import com.renatovalentim.amperousb.protocol.Modules
import com.renatovalentim.amperousb.protocol.PresetDump
import com.renatovalentim.amperousb.transport.AmperoConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import com.renatovalentim.amperousb.data.UserModels
import java.nio.ByteBuffer
import java.nio.ByteOrder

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

class AmperoViewModel(app: Application) : AndroidViewModel(app), AmperoConnection.Listener, EditorHost {

    override val catalog: AlgCatalog = AlgCatalog.load(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private val prefs = app.getSharedPreferences("ampero", Context.MODE_PRIVATE)
    private val connection = AmperoConnection(app, this)
    private val main = Handler(Looper.getMainLooper())

    init {
        com.renatovalentim.amperousb.cloud.UrlHttp.trace = { line -> main.post { if (!cleared) log(line) } }
        prefs.edit().remove(com.renatovalentim.amperousb.data.DeviceSession.LEGACY_KEY).apply() // old cache had no device
        _state.update { it.copy(perBank = prefs.getInt("perBank", 4)) }
        refreshLang()
        _state.update { it.copy(preset = offlinePatch()) } // usable before any pedal is connected
        connection.start()
    }

    /** True after onCleared: background work (TONE3000 download) must not post back into a dead ViewModel. */
    @Volatile private var cleared: Boolean = false

    override fun onCleared() {
        cleared = true
        main.removeCallbacksAndMessages(null) // pending delayed sends must not outlive the ViewModel
        connection.stop()
        com.renatovalentim.amperousb.cloud.UrlHttp.trace = null // a static hook must not keep the ViewModel alive
    }

    private fun send(frames: List<ByteArray>): Boolean = connection.send(frames)

    /**
     * A change the user makes in the editor: sent to the pedal when connected, applied only on screen
     * otherwise (like the Stage app, everything can be explored without the pedal). Things that only
     * exist on the pedal (patch list, save, models, factory reset) keep using [send].
     */
    private fun edit(frames: List<ByteArray>): Boolean = if (_state.value.connected) send(frames) else true
    private fun bump() = _state.update { it.copy(presetVersion = it.presetVersion + 1) }
    private inline fun withPreset(block: (PresetDump) -> Unit) { _state.value.preset?.let { block(it); bump() } }
    override fun toast(msg: String?): Unit = _state.update { it.copy(toast = msg) }

    // ------------------------------------------------------------------ patches

    override fun reconnect() { connection.scan() }

    /** Loads a patch like the editor: select, then fetch its data. */
    override fun selectPatch(index: Int) {
        val i = index.mod(Commands.PRESET_COUNT)
        if (send(Commands.selectPatch(i))) {
            _state.update { it.copy(currentIndex = i, edited = false, scene = 0) }
            main.postDelayed({ send(Commands.loadPatchData(i)) }, 200)
            log("→ patch ${label(i)}")
        }
    }

    override fun next(): Unit = _state.value.currentIndex?.let { selectPatch(it + 1) } ?: refreshAll()
    override fun previous(): Unit = _state.value.currentIndex?.let { selectPatch(it - 1) } ?: refreshAll()

    fun refreshAll() {
        send(Commands.requestCurrentIndex())
        send(Commands.requestScene())
    }

    fun loadNames() {
        log("Pedindo lista de patches…")
        send(Commands.requestPresetList())
    }

    override fun savePatch(index: Int, name: String) {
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

    override fun renamePatch(index: Int, name: String) {
        if (send(Commands.renamePatch(index, name))) {
            _state.update { s -> s.copy(names = s.names.toMutableList().also { if (index in it.indices) it[index] = name }) }
            if (index == _state.value.currentIndex) withPreset { it.name = name }
            log("→ renomear ${label(index)} \"$name\"")
        }
    }

    override fun setStyle(index: Int, style: String) {
        if (send(Commands.setStyle(index, style))) {
            _state.update { s -> s.copy(styles = s.styles.toMutableList().also { if (index in it.indices) it[index] = style }) }
        }
    }

    override fun copyPatch(dst: Int, src: Int) {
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

    override fun deletePatch(index: Int) {
        if (send(Commands.deletePatch(index))) {
            _state.update { s -> s.copy(names = s.names.toMutableList().also { if (index in it.indices) it[index] = "Empty" }) }
            log("→ apagar ${patchLabel(index, _state.value.perBank)}")
            if (index == _state.value.currentIndex) main.postDelayed({ send(Commands.loadPatchData(index)) }, 300)
            main.postDelayed({ loadNames() }, 600)
        }
    }

    // ------------------------------------------------------------------- scenes

    override fun selectScene(scene: Int) {
        if (edit(Commands.selectScene(scene))) {
            _state.update { it.copy(scene = scene, presetVersion = it.presetVersion + 1) }
            log("→ cena ${scene + 1}")
        }
    }

    override fun renameScene(scene: Int, name: String) {
        if (edit(Commands.setSceneName(scene, name))) withPreset { it.setSceneName(scene, name) }
    }

    override fun setPatchVolume(v: Int) {
        val s = _state.value
        if (edit(Commands.setPatchVolume(s.scene, v))) withPreset { it.setVolume(s.scene, v) }
    }

    override fun setPatchBpm(v: Int) {
        val s = _state.value
        if (s.global.globalTempo) {
            if (edit(Commands.setGlobalBpm(v))) _state.update { it.copy(global = it.global.copy(globalBpm = v)) }
            return
        }
        if (edit(Commands.setPatchBpm(s.scene, v))) withPreset { it.setBpm(s.scene, v) }
    }

    override fun shownBpm(s: UiState): Int? = if (s.global.globalTempo) s.global.globalBpm else s.preset?.bpm(s.scene)

    // -------------------------------------------------------------------- chain

    /** Empty patch (as the pedal sends one) to edit while no pedal is connected. */
    private fun offlinePatch(): PresetDump? = try {
        getApplication<Application>().assets.open("empty_patch.bin").use { PresetDump.parseOrNull(it.readBytes()) }
    } catch (e: java.io.IOException) { null }

    override fun selectPos(pos: Int?): Unit = _state.update { it.copy(selectedPos = pos) }

    override fun toggleSlot(slot: Int) {
        val s = _state.value
        val p = s.preset ?: return
        if (p.isEmpty(slot)) return
        val states = p.setOn(s.scene, slot, !p.isOn(s.scene, slot))
        edit(Commands.setSlotStates(s.scene, states))
        bump()
        log("→ bloco ${p.positionOf(slot) + 1} ${if (states[slot]) "ligado" else "desligado"}")
    }

    override fun setParam(slot: Int, id: Int, value: Float) {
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

    override fun clearPos(pos: Int) {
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
    override fun moveBlock(from: Int, to: Int) {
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

    override fun copyBlock(pos: Int) {
        val s = _state.value
        val p = s.preset ?: return
        val slot = p.slotAt(pos)
        if (p.isEmpty(slot)) return
        val params = FloatArray(PresetDump.PARAMS_PER_SLOT) { p.param(s.scene, slot, it) }
        _state.update { it.copy(clipboard = SlotClip(p.module(slot), p.slotCode(slot), p.isOn(s.scene, slot), params,
            catalog[p.slotCode(slot)]?.name ?: "")) }
        toast(tr("Bloco copiado"))
    }

    override fun pasteBlock(pos: Int) {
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

    // ------------------------------------------------------------------ routing

    override fun applyTemplate(id: Int) {
        if (_state.value.scene != 0) { toast(tr("Mude o routing na Cena 1")); return }
        if (send(Commands.applyTemplate(id))) log("→ routing: ${com.renatovalentim.amperousb.protocol.Routing.TEMPLATES.getOrElse(id) { "user ${id - 4}" }}")
    }

    override fun saveUserTemplate(slot: Int, name: String) {
        if (send(Commands.saveUserTemplate(slot, name))) main.postDelayed({ send(Commands.requestTemplateList()) }, 300)
    }

    override fun requestTemplates(): Boolean = send(Commands.requestTemplateList())

    override fun setRouteInput(chain: Int, source: Int) {
        if (edit(Commands.setRouteInput(chain, source))) withPreset { it.routing.setInput(chain, source) }
    }

    override fun setRouteOutput(chain: Int, dest: Int) {
        if (edit(Commands.setRouteOutput(chain, dest))) withPreset { it.routing.setOutput(chain, dest) }
    }

    override fun setRouteInputParam(chain: Int, param: Int, value: Float) {
        val v = com.renatovalentim.amperousb.protocol.Routing.clampInputParam(param, value)
        if (edit(Commands.setRouteInputParam(chain, param, v))) withPreset { it.routing.setInputParam(chain, param, v) }
    }

    override fun setRouteOutputParam(chain: Int, param: Int, value: Float) {
        val v = com.renatovalentim.amperousb.protocol.Routing.clampOutputParam(param, value)
        if (edit(Commands.setRouteOutputParam(chain, param, v))) withPreset { it.routing.setOutputParam(chain, param, v) }
    }

    override fun setSplitNode(addr: Int) { if (edit(Commands.setSplitNode(addr))) withPreset { it.routing.setSplit(addr) } }
    override fun setMixNode(addr: Int) { if (edit(Commands.setMixNode(addr))) withPreset { it.routing.setMix(addr) } }
    override fun setSplitMode(mode: Int) {
        if (edit(Commands.setSplitMode(mode))) withPreset { p ->
            p.routing.setSplitMode(mode)
            val d = if (mode == 0) floatArrayOf(100f, 100f, 46f) else floatArrayOf(100f, 0f, 100f, 0f)
            for (i in 0 until 10) p.routing.setSplitParam(i, d.getOrElse(i) { 0f })
        }
    }
    /** The pedal crashes on out-of-range routing values, so they are always clamped to the editor's ranges. */
    override fun setSplitParam(i: Int, v: Float) {
        val mode = _state.value.preset?.routing?.splitMode ?: 0
        val c = com.renatovalentim.amperousb.protocol.Routing.clampSplitParam(mode, i, v)
        if (edit(Commands.setSplitParam(i, c))) withPreset { it.routing.setSplitParam(i, c) }
    }
    override fun setMixParam(i: Int, v: Float) {
        val c = com.renatovalentim.amperousb.protocol.Routing.clampMixParam(i, v)
        if (edit(Commands.setMixParam(i, c))) withPreset { it.routing.setMixParam(i, c) }
    }

    fun requestIrNames() = send(Commands.requestIrNames())
    fun requestToneNames() = send(Commands.requestToneNames())
    fun requestNamNames() = send(Commands.requestNamNames())
    fun exportTone(slot: Int) { send(Commands.requestToneExport(slot)) }
    fun exportNam(slot: Int) { send(Commands.requestNamExport(slot)) }
    fun clearExport() = _state.update { it.copy(export = null) }

    /** FX Select shows names in a list (true) or pictures in a grid (false); remembered across launches. */
    var fxListView: Boolean
        get() = prefs.getBoolean("fxListView", false)
        set(v) { prefs.edit().putBoolean("fxListView", v).apply() }

    // ------------------------------------------------------------------ TONE3000
    var tone3000ClientId: String
        get() = prefs.getString("t3kClientId", "").orEmpty()
        set(v) { prefs.edit().putString("t3kClientId", v.trim()).apply() }

    /** Starts the Select flow for a NAM slot; returns the URL to open in the browser, or null without a key. */
    fun tone3000Start(slot: Int): String? {
        val id = tone3000ClientId
        if (id.isBlank()) return null
        val verifier = com.renatovalentim.amperousb.cloud.Tone3000.newVerifier()
        val st = com.renatovalentim.amperousb.cloud.Tone3000.newState()
        // kept in prefs: the app may be killed while the browser is open
        prefs.edit().putString("t3kVerifier", verifier).putString("t3kState", st).putInt("t3kSlot", slot).apply()
        return com.renatovalentim.amperousb.cloud.Tone3000.authorizeUrl(id, verifier, st)
    }

    /** Redirect back from tone3000.com: download the A2 model, convert it and send it to the pending slot. */
    fun tone3000Callback(uri: String, http: com.renatovalentim.amperousb.cloud.Http = com.renatovalentim.amperousb.cloud.UrlHttp) {
        val cb = com.renatovalentim.amperousb.cloud.Tone3000.parseCallback(uri) ?: return
        val expected = prefs.getString("t3kState", null)
        val verifier = prefs.getString("t3kVerifier", null)
        val slot = prefs.getInt("t3kSlot", -1)
        prefs.edit().remove("t3kState").remove("t3kVerifier").remove("t3kSlot").apply() // one use only
        if (cb.canceled) { toast(tr("Seleção no TONE3000 cancelada")); return }
        if (expected == null || verifier == null || cb.state != expected) { toast(tr("Resposta do TONE3000 não confere; tente de novo")); return }
        if (cb.error != null || cb.code == null || cb.toneId == null || slot !in 0 until UserModels.TONE_COUNT) {
            toast("TONE3000: " + (cb.error ?: tr("nenhum tom escolhido"))); return
        }
        val clientId = tone3000ClientId
        toast(tr("Baixando do TONE3000…"))
        t3kWork {
            val session = com.renatovalentim.amperousb.cloud.tone3000Login(http, clientId, verifier, cb.code, cb.toneId)
            if (!cleared) main.post { if (!cleared) auditionStart(session, slot, http) }
            null
        }
    }

    // ------------------------------------------------------------------ TONE3000 audition
    // Every capture of the tone can be tried on the pedal before keeping one: the chosen NAM slot is
    // backed up, each tap loads that capture into it and points the current patch at it (unsaved), so the
    // user plays through it. "Salvar em…" copies the capture being played to any NAM slot (several can be
    // kept in one round); "Concluir" puts the test slot back unless a capture was saved into it.

    private class Audition(
        val session: com.renatovalentim.amperousb.cloud.Tone3000Session, val slot: Int,
        val http: com.renatovalentim.amperousb.cloud.Http, val wasEmpty: Boolean,
    ) {
        var backup: com.renatovalentim.amperousb.protocol.ModelExport? = null
        var placedPos: Int? = null
        /** Downloads by capture index, started in the background as soon as the list opens (see prefetch). */
        val files = java.util.concurrent.ConcurrentHashMap<Int, java.util.concurrent.FutureTask<ByteArray>>()
        /** Converted pedal blobs (name, BMAN) by capture index: converting a large .nam once is enough. */
        val blobs = java.util.concurrent.ConcurrentHashMap<Int, Pair<String, ByteArray>>()
        val converting = java.util.concurrent.ConcurrentHashMap<Int, java.util.concurrent.FutureTask<Pair<String, ByteArray>>>()
        @Volatile var ended = false
        /** Capture tapped while the slot's current NAM was still being read back: tried as soon as it arrives. */
        var pendingTry: Int? = null
        var generation = 0
        /** Capture saved into the test slot itself (it must still be there when the round ends). */
        var keptIndex: Int? = null
        var keptName: String? = null
    }
    private var audition: Audition? = null

    private fun auditionStart(session: com.renatovalentim.amperousb.cloud.Tone3000Session, slot: Int, http: com.renatovalentim.amperousb.cloud.Http) {
        val wasEmpty = NamAudition.slotIsEmpty(_state.value.namNames, slot)
        val a = Audition(session, slot, http, wasEmpty)
        audition?.ended = true
        audition = a
        auditionPrefetch(a)
        val names = session.models.map { it.name.ifBlank { "TONE3000" } }
        val original = if (wasEmpty) null else _state.value.namNames.getOrNull(slot)
        _state.update { it.copy(t3k = T3kAuditionUi(names, slot, current = null, busy = false, originalName = original, readingSlot = !wasEmpty)) }
        if (!wasEmpty) {
            // the slot already holds a NAM: read it back first, so "Cancelar" can restore it
            if (!send(Commands.requestNamExport(slot))) { auditionAbort(tr("Pedaleira desconectada")); return }
            main.postDelayed({ if (audition === a && a.backup == null) auditionAbort(tr("Não foi possível ler o NAM atual do slot; nada foi alterado")) }, 6000)
        }
    }

    /** NAM read back while auditioning: it is the backup, not a file to save. Returns true when consumed. */
    private fun auditionBackup(e: com.renatovalentim.amperousb.protocol.ModelExport): Boolean {
        val a = audition ?: return false
        if (a.wasEmpty || a.backup != null || e.slot != a.slot) return false
        a.backup = e
        _state.update { s -> s.copy(t3k = s.t3k?.copy(readingSlot = false)) }
        a.pendingTry?.let { a.pendingTry = null; auditionTry(it) }
        return true
    }

    private fun auditionAbort(msg: String) {
        audition?.ended = true
        audition = null
        _state.update { it.copy(t3k = null) }
        toast(msg)
    }

    /** Tap on a capture: download (once), load into the slot and make the current patch play it. */
    fun auditionTry(index: Int) {
        val a = audition ?: return
        val ui = _state.value.t3k ?: return
        if (ui.busy || index !in a.session.models.indices) return
        if (!a.wasEmpty && a.backup == null) {
            // the slot's own NAM is still being read back (needed for "Concluir"): the download already runs,
            // and this capture goes to the pedal the moment the backup arrives
            a.pendingTry = index
            _state.update { s -> s.copy(t3k = s.t3k?.copy(current = index)) }
            return
        }
        val gen = ++a.generation
        _state.update { s -> s.copy(t3k = s.t3k?.copy(current = index, busy = true)) }
        t3kWork(onFail = { if (audition === a && gen == a.generation) _state.update { s -> s.copy(t3k = s.t3k?.copy(busy = false)) } }) {
            val t0 = System.currentTimeMillis()
            val (name, blob) = auditionBlob(a, index)
            val frames = Commands.importNam(a.slot, name, blob)
            val t1 = System.currentTimeMillis()
            if (!cleared) main.post {
                if (cleared || audition !== a || gen != a.generation) return@post
                if (!send(frames)) { auditionAbort(tr("Pedaleira desconectada")); return@post }
                val t2 = System.currentTimeMillis()
                // the pedal needs the import to finish before the block reloads the model
                main.postDelayed({
                    if (audition !== a || gen != a.generation) return@postDelayed
                    val msg = auditionPoint(a)
                    _state.update { s -> s.copy(t3k = s.t3k?.copy(busy = false)) }
                    requestNamNames()
                    log(trf("TONE3000: captura %d pronta em %d ms (download/conversão %d ms, envio %d ms)", index + 1,
                        System.currentTimeMillis() - t0, t1 - t0, t2 - t1))
                    msg?.let { toast(it) }
                }, NamAudition.IMPORT_SETTLE_MS)
            }
            null
        }
    }

    /** Download of capture [index], shared by the prefetch and a tap (never fetched twice). */
    private fun auditionFile(a: Audition, index: Int): java.util.concurrent.FutureTask<ByteArray> =
        a.files.computeIfAbsent(index) { java.util.concurrent.FutureTask { com.renatovalentim.amperousb.cloud.tone3000Fetch(a.http, a.session, a.session.models[index]) } }

    /** Converted capture [index] (name, pedal blob); blocks until downloaded. Off the main thread only. */
    private fun auditionBlob(a: Audition, index: Int): Pair<String, ByteArray> = a.blobs[index] ?: run {
        // one conversion per capture even when the prefetch and a tap ask at the same time (it ran twice before)
        val task = a.converting.computeIfAbsent(index) {
            java.util.concurrent.FutureTask {
                val download = auditionFile(a, index)
                val t0 = System.currentTimeMillis()
                download.run() // no-op when already running or done
                val file = try { download.get() } catch (e: java.util.concurrent.ExecutionException) { throw (e.cause ?: e) }
                val t1 = System.currentTimeMillis()
                val out = namBlob("${a.session.models[index].name.ifBlank { "TONE3000" }}.nam", file)
                a.blobs[index] = out
                val t2 = System.currentTimeMillis()
                main.post { log(trf("TONE3000: captura %d baixada (%d KB) em %d ms, convertida em %d ms", index + 1, file.size / 1024, t1 - t0, t2 - t1)) }
                out
            }
        }
        task.run()
        try { task.get() } catch (e: java.util.concurrent.ExecutionException) { a.converting.remove(index, task); throw (e.cause ?: e) }
    }

    /**
     * Starts downloading and converting every capture as soon as the list opens, the first ones first, so the
     * first tap only has to send to the pedal (regression: the first capture took long, the next ones were instant).
     */
    private fun auditionPrefetch(a: Audition) {
        Thread {
            for (i in NamAudition.prefetchOrder(a.session.models.size)) {
                if (a.ended || cleared) break
                try { auditionBlob(a, i) } catch (e: Exception) { /* a tap retries and shows the error */ }
            }
        }.apply { isDaemon = true; name = "t3k-prefetch" }.start()
    }

    /** Points a NAM block of the current patch at the slot (placing one if needed); returns a message on failure. */
    private fun auditionPoint(a: Audition): String? {
        val s = _state.value
        val p = s.preset ?: return tr("Abra um patch para ouvir a captura")
        val code = UserModels.NAM_BASE + a.slot
        val alg = catalog[code] ?: return null
        val module = Modules.byteFor(alg.module, code)
        val target = NamAudition.target(p, module) ?: return tr("Sem posição livre no patch para um bloco NAM")
        val slot = p.slotAt(target.pos)
        if (!edit(Commands.setAlgorithm(slot, module, code, true))) return tr("Pedaleira desconectada")
        if (target.place && a.placedPos == null) a.placedPos = target.pos
        p.setSlot(slot, module, code)
        if (target.place) { alg.widgets.forEach { w -> p.setParamAllScenes(slot, w.id, w.default) }; p.setOn(0, slot, true) }
        _state.update { it.copy(selectedPos = target.pos, edited = true, presetVersion = it.presetVersion + 1) }
        return null
    }

    /** "Salvar em…": the capture being played goes to [target] (any NAM slot); the round goes on. */
    fun auditionSaveTo(target: Int, typedName: String? = null) {
        val a = audition ?: return
        val ui = _state.value.t3k ?: return
        val i = ui.current ?: return
        val file = a.files[i]?.takeIf { it.isDone }?.let { runCatching { it.get() }.getOrNull() } ?: return
        if (ui.busy || target !in 0 until UserModels.TONE_COUNT) return
        val name = typedName?.let { NamAudition.cleanName(it) }?.ifBlank { null } ?: NamAudition.cleanName(a.session.models[i].name.ifBlank { "TONE3000" })
        val saved = ui.saved + (target to i)
        val savedNames = ui.savedNames + (target to name)
        if (target == a.slot) {
            // already loaded there: keep it for "Concluir" and give it the chosen name
            a.keptIndex = i; a.keptName = name
            if (!send(Commands.renameNam(target, name))) { toast(tr("Pedaleira desconectada")); return }
            _state.update { s -> s.copy(t3k = s.t3k?.copy(saved = saved, savedNames = savedNames)) }
            main.postDelayed({ requestNamNames() }, 400)
            toast(trf("NAM \"%s\" salvo no slot %d", name, target + 1)); return
        }
        // the converted blob is cached: no conversion of a large .nam on the main thread
        val frames = try { a.blobs[i]?.let { Commands.importNam(target, name, it.second) } ?: namImportFrames(target, "$name.nam", file, name) } catch (e: Exception) { toast(e.message); return }
        if (!send(frames)) { toast(tr("Pedaleira desconectada")); return }
        _state.update { s -> s.copy(t3k = s.t3k?.copy(saved = saved, savedNames = savedNames, busy = true)) }
        main.postDelayed({
            if (audition === a) _state.update { s -> s.copy(t3k = s.t3k?.copy(busy = false)) }
            requestNamNames()
            toast(trf("NAM \"%s\" salvo no slot %d", name, target + 1))
        }, 1500)
    }

    /** "Concluir": the test slot goes back to what it had, unless a capture was saved into it. */
    fun auditionFinish() {
        val a = audition ?: return
        a.ended = true
        val ui = _state.value.t3k
        audition = null
        _state.update { it.copy(t3k = null) }
        if (a.generation == 0) { toast(tr("Seleção no TONE3000 cancelada")); return } // nothing was loaded yet
        val kept = a.keptIndex
        val ok = when (NamAudition.finish(kept, ui?.current, a.backup != null)) {
            NamAudition.End.LEAVE -> true
            NamAudition.End.RELOAD_KEPT -> a.files[kept!!]?.takeIf { it.isDone }?.let { runCatching { it.get() }.getOrNull() }?.let { f ->
                send(namImportFrames(a.slot, "${a.session.models[kept].name.ifBlank { "TONE3000" }}.nam", f, a.keptName)) } ?: false
            NamAudition.End.RESTORE_BACKUP -> a.backup!!.let { b -> send(Commands.importNam(a.slot, b.name, b.file)) }
            NamAudition.End.CLEAR -> send(Commands.deleteNam(a.slot))
        }
        if (kept == null) a.placedPos?.let { clearPos(it) }
        main.postDelayed({ requestNamNames() }, 1500)
        val n = ui?.saved?.size ?: 0
        toast(when {
            !ok -> tr("Pedaleira desconectada")
            n > 0 -> trf("%d captura(s) salva(s)", n)
            else -> tr("Slot NAM restaurado")
        })
    }

    /** Runs network work off the main thread; a non-null result (or error) is shown as a toast. */
    private fun t3kWork(onFail: () -> Unit = {}, block: () -> String?) {
        Thread {
            var failed = true
            val msg = try { block().also { failed = false } }
            catch (e: com.renatovalentim.amperousb.cloud.Tone3000.Tone3000Exception) { e.message }
            catch (e: com.renatovalentim.amperousb.protocol.NamConverter.NamException) { e.message }
            catch (e: com.renatovalentim.amperousb.protocol.ToneCatch.ToneException) { e.message }
            catch (e: java.io.IOException) { tr("Sem conexão com o TONE3000") }
            if (!cleared) main.post { if (!cleared) { if (failed) onFail(); if (msg != null) toast(msg) } }
        }.start()
    }
    fun importNam(slot: Int, fileName: String, file: ByteArray): String? {
        val frames = try {
            namImportFrames(slot, fileName, file)
        } catch (e: com.renatovalentim.amperousb.protocol.ToneCatch.ToneException) {
            return e.message ?: tr("Arquivo inválido")
        } catch (e: com.renatovalentim.amperousb.protocol.NamConverter.NamException) {
            return e.message ?: tr("Arquivo .nam inválido")
        }
        if (!send(frames)) return tr("Pedaleira desconectada")
        main.postDelayed({ requestNamNames() }, 1500)
        return null
    }

    /** Sends a user IR (WAV file contents) to slot 0..49. Returns an error text or null when it was sent. */
    fun importIr(userSlot: Int, fileName: String, wav: ByteArray): String? {
        val frames = try { Commands.importUserIr(userSlot, fileName, wav) } catch (e: com.renatovalentim.amperousb.protocol.IrImport.WavException) {
            return e.message ?: tr("Arquivo inválido")
        }
        if (!send(frames)) return tr("Pedaleira desconectada")
        main.postDelayed({ requestIrNames() }, 1500)
        return null
    }
    fun importTone(slot: Int, fileName: String, file: ByteArray): String? {
        val frames = try { Commands.importTone(slot, com.renatovalentim.amperousb.protocol.ToneCatch.cleanName(fileName), file) } catch (e: com.renatovalentim.amperousb.protocol.ToneCatch.ToneException) {
            return e.message ?: tr("Arquivo inválido")
        }
        if (!send(frames)) return tr("Pedaleira desconectada")
        main.postDelayed({ requestToneNames() }, 1500)
        return null
    }
    fun renameUserIr(userSlot: Int, name: String) { if (send(Commands.renameUserIr(userSlot, name))) main.postDelayed({ requestIrNames() }, 400) }
    fun deleteUserIr(userSlot: Int) { if (send(Commands.deleteUserIr(userSlot))) main.postDelayed({ requestIrNames() }, 400) }
    fun renameTone(id: Int, name: String) { if (send(Commands.renameTone(id, name))) main.postDelayed({ requestToneNames() }, 400) }
    fun deleteTone(id: Int) { if (send(Commands.deleteTone(id))) main.postDelayed({ requestToneNames() }, 400) }
    /** Names of the user IR / Sound Clone / NAM models, shown in the blocks. */
    fun renameNam(slot: Int, name: String) { if (send(Commands.renameNam(slot, name))) main.postDelayed({ requestNamNames() }, 400) }
    fun deleteNam(slot: Int) { if (send(Commands.deleteNam(slot))) main.postDelayed({ requestNamNames() }, 400) }
    fun requestModelNames() { requestIrNames(); requestToneNames(); requestNamNames() }

    /** Name for a block: the real name of user IR / Clone / NAM models, the catalog name otherwise. */
    override fun nameOf(s: UiState, code: Int): String =
        UserModels.displayName(code, catalog[code]?.name ?: trf("Efeito 0x%08X", code), s.irNames, s.toneNames, s.namNames)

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

    /** 0 = global settings, 1 = all patches, 2 = everything (0x05000006). */
    fun factoryReset(kind: Int) {
        if (send(Commands.factoryReset(kind))) {
            toast(tr("Restaurando padrão de fábrica…"))
            main.postDelayed({ refreshAll() }, 3000)
        }
    }

    fun clearLog() = _state.update { it.copy(log = emptyList()) }

    /** A line from a screen (e.g. the USB audio test) into the communication log. */
    fun note(line: String) = log(line)

    /** Whole log as plain text for the clipboard (oldest first, with the app and pedal versions). */
    fun logText(appVersion: String): String = LogExport.text(_state.value.log, appVersion, _state.value.firmware)

    fun label(index: Int): String {
        val name = _state.value.names.getOrNull(index)
        return patchLabel(index, _state.value.perBank) + (name?.let { " · $it" } ?: "")
    }

    // ------------------------------------------------------------- listener

    /** Pedal whose data is on screen (patch names, user models); another pedal replaces all of it. */
    private var sessionDevice: String? = null

    override fun onStatus(connected: Boolean, deviceName: String?) {
        _state.update { it.copy(connected = connected, deviceName = deviceName) }
        if (connected) {
            if (com.renatovalentim.amperousb.data.DeviceSession.isNewDevice(sessionDevice, deviceName)) {
                sessionDevice = deviceName
                val cached = com.renatovalentim.amperousb.data.DeviceSession.cachedNames(
                    prefs.getString(com.renatovalentim.amperousb.data.DeviceSession.namesKey(deviceName), null), Commands.PRESET_COUNT)
                _state.update { it.copy(names = cached, styles = emptyList(), preset = null, currentIndex = null,
                    irNames = emptyList(), toneNames = emptyList(), namNames = emptyList(), presetVersion = it.presetVersion + 1) }
            }
            send(Commands.requestFirmware())
            refreshAll()
            loadNames() // always: the list on screen must be the connected pedal's
            main.postDelayed({
                send(Commands.requestDrum())
                send(Commands.requestGlobal(Commands.G_CONTROL))
                requestModelNames()
            }, 400)
        }
    }

    override fun onMessage(msg: AmperoMessage) {
        val d = msg.data
        fun u8(i: Int) = d[i].toInt() and 0xFF
        fun s8(i: Int) = d[i].toInt()
        when (msg.cmd) {
            Commands.PRESET_INDEX -> if (d.size >= 2) {
                val idx = msg.u16(0)
                _state.update { it.copy(currentIndex = idx) }
                if (_state.value.preset?.index != idx) send(Commands.loadPatchData(idx))
            }
            Commands.PRESET_DATA -> PresetDump.parseOrNull(d)?.let { p ->
                val idx = p.index
                _state.update { s ->
                    val names = if (s.names.size == Commands.PRESET_COUNT && idx in s.names.indices)
                        s.names.toMutableList().also { it[idx] = p.name } else s.names
                    val sel = s.selectedPos?.takeIf { !p.isEmpty(p.slotAt(it)) }
                        ?: (0 until PresetDump.SLOTS).firstOrNull { !p.isEmpty(p.slotAt(it)) }
                    s.copy(currentIndex = idx, names = names, preset = p, edited = false, selectedPos = sel,
                        presetVersion = s.presetVersion + 1)
                }
                send(Commands.requestScene())
            }
            Commands.PRESET_LIST -> {
                val names = Commands.parsePresetList(d)
                if (names.isNotEmpty()) {
                    prefs.edit().putString(com.renatovalentim.amperousb.data.DeviceSession.namesKey(_state.value.deviceName), names.joinToString("\n")).apply()
                    val base = Commands.PRESET_COUNT * (2 + Commands.NAME_LEN + 20 + 50)
                    val styles = if (d.size >= base + Commands.PRESET_COUNT * 10)
                        (0 until Commands.PRESET_COUNT).map { Commands.cString(d, base + it * 10, 10) } else emptyList()
                    _state.update { it.copy(names = names, styles = styles) }
                }
            }
            Commands.SCENE -> if (d.isNotEmpty()) {
                val sc = (if (d.size >= 2) msg.u16(0) else u8(0)).coerceIn(0, PresetDump.SCENES - 1)
                _state.update { it.copy(scene = sc, presetVersion = it.presetVersion + 1) }
            }
            Commands.SLOT_PARAM -> if (d.size >= 8) withPreset { it.setParam(_state.value.scene, msg.u16(0), msg.u16(2), msg.f32(4)) }
            Commands.SLOT_STATES -> if (d.size >= 13) withPreset { p ->
                p.applyStates(u8(0), BooleanArray(PresetDump.SLOTS) { d[1 + it].toInt() != 0 })
            }
            Commands.ALL_SLOT_STATES -> if (d.size >= 48) withPreset { p ->
                for (sc in 0 until PresetDump.SCENES) p.applyStates(sc, BooleanArray(PresetDump.SLOTS) { d[sc * 12 + it].toInt() != 0 })
            }
            Commands.SLOT_ALG -> if (d.size >= 7) withPreset { p ->
                val slot = u8(0)
                p.setSlot(slot, s8(1), msg.u32(2))
                if (s8(1) >= 0) p.setOn(_state.value.scene, slot, d[6].toInt() != 0)
            }
            Commands.CHAIN_ORDER -> if (d.size >= 12) withPreset { it.setOrder(IntArray(12) { i -> u8(i) }) }
            Commands.SLOT_COPY_TO -> if (d.size >= 108) withPreset { p ->
                val slot = msg.u16(0)
                p.setSlot(slot, s8(2), msg.u32(4))
                for (i in 0 until 25) p.setParamAllScenes(slot, i, msg.f32(8 + i * 4))
            }
            Commands.PATCH_VOLUME -> if (d.size >= 4) withPreset { it.setVolume(msg.u16(0), msg.u16(2)) }
            Commands.PATCH_BPM -> if (d.size >= 4) withPreset { if (msg.u16(2) in 40..300) it.setBpm(msg.u16(0), msg.u16(2)) }
            Commands.SCENE_NAME -> if (d.size >= 12) withPreset { it.setSceneName(msg.u32(0), Commands.cString(d, 4, 8)) }
            Commands.QUICK_SET -> if (d.size >= 8) withPreset { it.setQuick(s8(0), s8(1), s8(7)) }
            Commands.EXP_TARGET -> if (d.size >= 9) withPreset { it.setExpTarget(s8(0), s8(1), s8(2), s8(8)) }
            Commands.EXP_RANGE -> if (d.size >= 24) withPreset {
                it.setExpRange(msg.u16(0), msg.u16(2), ExpRange(msg.f32(4), msg.f32(8), msg.f32(12).toInt(), msg.f32(16) == 1f, msg.f32(20)))
            }
            Commands.CTRL_SET -> if (d.size >= 13) withPreset { p -> for (i in 0 until 12) p.setCtrlSlot(u8(0), i, d[1 + i].toInt() == 1) }
            Commands.FS_SET -> if (d.size >= 4) withPreset { p -> for (i in 0 until 4) p.setFootswitch(i, s8(i)) }
            Commands.FS_MIDI -> if (d.size >= 11) withPreset { it.setMidi(msg.u32(0), msg.u32(4), MidiMsg(s8(8), u8(9), u8(10))) }
            Commands.PATCH_MIDI -> if (d.size >= 7) withPreset { it.setMidi(-1, msg.u32(0), MidiMsg(s8(4), u8(5), u8(6))) }
            Commands.ROUTE_INPUT -> if (d.size >= 4) withPreset { it.routing.setInput(msg.u16(0), msg.u16(2)) }
            Commands.ROUTE_OUTPUT -> if (d.size >= 4) withPreset { it.routing.setOutput(msg.u16(0), msg.u16(2)) }
            Commands.ROUTE_STATE -> if (d.size >= 10) withPreset { p ->
                for (c in 0 until 2) { p.routing.setInput(c, msg.u16(c * 2)); p.routing.setOutput(c, msg.u16(4 + c * 2)) }
                p.routing.setSplit(s8(8)); p.routing.setMix(s8(9))
            }
            Commands.ROUTE_SPLIT_NODE -> if (d.size >= 4) withPreset { it.routing.setSplit(msg.u32(0)) }
            Commands.ROUTE_MIX_NODE -> if (d.size >= 4) withPreset { it.routing.setMix(msg.u32(0)) }
            Commands.TEMPLATE_DATA -> if (d.size > 16) withPreset { it.applyTemplate(d.copyOfRange(16, d.size)) }
            Commands.TEMPLATE_LIST -> _state.update { s -> s.copy(userTemplates = (0 until d.size / 12).map { Commands.cString(d, it * 12, 12) }) }
            Commands.PRESET_CHANGED -> if (d.size >= 4) _state.update { it.copy(edited = msg.u32(0) != 0) }
            Commands.LIST_CHANGED -> main.postDelayed({ loadNames() }, 200)
            Commands.FIRMWARE -> _state.update { it.copy(firmware = Commands.cString(d, 0, d.size)) }
            Commands.IR_LIST -> _state.update { s ->
                s.copy(irNames = Commands.parseIrNames(d))
            }
            Commands.TONE_NAMES -> _state.update { s -> s.copy(toneNames = Commands.parseToneNames(d)) }
            Commands.TONE_TOTAL -> com.renatovalentim.amperousb.protocol.ModelExchange.parse(d, false)?.let { e -> _state.update { it.copy(export = e) } }
            Commands.NAM_TOTAL -> com.renatovalentim.amperousb.protocol.ModelExchange.parse(d, true)?.let { e -> if (!auditionBackup(e)) _state.update { it.copy(export = e) } }
            Commands.NAM_NAMES -> _state.update { s -> s.copy(namNames = Commands.parseNamNames(d)) }
            Commands.DRUM -> if (d.size >= 6) _state.update {
                it.copy(drum = DrumState(playing = u8(5) == 1, bpm = msg.u16(2), volume = u8(1), sync = u8(0) == 1, style = u8(4)))
            }
            Commands.DRUM_STATE -> if (d.isNotEmpty()) _state.update { it.copy(drum = it.drum.copy(playing = u8(0) == 1)) }
            Commands.DRUM_BPM -> if (d.size >= 2) _state.update { it.copy(drum = it.drum.copy(bpm = msg.u16(0))) }
            Commands.DRUM_VOLUME -> if (d.isNotEmpty()) _state.update { it.copy(drum = it.drum.copy(volume = u8(0))) }
            Commands.DRUM_SYNC -> if (d.isNotEmpty()) _state.update { it.copy(drum = it.drum.copy(sync = u8(0) == 1)) }
            Commands.DRUM_STYLE -> if (d.isNotEmpty()) _state.update { it.copy(drum = it.drum.copy(style = u8(0))) }
            Commands.EQ_SWITCH -> if (d.size >= 4) _state.update { it.copy(global = it.global.copy(eqOn = msg.u32(0) == 1)) }
            Commands.EQ_OUTPUT -> if (d.size >= 4) _state.update { it.copy(global = it.global.copy(eqOutput = msg.u32(0))) }
            Commands.EQ_VALUE -> if (d.size >= 8) _state.update { s ->
                val i = msg.u32(0)
                s.copy(global = s.global.copy(eq = s.global.eq.copyOf().also { if (i in it.indices) it[i] = msg.f32(4) }))
            }
            else -> handleGlobal(msg)
        }
        log(when (msg.cmd) {
            Commands.PRESET_LIST -> "← lista de patches (${d.size} bytes)"
            Commands.PRESET_DATA -> "← preset ${PresetDump.parseOrNull(d)?.let { "${it.index + 1} ${it.name}" } ?: "?"}"
            else -> "← $msg"
        })
    }

    /** Little-endian number of 1, 2 or 4 bytes (the pedal echoes some settings with fewer bytes). */
    private fun num(d: ByteArray): Int = when {
        d.size >= 4 -> ByteBuffer.wrap(d, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
        d.size >= 2 -> ByteBuffer.wrap(d, 0, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
        else -> d[0].toInt() and 0xFF
    }

    private fun handleGlobal(msg: AmperoMessage) {
        val d = msg.data
        val group = msg.cmd ushr 16
        val field = msg.cmd and 0xFFFF
        if (msg.cmd ushr 24 != 0 || d.isEmpty()) return
        _state.update { s ->
            val g = s.global
            fun merge(a: IntArray): IntArray = a.copyOf().also { arr ->
                if (field == 0) for (i in 0 until minOf(arr.size, d.size)) arr[i] = d[i].toInt()
                else if (field - 1 in arr.indices) arr[field - 1] = d[0].toInt()
            }
            val ng = when (group) {
                Commands.G_IO -> g.copy(io = merge(g.io))
                Commands.G_USB -> g.copy(usb = merge(g.usb))
                Commands.G_MIDI -> g.copy(midi = merge(g.midi))
                Commands.G_DISPLAY -> g.copy(display = merge(g.display))
                Commands.G_CONTROL -> when (field) {
                    0 -> if (d.size >= 11) g.copy(jackType = d[0].toInt(), jackSingle = d[1].toInt(),
                        jackDual = intArrayOf(d[2].toInt(), d[3].toInt()), patchFsFunc = d[7].toInt() and 0xFF,
                        globalTempo = d[8].toInt() == 1,
                        globalBpm = ByteBuffer.wrap(d, 9, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()) else g
                    5 -> g.copy(patchFsFunc = num(d))
                    6 -> g.copy(globalTempo = num(d) == 1)
                    7 -> if (num(d) in 40..300) g.copy(globalBpm = num(d)) else g
                    else -> g
                }
                Commands.G_EQ -> if (field == 0 && d.size >= 148) {
                    val bb = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN)
                    g.copy(eqOn = bb.getFloat(0) == 1f, eq = FloatArray(35) { bb.getFloat(4 + it * 4) },
                        eqOutput = bb.getFloat(144).toInt())
                } else g
                else -> return@update s
            }
            s.copy(global = ng.copy(loaded = ng.loaded + group))
        }
    }

    override fun onShortMidi(bytes: ByteArray) {
        log("← MIDI " + bytes.joinToString(" ") { "%02X".format(it) })
    }

    override fun onLog(line: String) = log(line)

    private fun log(line: String) {
        _state.update { it.copy(log = (listOf(line) + it.log).take(400)) }
    }
}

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
