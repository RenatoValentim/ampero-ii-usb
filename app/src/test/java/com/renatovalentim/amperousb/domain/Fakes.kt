package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.cloud.Http
import com.renatovalentim.amperousb.data.AlgCatalog
import com.renatovalentim.amperousb.protocol.AmperoMessage
import com.renatovalentim.amperousb.protocol.AmperoProtocol
import com.renatovalentim.amperousb.protocol.PresetDump
import kotlinx.coroutines.flow.update
import java.io.File

/** Test doubles for the core's ports: no pedal, no Android, no real clock or threads. */

/** Pedal that records every send (one entry per call, as hex) and can be "unplugged". */
class FakePedal : PedalPort {
    var connected: Boolean = true
    val sent: MutableList<String> = mutableListOf()
    var scans: Int = 0
    override fun send(frames: List<ByteArray>): Boolean { if (!connected) return false; sent += hex(frames); return true }
    override fun scan() { scans++ }
    fun take(): List<String> = sent.toList().also { sent.clear() }
}

fun hex(frames: List<ByteArray>): String = frames.joinToString(" / ") { f -> f.joinToString("") { "%02x".format(it) } }

/** Virtual clock: posted work runs only when the test advances time, in due-time order. */
class ManualScheduler : Scheduler {
    var now: Long = 0; private set
    private var seq = 0
    private val queue = mutableListOf<Triple<Long, Int, () -> Unit>>()
    override fun post(action: () -> Unit) = postDelayed(action, 0)
    override fun postDelayed(action: () -> Unit, delayMs: Long) { queue += Triple(now + delayMs, seq++, action) }
    override fun cancelAll() = queue.clear()
    val pending: Int get() = queue.size
    fun advance(ms: Long) {
        val end = now + ms
        while (true) {
            val next = queue.filter { it.first <= end }.minWithOrNull(compareBy({ it.first }, { it.second })) ?: break
            queue.remove(next)
            now = next.first
            next.third()
        }
        now = end
    }
}

/** Background work runs at once on the test thread. */
class InlineWorker : Worker {
    val names: MutableList<String> = mutableListOf()
    override fun run(name: String, daemon: Boolean, block: () -> Unit) { names += name; block() }
}

class MapSettings : Settings {
    val map: MutableMap<String, Any> = mutableMapOf()
    override fun getString(key: String): String? = map[key] as? String
    override fun putString(key: String, value: String) { map[key] = value }
    override fun getInt(key: String, default: Int): Int = map[key] as? Int ?: default
    override fun putInt(key: String, value: Int) { map[key] = value }
    override fun getBoolean(key: String, default: Boolean): Boolean = map[key] as? Boolean ?: default
    override fun putBoolean(key: String, value: Boolean) { map[key] = value }
    override fun remove(vararg keys: String) { keys.forEach { map.remove(it) } }
}

object NoHttp : Http {
    override fun request(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> =
        throw java.io.IOException("no network in this test")
}

object TestData {
    private fun file(path: String): File = listOf(File("src/main/$path"), File("app/src/main/$path")).first { it.isFile }
    val catalog: AlgCatalog by lazy { AlgCatalog.parse(file("assets/alg.json").readText()) }
    val emptyPatchBytes: ByteArray by lazy { file("assets/empty_patch.bin").readBytes() }
    fun emptyPatch(): PresetDump = PresetDump.parseOrNull(emptyPatchBytes)!!
}

/** The whole core with fakes; connected (and its startup traffic flushed) unless told otherwise. */
class Harness(connect: Boolean = true, val settings: MapSettings = MapSettings(), http: Http = NoHttp) {
    val pedal = FakePedal()
    val main = ManualScheduler()
    val worker = InlineWorker()
    val app = AmperoApp(pedal, main, worker, settings, TestData.catalog, http, now = { main.now })
    val s: UiState get() = app.state.value

    init {
        app.start(TestData.emptyPatch())
        if (connect) {
            app.session.onStatus(true, "Ampero II")
            main.advance(1_000)
            pedal.take()
        }
    }

    /** Puts a patch on screen (as if the pedal had sent it). */
    fun withPatch(p: PresetDump = TestData.emptyPatch()): PresetDump { app.core.state.update { it.copy(preset = p) }; return p }

    fun push(cmd: Int, data: ByteArray) = app.session.onMessage(AmperoMessage(cmd, AmperoProtocol.TRANS_PUSH, data))
}
