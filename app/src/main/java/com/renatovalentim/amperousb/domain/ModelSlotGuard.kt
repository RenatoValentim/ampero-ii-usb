package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.PresetDump
import kotlinx.coroutines.flow.update

/**
 * Never replace or delete a user model (NAM / Sound Clone / IR slot) while a block of the open patch is
 * running it. Regression: in the TONE3000 round the second capture was written into the test slot under the
 * NAM block that was playing it, and "Concluir" deleted / restored the slot before removing the block; the
 * pedal froze (screen, knobs, patch change) until restarted.
 *
 * So: the blocks using the model let go first (cleared), [DETACH_MS] later the change is sent, and after the
 * pedal settles they are put back as they were.
 */
class ModelSlotGuard(private val core: AppCore) {

    /** Slots (0..11) of the open patch whose block runs [code]. */
    fun users(code: Int): List<Int> {
        val p = core.state.value.preset ?: return emptyList()
        return (0 until PresetDump.SLOTS).filter { !p.isEmpty(it) && p.slotCode(it) == code }
    }

    /**
     * Runs [op] (the import / delete of model [code]) safely; [done] gets whether it was sent, once the pedal
     * had [settleMs] to take it (and the blocks are back). Returns a message when it was refused: a block of the
     * user with different values per scene would lose them when put back, unless [force] (our own test block).
     */
    fun change(code: Int, settleMs: Long, force: Boolean = false, op: () -> Boolean, done: (Boolean) -> Unit = {}): String? {
        val s = core.state.value
        val p = s.preset
        val users = if (p == null || !s.connected) emptyList() else users(code)
        if (p == null || users.isEmpty()) {
            if (op()) core.main.postDelayed({ done(true) }, settleMs) else done(false)
            return null
        }
        if (!force && users.any { scenesDiffer(p, it) })
            return tr("Esse modelo está em uso no patch aberto com valores diferentes por cena. Abra outro patch e tente de novo.")
        val clips = users.map { slot -> slot to SlotClip(p.module(slot), p.slotCode(slot), p.isOn(0, slot), FloatArray(25) { i -> p.param(0, slot, i) }, "") }
        users.forEach { core.send(Commands.clearSlot(0, it)) }
        core.log(tr("→ bloco solto antes de trocar o modelo do slot"))
        core.main.postDelayed({
            if (core.closed) return@postDelayed
            if (!op()) { done(false); return@postDelayed }
            core.main.postDelayed({
                clips.forEach { (slot, c) ->
                    core.send(Commands.copySlotTo(slot, c.module, c.on, c.code, c.params))
                    // what the pedal now has (scene 1 values everywhere when forced)
                    c.params.forEachIndexed { i, v -> p.setParamAllScenes(slot, i, v) }
                    for (sc in 0 until PresetDump.SCENES) p.setOn(sc, slot, c.on)
                }
                core.state.update { it.copy(presetVersion = it.presetVersion + 1) }
                done(true)
            }, settleMs)
        }, DETACH_MS)
        return null
    }

    private fun scenesDiffer(p: PresetDump, slot: Int): Boolean = (1 until PresetDump.SCENES).any { sc ->
        p.isOn(sc, slot) != p.isOn(0, slot) || (0 until 25).any { i -> p.param(sc, slot, i) != p.param(0, slot, i) }
    }

    companion object {
        /** Time for the pedal to unload the model after its block lets go. */
        const val DETACH_MS: Long = 300
    }
}
