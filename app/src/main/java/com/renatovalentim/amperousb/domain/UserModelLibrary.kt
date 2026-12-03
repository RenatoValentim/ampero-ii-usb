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

/** User IRs, Sound Clones and NAM captures stored on the pedal: names, import, export, rename, delete. */
class UserModelLibrary(private val core: AppCore) {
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

    fun requestIrNames() = send(Commands.requestIrNames())
    fun requestToneNames() = send(Commands.requestToneNames())
    fun requestNamNames() = send(Commands.requestNamNames())
    fun exportTone(slot: Int) { send(Commands.requestToneExport(slot)) }
    fun exportNam(slot: Int) { send(Commands.requestNamExport(slot)) }
    fun clearExport() = _state.update { it.copy(export = null) }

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
    fun nameOf(s: UiState, code: Int): String =
        UserModels.displayName(code, catalog[code]?.name ?: trf("Efeito 0x%08X", code), s.irNames, s.toneNames, s.namNames)
}
