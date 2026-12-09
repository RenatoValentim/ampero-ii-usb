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

/** TONE3000: sign-in, capture download, and the audition round on a NAM slot. */
class Tone3000Flow(
    private val core: AppCore, private val models: UserModelLibrary, private val editor: PatchEditor,
    private val defaultHttp: com.renatovalentim.amperousb.cloud.Http,
    private val guard: ModelSlotGuard,
    private val irAudition: IrAudition,
) {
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
    private fun requestNamNames() = models.requestNamNames()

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
        prefs.edit().putString("t3kVerifier", verifier).putString("t3kState", st).putInt("t3kSlot", slot).putString("t3kKind", "nam").apply()
        return com.renatovalentim.amperousb.cloud.Tone3000.authorizeUrl(id, verifier, st)
    }

    /** Same sign-in, for impulse responses: the round tries them through a free user IR slot ([IrAudition]). */
    fun tone3000StartIr(): String? {
        val id = tone3000ClientId
        if (id.isBlank()) return null
        val verifier = com.renatovalentim.amperousb.cloud.Tone3000.newVerifier()
        val st = com.renatovalentim.amperousb.cloud.Tone3000.newState()
        prefs.edit().putString("t3kVerifier", verifier).putString("t3kState", st).putInt("t3kSlot", -1).putString("t3kKind", "ir").apply()
        return com.renatovalentim.amperousb.cloud.Tone3000.authorizeUrl(id, verifier, st, ir = true)
    }

    /** Redirect back from tone3000.com: download the A2 model, convert it and send it to the pending slot. */
    fun tone3000Callback(uri: String, http: com.renatovalentim.amperousb.cloud.Http = defaultHttp) {
        val cb = com.renatovalentim.amperousb.cloud.Tone3000.parseCallback(uri) ?: return
        val expected = prefs.getString("t3kState", null)
        val verifier = prefs.getString("t3kVerifier", null)
        val slot = prefs.getInt("t3kSlot", -1)
        val ir = prefs.getString("t3kKind", null) == "ir"
        prefs.edit().remove("t3kState").remove("t3kVerifier").remove("t3kSlot").remove("t3kKind").apply() // one use only
        if (cb.canceled) { toast(tr("Seleção no TONE3000 cancelada")); return }
        if (expected == null || verifier == null || cb.state != expected) { toast(tr("Resposta do TONE3000 não confere; tente de novo")); return }
        if (cb.error != null || cb.code == null || cb.toneId == null || (!ir && slot !in 0 until UserModels.TONE_COUNT)) {
            toast("TONE3000: " + (cb.error ?: tr("nenhum tom escolhido"))); return
        }
        val clientId = tone3000ClientId
        toast(tr("Baixando do TONE3000…"))
        t3kWork {
            val session = com.renatovalentim.amperousb.cloud.tone3000Login(http, clientId, verifier, cb.code, cb.toneId, ir)
            if (!cleared) main.post {
                if (cleared) return@post
                if (ir) irAudition.start(session.models.map { m ->
                    AuditionItem(m.name.ifBlank { "IR" } + ".wav") { com.renatovalentim.amperousb.cloud.tone3000Fetch(http, session, m) }
                }) else auditionStart(session, slot, http)
            }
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
        /** Position of the block that plays the test slot (placed by us, or the patch's own NAM block). */
        var blockPos: Int? = null
        /** The patch's own NAM block as it was before the round pointed it at the test slot (given back at the end). */
        var original: Pair<Int, SlotClip>? = null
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
    internal fun auditionBackup(e: com.renatovalentim.amperousb.protocol.ModelExport): Boolean {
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
                val t2 = System.currentTimeMillis()
                // the block playing the test slot lets go first: writing a model under a running block hangs the pedal
                guard.change(UserModels.NAM_BASE + a.slot, NamAudition.IMPORT_SETTLE_MS, force = true,
                    op = {
                        if (audition !== a || gen != a.generation) false
                        else send(frames).also { if (!it) auditionAbort(tr("Pedaleira desconectada")) }
                    },
                    done = { ok ->
                        if (!ok || audition !== a || gen != a.generation) return@change
                        val msg = auditionPoint(a)
                        _state.update { s -> s.copy(t3k = s.t3k?.copy(busy = false)) }
                        requestNamNames()
                        log(trf("TONE3000: captura %d pronta em %d ms (download/conversão %d ms, envio %d ms)", index + 1,
                            System.currentTimeMillis() - t0, t1 - t0, t2 - t1))
                        msg?.let { toast(it) }
                    })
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
        core.worker.run("t3k-prefetch", daemon = true) {
            for (i in NamAudition.prefetchOrder(a.session.models.size)) {
                if (a.ended || cleared) break
                try { auditionBlob(a, i) } catch (e: Exception) { /* a tap retries and shows the error */ }
            }
        }
    }

    /** Points a NAM block of the current patch at the slot (placing one if needed); returns a message on failure. */
    private fun auditionPoint(a: Audition): String? {
        val s = _state.value
        val p = s.preset ?: return tr("Abra um patch para ouvir a captura")
        val code = UserModels.NAM_BASE + a.slot
        val alg = catalog[code] ?: return null
        val module = Modules.byteFor(alg.module, code)
        val target = a.blockPos?.let { pos -> NamAudition.Target(pos, p.isEmpty(p.slotAt(pos))) }
            ?: NamAudition.target(p, module) ?: return tr("Sem posição livre no patch para um bloco NAM")
        val slot = p.slotAt(target.pos)
        a.blockPos = target.pos
        if (!target.place && p.slotCode(slot) == code) { // already playing the test slot (put back by the guard)
            _state.update { it.copy(selectedPos = target.pos) }
            return null
        }
        if (!target.place && a.placedPos == null && a.original == null)
            a.original = target.pos to SlotClip(p.module(slot), p.slotCode(slot), p.isOn(0, slot), FloatArray(25) { p.param(0, slot, it) }, "")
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
        if (!_state.value.connected) { toast(tr("Pedaleira desconectada")); return }
        val before = ui
        _state.update { s -> s.copy(t3k = s.t3k?.copy(saved = saved, savedNames = savedNames, busy = true)) }
        val refused = guard.change(UserModels.NAM_BASE + target, 1500, op = { send(frames) }, done = { ok ->
            if (audition === a) _state.update { s -> s.copy(t3k = s.t3k?.copy(busy = false)) }
            if (!ok) { toast(tr("Pedaleira desconectada")); return@change }
            requestNamNames()
            toast(trf("NAM \"%s\" salvo no slot %d", name, target + 1))
        })
        if (refused != null) { // a block of this patch plays that slot with per-scene values: nothing was sent
            if (audition === a) _state.update { s -> s.copy(t3k = s.t3k?.copy(saved = before.saved, savedNames = before.savedNames, busy = false)) }
            toast(refused)
        }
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
        val code = UserModels.NAM_BASE + a.slot
        val ok = _state.value.connected
        when (val end = NamAudition.finish(kept, ui?.current, a.backup != null)) {
            NamAudition.End.LEAVE -> {}
            NamAudition.End.RELOAD_KEPT -> a.files[kept!!]?.takeIf { it.isDone }?.let { runCatching { it.get() }.getOrNull() }?.let { f ->
                val frames = namImportFrames(a.slot, "${a.session.models[kept].name.ifBlank { "TONE3000" }}.nam", f, a.keptName)
                guard.change(code, NamAudition.IMPORT_SETTLE_MS, force = true, op = { send(frames) })
            }
            NamAudition.End.RESTORE_BACKUP, NamAudition.End.CLEAR -> {
                // the test block goes away (or back to what the patch had) before the slot is touched
                val freed = auditionRelease(a)
                val slotOp: () -> Boolean = if (end == NamAudition.End.RESTORE_BACKUP) { { a.backup!!.let { b -> send(Commands.importNam(a.slot, b.name, b.file)) } } }
                    else { { send(Commands.deleteNam(a.slot)) } }
                val run = { guard.change(code, NamAudition.IMPORT_SETTLE_MS, force = true, op = slotOp); Unit }
                if (freed) main.postDelayed(run, ModelSlotGuard.DETACH_MS) else run()
            }
        }
        main.postDelayed({ requestNamNames() }, 1500)
        val n = ui?.saved?.size ?: 0
        toast(when {
            !ok -> tr("Pedaleira desconectada")
            n > 0 -> trf("%d captura(s) salva(s)", n)
            else -> tr("Slot NAM restaurado")
        })
    }

    /** Takes the test block away (placed by us) or gives the patch's own NAM block back; true when something was sent. */
    private fun auditionRelease(a: Audition): Boolean {
        val p = _state.value.preset ?: return false
        a.original?.let { (pos, c) ->
            val slot = p.slotAt(pos)
            if (!edit(Commands.copySlotTo(slot, c.module, c.on, c.code, c.params))) return false
            p.setSlot(slot, c.module, c.code)
            c.params.forEachIndexed { i, v -> p.setParamAllScenes(slot, i, v) }
            p.setOn(0, slot, c.on)
            bump()
            return true
        }
        val pos = a.placedPos ?: return false
        val slot = p.slotAt(pos)
        if (p.isEmpty(slot)) return false
        if (!edit(Commands.clearSlot(0, slot))) return false
        p.setSlot(slot, -1, -1)
        p.clearTargetsAt(pos)
        _state.update { it.copy(edited = true, presetVersion = it.presetVersion + 1) }
        log("→ ${positionLabel(pos)}: removido")
        return true
    }

    /** Runs network work off the main thread; a non-null result (or error) is shown as a toast. */
    private fun t3kWork(onFail: () -> Unit = {}, block: () -> String?) {
        core.worker.run("t3k-work", daemon = false) {
            var failed = true
            val msg = try { block().also { failed = false } }
            catch (e: com.renatovalentim.amperousb.cloud.Tone3000.Tone3000Exception) { e.message }
            catch (e: com.renatovalentim.amperousb.protocol.NamConverter.NamException) { e.message }
            catch (e: com.renatovalentim.amperousb.protocol.ToneCatch.ToneException) { e.message }
            catch (e: java.io.IOException) { tr("Sem conexão com o TONE3000") }
            if (!cleared) main.post { if (!cleared) { if (failed) onFail(); if (msg != null) toast(msg) } }
        }
    }
}
