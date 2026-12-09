package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.data.UserModels
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.IrImport
import com.renatovalentim.amperousb.protocol.Modules
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask

/** One IR to try: its file name and how to get the WAV (read from the phone / Drive, or downloaded). */
class AuditionItem(val name: String, val load: () -> ByteArray)

/**
 * IR test round: candidates from the phone, Google Drive or TONE3000 are played one at a time through a free
 * user IR slot and the patch's IR block, without keeping anything. "Salvar em…" stores the one playing in any
 * IR slot; "Concluir" empties the test slot again (unless something was saved there) and gives the patch its
 * block back. The pedal has no IR export, so the test slot is always an empty one: nothing can be lost.
 * Every write goes through [ModelSlotGuard] (never under a block that is playing the slot).
 */
class IrAudition(private val core: AppCore, private val models: UserModelLibrary, private val guard: ModelSlotGuard) {
    private val _state get() = core.state
    private val main get() = core.main
    private val cleared: Boolean get() = core.closed
    private fun send(frames: List<ByteArray>): Boolean = core.send(frames)
    private fun edit(frames: List<ByteArray>): Boolean = core.edit(frames)
    private fun toast(msg: String?) = core.toast(msg)

    private class Round(val items: List<AuditionItem>, val slot: Int) {
        val files = ConcurrentHashMap<Int, FutureTask<ByteArray>>()
        var generation = 0
        var placedPos: Int? = null
        var blockPos: Int? = null
        var original: Pair<Int, SlotClip>? = null
        var kept: Int? = null
        @Volatile var ended = false
    }

    private var round: Round? = null

    /** First user IR slot with nothing in it, or null (or when the list has not arrived yet). */
    fun freeSlot(): Int? {
        val names = _state.value.irNames
        if (names.isEmpty()) return null
        return (0 until UserModels.IR_USER_COUNT).firstOrNull { irSlotIsEmpty(names, it) }
    }

    /** Opens a round with [items]; the WAVs are read / downloaded in the background right away. */
    fun start(items: List<AuditionItem>): Boolean {
        if (items.isEmpty()) return false
        if (!_state.value.connected) { toast(tr("Pedaleira desconectada")); return false }
        if (_state.value.irNames.isEmpty()) { toast(tr("A lista de IRs da pedaleira ainda não chegou; tente de novo")); return false }
        val slot = freeSlot() ?: run { toast(tr("Nenhum slot de IR livre para o teste; apague um IR e tente de novo")); return false }
        round?.ended = true
        val r = Round(items, slot)
        round = r
        _state.update { it.copy(irAudition = IrAuditionUi(items.map { i -> IrImport.cleanName(i.name).ifBlank { i.name } }, slot)) }
        core.worker.run("ir-prefetch", daemon = true) {
            for (i in items.indices) {
                if (r.ended || cleared) break
                try { bytes(r, i) } catch (e: Exception) { /* shown when tapped */ }
            }
        }
        return true
    }

    private fun file(r: Round, i: Int): FutureTask<ByteArray> = r.files.computeIfAbsent(i) { FutureTask { r.items[i].load() } }

    private fun bytes(r: Round, i: Int): ByteArray {
        val task = file(r, i)
        task.run() // no-op when already running or done
        return try { task.get() } catch (e: ExecutionException) { r.files.remove(i, task); throw (e.cause ?: e) }
    }

    /** Tap on a candidate: into the test slot (the block lets go first), then the patch plays it. */
    fun tryItem(index: Int) {
        val r = round ?: return
        val ui = _state.value.irAudition ?: return
        if (ui.busy || index !in r.items.indices) return
        val gen = ++r.generation
        _state.update { s -> s.copy(irAudition = s.irAudition?.copy(current = index, busy = true)) }
        core.worker.run("ir-try", daemon = false) {
            val frames = runCatching { Commands.importUserIr(r.slot, r.items[index].name, bytes(r, index)) }
            if (!cleared) main.post {
                if (cleared || round !== r || gen != r.generation) return@post
                frames.exceptionOrNull()?.let { e ->
                    _state.update { s -> s.copy(irAudition = s.irAudition?.let { u -> u.copy(busy = false, current = null, failed = u.failed + index) }) }
                    toast(e.message ?: tr("Arquivo inválido"))
                    return@post
                }
                guard.change(UserModels.IR_USER_BASE + r.slot, IR_SETTLE_MS, force = true,
                    op = {
                        if (round !== r || gen != r.generation) false
                        else send(frames.getOrThrow()).also { if (!it) abort(tr("Pedaleira desconectada")) }
                    },
                    done = { ok ->
                        if (!ok || round !== r || gen != r.generation) return@change
                        val msg = point(r)
                        _state.update { s -> s.copy(irAudition = s.irAudition?.copy(busy = false)) }
                        models.requestIrNames()
                        msg?.let { toast(it) }
                    })
            }
        }
    }

    /** Makes the patch play the test slot: its own IR block (given back at the end) or a new one. */
    private fun point(r: Round): String? {
        val p = _state.value.preset ?: return tr("Abra um patch para ouvir o IR")
        val code = UserModels.IR_USER_BASE + r.slot
        val alg = core.catalog[code] ?: return null
        val module = Modules.byteFor(alg.module, code)
        val target = r.blockPos?.let { pos -> NamAudition.Target(pos, p.isEmpty(p.slotAt(pos))) }
            ?: NamAudition.target(p, module) ?: return tr("Sem posição livre no patch para um bloco IR")
        val slot = p.slotAt(target.pos)
        if (target.place && p.countModule(7) + p.countModule(16) >= 2) return tr("Máximo de 2 blocos IR/Clone por patch")
        r.blockPos = target.pos
        if (!target.place && p.slotCode(slot) == code) { _state.update { it.copy(selectedPos = target.pos) }; return null }
        if (!target.place && r.placedPos == null && r.original == null)
            r.original = target.pos to SlotClip(p.module(slot), p.slotCode(slot), p.isOn(0, slot), FloatArray(25) { p.param(0, slot, it) }, "")
        if (!edit(Commands.setAlgorithm(slot, module, code, true))) return tr("Pedaleira desconectada")
        if (target.place && r.placedPos == null) r.placedPos = target.pos
        p.setSlot(slot, module, code)
        if (target.place) { alg.widgets.forEach { w -> p.setParamAllScenes(slot, w.id, w.default) }; p.setOn(0, slot, true) }
        _state.update { it.copy(selectedPos = target.pos, edited = true, presetVersion = it.presetVersion + 1) }
        return null
    }

    /** Stores the candidate playing now in user IR [target] (named [typedName], or its file name). */
    fun saveTo(target: Int, typedName: String? = null) {
        val r = round ?: return
        val ui = _state.value.irAudition ?: return
        val i = ui.current ?: return
        if (ui.busy || target !in 0 until UserModels.IR_USER_COUNT) return
        val file = r.files[i]?.takeIf { it.isDone }?.let { runCatching { it.get() }.getOrNull() } ?: return
        val name = IrImport.cleanName(typedName?.takeIf { it.isNotBlank() }?.let { "$it.wav" } ?: r.items[i].name).ifBlank { "IR" }
        if (!_state.value.connected) { toast(tr("Pedaleira desconectada")); return }
        val saved = ui.saved - target + (target to i)
        val savedNames = ui.savedNames + (target to name)
        if (target == r.slot) { // keep it where it is playing: only the name may change
            r.kept = i
            if (send(Commands.renameUserIr(target, name))) main.postDelayed({ models.requestIrNames() }, 400)
            _state.update { s -> s.copy(irAudition = s.irAudition?.copy(saved = saved, savedNames = savedNames)) }
            toast(trf("IR \"%s\" salvo no slot %d", name, target + 1))
            return
        }
        val frames = try { Commands.importUserIr(target, name, file) } catch (e: Exception) { toast(e.message); return }
        _state.update { s -> s.copy(irAudition = s.irAudition?.copy(saved = saved, savedNames = savedNames, busy = true)) }
        val refused = guard.change(UserModels.IR_USER_BASE + target, IR_SETTLE_MS, op = { send(frames) }, done = { ok ->
            if (round === r) _state.update { s -> s.copy(irAudition = s.irAudition?.copy(busy = false)) }
            if (!ok) { toast(tr("Pedaleira desconectada")); return@change }
            models.requestIrNames()
            toast(trf("IR \"%s\" salvo no slot %d", name, target + 1))
        })
        if (refused != null) {
            if (round === r) _state.update { s -> s.copy(irAudition = s.irAudition?.copy(saved = ui.saved, savedNames = ui.savedNames, busy = false)) }
            toast(refused)
        }
    }

    /** "Concluir": the test slot goes back to empty (unless kept) after the patch's block is given back. */
    fun finish() {
        val r = round ?: return
        val ui = _state.value.irAudition
        round = null
        r.ended = true
        _state.update { it.copy(irAudition = null) }
        if (r.generation == 0) { toast(tr("Teste de IRs cancelado")); return }
        val code = UserModels.IR_USER_BASE + r.slot
        val kept = r.kept
        if (kept != null) {
            if (kept != ui?.current) r.files[kept]?.takeIf { it.isDone }?.let { runCatching { it.get() }.getOrNull() }?.let { f ->
                val frames = runCatching { Commands.importUserIr(r.slot, ui?.savedNames?.get(r.slot) ?: r.items[kept].name, f) }.getOrNull()
                if (frames != null) guard.change(code, IR_SETTLE_MS, force = true, op = { send(frames) })
            }
        } else {
            val freed = release(r)
            val run = { guard.change(code, IR_SETTLE_MS, force = true, op = { send(Commands.deleteUserIr(r.slot)) }); Unit }
            if (freed) main.postDelayed(run, ModelSlotGuard.DETACH_MS) else run()
        }
        main.postDelayed({ models.requestIrNames() }, 1500)
        val n = ui?.saved?.size ?: 0
        toast(if (n > 0) trf("%d IR(s) salvo(s)", n) else tr("Slot de IR de teste liberado"))
    }

    /** Takes the test block away (placed by us) or gives the patch's own IR block back; true when something was sent. */
    private fun release(r: Round): Boolean {
        val p = _state.value.preset ?: return false
        r.original?.let { (pos, c) ->
            val slot = p.slotAt(pos)
            if (!edit(Commands.copySlotTo(slot, c.module, c.on, c.code, c.params))) return false
            p.setSlot(slot, c.module, c.code)
            c.params.forEachIndexed { i, v -> p.setParamAllScenes(slot, i, v) }
            p.setOn(0, slot, c.on)
            core.bump()
            return true
        }
        val pos = r.placedPos ?: return false
        val slot = p.slotAt(pos)
        if (p.isEmpty(slot)) return false
        if (!edit(Commands.clearSlot(0, slot))) return false
        p.setSlot(slot, -1, -1)
        p.clearTargetsAt(pos)
        _state.update { it.copy(edited = true, presetVersion = it.presetVersion + 1) }
        core.log("→ ${positionLabel(pos)}: removido")
        return true
    }

    private fun abort(msg: String) {
        round?.ended = true
        round = null
        _state.update { it.copy(irAudition = null) }
        toast(msg)
    }

    companion object {
        /** An IR is 8 KB: the pedal takes it quicker than a NAM. */
        const val IR_SETTLE_MS: Long = 800
    }
}
