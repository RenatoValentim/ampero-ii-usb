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
class UserModelLibrary(private val core: AppCore, private val guard: ModelSlotGuard) {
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

    fun requestIrNames() = ask(IR, Commands.requestIrNames())
    fun requestToneNames() = ask(CLONE, Commands.requestToneNames())
    fun requestNamNames() = ask(NAM, Commands.requestNamNames())

    /*
     * Screens (FX select, each Models tab) used to ask for all three lists every time they appeared: 3-4 bursts
     * of ~2.7 KB replies in a row. They now call [refreshModelNames], which only asks for a list that is not
     * fresh; changes made from the app (import, rename, delete, TONE3000) still ask right away.
     */
    private val askedAt = arrayOfNulls<Long>(3)
    private val answeredAt = arrayOfNulls<Long>(3)

    private fun ask(kind: Int, frames: List<ByteArray>): Boolean = send(frames).also { if (it) askedAt[kind] = core.now() }

    /** The pedal answered list [kind] (IR / CLONE / NAM). */
    fun namesArrived(kind: Int) { answeredAt[kind] = core.now() }

    /** Another (or no) pedal: nothing known is fresh any more. */
    fun forgetNames() { askedAt.fill(null); answeredAt.fill(null) }

    /** Answered less than [FRESH_MS] ago, or asked less than [IN_FLIGHT_MS] ago and still on its way. */
    fun isFresh(kind: Int): Boolean {
        val t = core.now()
        val asked = askedAt[kind]; val answered = answeredAt[kind]
        if (answered != null && (asked == null || answered >= asked) && t - answered < FRESH_MS) return true
        return asked != null && (answered == null || asked > answered) && t - asked < IN_FLIGHT_MS
    }

    /** For screens: asks only for the lists that are not fresh. */
    fun refreshModelNames() {
        if (!isFresh(IR)) requestIrNames()
        if (!isFresh(CLONE)) requestToneNames()
        if (!isFresh(NAM)) requestNamNames()
    }

    companion object {
        const val IR: Int = 0
        const val CLONE: Int = 1
        const val NAM: Int = 2
        const val FRESH_MS: Long = 30_000
        const val IN_FLIGHT_MS: Long = 3_000
    }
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
        return safely(UserModels.NAM_BASE + slot, 1500, frames) { requestNamNames() }
    }

    /** Sends a user IR (WAV file contents) to slot 0..49. Returns an error text or null when it was sent. */
    fun importIr(userSlot: Int, fileName: String, wav: ByteArray): String? {
        val frames = try { Commands.importUserIr(userSlot, fileName, wav) } catch (e: com.renatovalentim.amperousb.protocol.IrImport.WavException) {
            return e.message ?: tr("Arquivo inválido")
        }
        return safely(UserModels.IR_USER_BASE + userSlot, 1500, frames) { requestIrNames() }
    }
    fun importTone(slot: Int, fileName: String, file: ByteArray): String? {
        val frames = try { Commands.importTone(slot, com.renatovalentim.amperousb.protocol.ToneCatch.cleanName(fileName), file) } catch (e: com.renatovalentim.amperousb.protocol.ToneCatch.ToneException) {
            return e.message ?: tr("Arquivo inválido")
        }
        return safely(UserModels.CLONE_BASE + slot, 1500, frames) { requestToneNames() }
    }
    fun renameUserIr(userSlot: Int, name: String) { if (send(Commands.renameUserIr(userSlot, name))) main.postDelayed({ requestIrNames() }, 400) }
    fun deleteUserIr(userSlot: Int) { safely(UserModels.IR_USER_BASE + userSlot, 400, Commands.deleteUserIr(userSlot)) { requestIrNames() }?.let { toast(it) } }
    fun renameTone(id: Int, name: String) { if (send(Commands.renameTone(id, name))) main.postDelayed({ requestToneNames() }, 400) }
    fun deleteTone(id: Int) { safely(UserModels.CLONE_BASE + id, 400, Commands.deleteTone(id)) { requestToneNames() }?.let { toast(it) } }
    /** Names of the user IR / Sound Clone / NAM models, shown in the blocks. */
    fun renameNam(slot: Int, name: String) { if (send(Commands.renameNam(slot, name))) main.postDelayed({ requestNamNames() }, 400) }
    fun deleteNam(slot: Int) { safely(UserModels.NAM_BASE + slot, 400, Commands.deleteNam(slot)) { requestNamNames() }?.let { toast(it) } }

    /**
     * Import / delete of model [code] through the [ModelSlotGuard] (a block of the open patch running it lets
     * go first); [then] runs once the pedal settled. Returns an error text, or null when it is on its way.
     */
    private fun safely(code: Int, settleMs: Long, frames: List<ByteArray>, then: () -> Unit): String? {
        if (!_state.value.connected) return tr("Pedaleira desconectada")
        return guard.change(code, settleMs, op = { send(frames) }, done = { ok -> if (ok) then() })
    }
    fun requestModelNames() { requestIrNames(); requestToneNames(); requestNamNames() }

    /** Name for a block: the real name of user IR / Clone / NAM models, the catalog name otherwise. */
    fun nameOf(s: UiState, code: Int): String =
        UserModels.displayName(code, catalog[code]?.name ?: trf("Efeito 0x%08X", code), s.irNames, s.toneNames, s.namNames)
}
