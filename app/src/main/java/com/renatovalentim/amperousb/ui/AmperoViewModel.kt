package com.renatovalentim.amperousb.ui

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import com.renatovalentim.amperousb.cloud.UrlHttp
import com.renatovalentim.amperousb.data.Alg
import com.renatovalentim.amperousb.data.AlgCatalog
import com.renatovalentim.amperousb.domain.AmperoApp
import com.renatovalentim.amperousb.domain.PedalPort
import com.renatovalentim.amperousb.domain.SlotClip
import com.renatovalentim.amperousb.domain.UiState
import com.renatovalentim.amperousb.i18n.LangChoice
import com.renatovalentim.amperousb.protocol.AmperoMessage
import com.renatovalentim.amperousb.protocol.ExpRange
import com.renatovalentim.amperousb.protocol.MidiMsg
import com.renatovalentim.amperousb.protocol.PresetDump
import com.renatovalentim.amperousb.transport.AmperoConnection
import kotlinx.coroutines.flow.StateFlow

/**
 * Android shell around the app core ([AmperoApp], plain Kotlin in domain/): builds the adapters (USB MIDI,
 * main-thread Handler, SharedPreferences, threads, HTTP), forwards the pedal's events to the core and keeps
 * the screens' API. No logic lives here; every call goes to the use case that owns it.
 */
class AmperoViewModel(app: Application) : AndroidViewModel(app), AmperoConnection.Listener, EditorHost {

    override val catalog: AlgCatalog = AlgCatalog.load(app)
    private val main = Handler(Looper.getMainLooper())
    private val connection = AmperoConnection(app, this)
    private val domain = AmperoApp(
        pedal = object : PedalPort {
            override fun send(frames: List<ByteArray>): Boolean = connection.send(frames)
            override fun scan() = connection.scan()
        },
        main = HandlerScheduler(main),
        worker = ThreadWorker,
        settings = PrefsSettings(app.getSharedPreferences("ampero", Context.MODE_PRIVATE)),
        catalog = catalog,
        http = UrlHttp,
    )
    val state: StateFlow<UiState> = domain.state

    init {
        UrlHttp.trace = { line -> main.post { if (!domain.core.closed) domain.core.log(line) } }
        domain.start(offlinePatch())
        connection.start()
    }

    override fun onCleared() {
        domain.close()
        main.removeCallbacksAndMessages(null) // pending delayed sends must not outlive the ViewModel
        connection.stop()
        UrlHttp.trace = null // a static hook must not keep the ViewModel alive
    }

    /** Empty patch (as the pedal sends one) to edit while no pedal is connected. */
    private fun offlinePatch(): PresetDump? = try {
        getApplication<Application>().assets.open("empty_patch.bin").use { PresetDump.parseOrNull(it.readBytes()) }
    } catch (e: java.io.IOException) { null }

    // ---------------------------------------------------------- pedal events → core
    override fun onStatus(connected: Boolean, deviceName: String?) = domain.session.onStatus(connected, deviceName)
    override fun onMessage(msg: AmperoMessage) = domain.session.onMessage(msg)
    override fun onShortMidi(bytes: ByteArray) = domain.session.onShortMidi(bytes)
    override fun onLog(line: String) = domain.session.onLog(line)

    // ---------------------------------------------------------------- patches
    override fun toast(msg: String?) = domain.core.toast(msg)
    override fun reconnect() = domain.patches.reconnect()
    override fun selectPatch(index: Int) = domain.patches.selectPatch(index)
    override fun next() = domain.patches.next()
    override fun previous() = domain.patches.previous()
    fun refreshAll() = domain.patches.refreshAll()
    fun loadNames() = domain.patches.loadNames()
    override fun savePatch(index: Int, name: String) = domain.patches.savePatch(index, name)
    override fun renamePatch(index: Int, name: String) = domain.patches.renamePatch(index, name)
    override fun setStyle(index: Int, style: String) = domain.patches.setStyle(index, style)
    override fun copyPatch(dst: Int, src: Int) = domain.patches.copyPatch(dst, src)
    fun movePatch(dst: Int, src: Int) = domain.patches.movePatch(dst, src)
    override fun deletePatch(index: Int) = domain.patches.deletePatch(index)
    fun factoryReset(kind: Int) = domain.patches.factoryReset(kind)
    fun label(index: Int): String = domain.core.label(index)

    // ---------------------------------------------------------- scenes and chain
    override fun selectScene(scene: Int) = domain.editor.selectScene(scene)
    override fun renameScene(scene: Int, name: String) = domain.editor.renameScene(scene, name)
    override fun setPatchVolume(v: Int) = domain.editor.setPatchVolume(v)
    override fun setPatchBpm(v: Int) = domain.editor.setPatchBpm(v)
    override fun shownBpm(s: UiState): Int? = domain.editor.shownBpm(s)
    override fun selectPos(pos: Int?) = domain.editor.selectPos(pos)
    override fun toggleSlot(slot: Int) = domain.editor.toggleSlot(slot)
    override fun setParam(slot: Int, id: Int, value: Float) = domain.editor.setParam(slot, id, value)
    fun canPlace(pos: Int, module: Int): Boolean = domain.editor.canPlace(pos, module)
    fun placeAlg(pos: Int, alg: Alg) = domain.editor.placeAlg(pos, alg)
    override fun clearPos(pos: Int) = domain.editor.clearPos(pos)
    override fun moveBlock(from: Int, to: Int) = domain.editor.moveBlock(from, to)
    override fun copyBlock(pos: Int) = domain.editor.copyBlock(pos)
    override fun pasteBlock(pos: Int) = domain.editor.pasteBlock(pos)
    fun restoreBlock(pos: Int, clip: SlotClip) = domain.editor.restoreBlock(pos, clip)

    // ---------------------------------------------------------- patch settings
    fun setFootswitch(fs: Int, function: Int) = domain.controls.setFootswitch(fs, function)
    fun toggleCtrlSlot(fs: Int, pos: Int) = domain.controls.toggleCtrlSlot(fs, pos)
    fun setFsMidi(fs: Int, msg: Int, m: MidiMsg) = domain.controls.setFsMidi(fs, msg, m)
    fun setPatchMidi(msg: Int, m: MidiMsg) = domain.controls.setPatchMidi(msg, m)
    fun setQuickTarget(knob: Int, target: Int) = domain.controls.setQuickTarget(knob, target)
    fun setQuickParam(knob: Int, param: Int) = domain.controls.setQuickParam(knob, param)
    fun setExpTarget(exp: Int, ctrl: Int, target: Int) = domain.controls.setExpTarget(exp, ctrl, target)
    fun setExpParam(exp: Int, ctrl: Int, param: Int) = domain.controls.setExpParam(exp, ctrl, param)
    fun setExpRange(exp: Int, ctrl: Int, r: ExpRange) = domain.controls.setExpRange(exp, ctrl, r)

    // ---------------------------------------------------------------- routing
    override fun applyTemplate(id: Int) = domain.routing.applyTemplate(id)
    override fun saveUserTemplate(slot: Int, name: String) = domain.routing.saveUserTemplate(slot, name)
    override fun requestTemplates(): Boolean = domain.routing.requestTemplates()
    override fun setRouteInput(chain: Int, source: Int) = domain.routing.setRouteInput(chain, source)
    override fun setRouteOutput(chain: Int, dest: Int) = domain.routing.setRouteOutput(chain, dest)
    override fun setRouteInputParam(chain: Int, param: Int, value: Float) = domain.routing.setRouteInputParam(chain, param, value)
    override fun setRouteOutputParam(chain: Int, param: Int, value: Float) = domain.routing.setRouteOutputParam(chain, param, value)
    override fun setSplitNode(addr: Int) = domain.routing.setSplitNode(addr)
    override fun setMixNode(addr: Int) = domain.routing.setMixNode(addr)
    override fun setSplitMode(mode: Int) = domain.routing.setSplitMode(mode)
    override fun setSplitParam(i: Int, v: Float) = domain.routing.setSplitParam(i, v)
    override fun setMixParam(i: Int, v: Float) = domain.routing.setMixParam(i, v)

    // ------------------------------------------------------------ user models
    fun requestIrNames() = domain.models.requestIrNames()
    fun requestToneNames() = domain.models.requestToneNames()
    fun requestNamNames() = domain.models.requestNamNames()
    fun exportTone(slot: Int) = domain.models.exportTone(slot)
    fun exportNam(slot: Int) = domain.models.exportNam(slot)
    fun clearExport() = domain.models.clearExport()
    fun importNam(slot: Int, fileName: String, file: ByteArray): String? = domain.models.importNam(slot, fileName, file)
    fun importIr(userSlot: Int, fileName: String, wav: ByteArray): String? = domain.models.importIr(userSlot, fileName, wav)
    fun importTone(slot: Int, fileName: String, file: ByteArray): String? = domain.models.importTone(slot, fileName, file)
    fun renameUserIr(userSlot: Int, name: String) = domain.models.renameUserIr(userSlot, name)
    fun deleteUserIr(userSlot: Int) = domain.models.deleteUserIr(userSlot)
    fun renameTone(id: Int, name: String) = domain.models.renameTone(id, name)
    fun deleteTone(id: Int) = domain.models.deleteTone(id)
    fun renameNam(slot: Int, name: String) = domain.models.renameNam(slot, name)
    fun deleteNam(slot: Int) = domain.models.deleteNam(slot)
    fun requestModelNames() = domain.models.requestModelNames()
    /** For screens: only the model name lists that are not fresh. */
    fun refreshModelNames() = domain.models.refreshModelNames()
    override fun nameOf(s: UiState, code: Int): String = domain.models.nameOf(s, code)

    // ---------------------------------------------------------------- TONE3000
    var tone3000ClientId: String
        get() = domain.tone3000.tone3000ClientId
        set(v) { domain.tone3000.tone3000ClientId = v }
    fun tone3000Start(slot: Int): String? = domain.tone3000.tone3000Start(slot)
    fun tone3000Callback(uri: String) = domain.tone3000.tone3000Callback(uri)
    fun auditionTry(index: Int) = domain.tone3000.auditionTry(index)
    fun auditionSaveTo(target: Int, typedName: String? = null) = domain.tone3000.auditionSaveTo(target, typedName)
    fun auditionFinish() = domain.tone3000.auditionFinish()

    // ------------------------------------------------------------ IR test round
    fun tone3000StartIr(): String? = domain.tone3000.tone3000StartIr()
    /** IRs picked on the phone (Google Drive and other providers show up in the same picker). */
    fun irAuditionFiles(uris: List<android.net.Uri>) {
        val ctx = getApplication<Application>()
        domain.irAudition.start(uris.map { u ->
            com.renatovalentim.amperousb.domain.AuditionItem(displayName(ctx, u)) {
                readLimited(ctx, u) ?: throw java.io.IOException(com.renatovalentim.amperousb.i18n.tr("Não foi possível ler o arquivo (ou é grande demais)"))
            }
        })
    }
    fun irAuditionTry(index: Int) = domain.irAudition.tryItem(index)
    fun irAuditionSaveTo(target: Int, typedName: String? = null) = domain.irAudition.saveTo(target, typedName)
    fun irAuditionFinish() = domain.irAudition.finish()

    // -------------------------------------------------------- pedal / app settings
    var fxListView: Boolean
        get() = domain.settings.fxListView
        set(v) { domain.settings.fxListView = v }
    fun refreshLang(phone: java.util.Locale = java.util.Locale.getDefault()) = domain.settings.refreshLang(phone)
    fun setLangChoice(choice: LangChoice) = domain.settings.setLangChoice(choice)
    fun setPerBank(n: Int) = domain.settings.setPerBank(n)
    fun drumPlay(play: Boolean) = domain.settings.drumPlay(play)
    fun drumBpm(v: Int) = domain.settings.drumBpm(v)
    fun drumVolume(v: Int) = domain.settings.drumVolume(v)
    fun drumSync(on: Boolean) = domain.settings.drumSync(on)
    fun drumStyle(i: Int) = domain.settings.drumStyle(i)
    fun drumRefresh() = domain.settings.drumRefresh()
    fun requestGlobal(group: Int) = domain.settings.requestGlobal(group)
    fun setGlobal(group: Int, field: Int, value: Int) = domain.settings.setGlobal(group, field, value)
    fun setJackType(v: Int) = domain.settings.setJackType(v)
    fun setJackSingle(v: Int) = domain.settings.setJackSingle(v)
    fun setJackDual(i: Int, v: Int) = domain.settings.setJackDual(i, v)
    fun setPatchFsFunc(v: Int) = domain.settings.setPatchFsFunc(v)
    fun setGlobalTempo(on: Boolean) = domain.settings.setGlobalTempo(on)
    fun eqSwitch(on: Boolean) = domain.settings.eqSwitch(on)
    fun eqOutput(o: Int) = domain.settings.eqOutput(o)
    fun eqValue(i: Int, v: Float) = domain.settings.eqValue(i, v)
    fun eqReset() = domain.settings.eqReset()

    // --------------------------------------------------------------------- log
    fun clearLog() = domain.session.clearLog()
    fun logText(appVersion: String): String = domain.session.logText(appVersion)
}
