package com.renatovalentim.amperousb.cloud

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * TONE3000 "Select" flow (OAuth 2.0 + PKCE, public client): the user picks a tone on tone3000.com,
 * the site redirects back to the app with a code and the tone id, and the app downloads the A2 model,
 * which already carries the light submodel the Ampero runs. Only the publishable key (client_id) is used.
 */
object Tone3000 {
    const val BASE: String = "https://www.tone3000.com/api/v1"
    const val REDIRECT: String = "amperousb://tone3000"

    class Tone3000Exception(message: String) : Exception(message)

    /** 43..128 chars from the unreserved set, as RFC 7636 asks. */
    fun newVerifier(random: SecureRandom = SecureRandom()): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(48).also { random.nextBytes(it) })

    fun challenge(verifier: String): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

    fun newState(random: SecureRandom = SecureRandom()): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(16).also { random.nextBytes(it) })

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    /** Select a tone: NAM (A2 only, what the pedal runs) or, with [ir], impulse responses (no architecture). */
    fun authorizeUrl(clientId: String, verifier: String, state: String, ir: Boolean = false): String = "$BASE/oauth/authorize?" + (listOf(
        "client_id" to clientId, "redirect_uri" to REDIRECT, "response_type" to "code",
        "code_challenge" to challenge(verifier), "code_challenge_method" to "S256", "state" to state,
        "prompt" to "select_tone", "format" to if (ir) "ir" else "nam",
    ) + (if (ir) emptyList() else listOf("architecture" to "2")) + listOf("menubar" to "true"))
        .joinToString("&") { (k, v) -> "$k=${enc(v)}" }

    class Callback(val code: String?, val state: String?, val toneId: String?, val canceled: Boolean, val error: String?)

    /** Query of the redirect "amperousb://tone3000?code=…&state=…&tone_id=…". */
    fun parseCallback(uri: String): Callback? {
        if (!uri.startsWith(REDIRECT)) return null
        val q = uri.substringAfter('?', "").substringBefore('#')
        val p = q.split('&').filter { it.isNotEmpty() }.associate {
            val k = it.substringBefore('=')
            k to java.net.URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
        }
        return Callback(p["code"], p["state"], p["tone_id"], p["canceled"] == "true", p["error"])
    }

    fun tokenForm(clientId: String, code: String, verifier: String): String = listOf(
        "grant_type" to "authorization_code", "code" to code, "code_verifier" to verifier,
        "redirect_uri" to REDIRECT, "client_id" to clientId,
    ).joinToString("&") { (k, v) -> "$k=${enc(v)}" }

    fun parseToken(body: String): String {
        val j = try { JSONObject(body) } catch (e: Exception) { throw Tone3000Exception(tr("Resposta inválida do TONE3000")) }
        return j.optString("access_token").ifBlank { throw Tone3000Exception(j.optString("error_description", j.optString("error", tr("Login no TONE3000 falhou")))) }
    }

    class Model(val id: String, val name: String, val size: String, val url: String, val architecture: Int?)

    /** The model list may come as an array or wrapped in "data" / "models" / "items" (paginated). */
    fun parseModels(body: String): List<Model> {
        val arr: JSONArray = try {
            val t = body.trimStart()
            if (t.startsWith("[")) JSONArray(t) else JSONObject(t).let { o -> o.optJSONArray("data") ?: o.optJSONArray("models") ?: o.optJSONArray("items") ?: JSONArray() }
        } catch (e: Exception) { throw Tone3000Exception(tr("Resposta inválida do TONE3000")) }
        return (0 until arr.length()).mapNotNull { i ->
            val m = arr.optJSONObject(i) ?: return@mapNotNull null
            val url = m.optString("model_url")
            if (!url.startsWith("https://")) return@mapNotNull null
            Model(m.opt("id")?.toString().orEmpty(), m.optString("name"), m.optString("size"), url,
                if (m.isNull("architecture_version")) null else m.optInt("architecture_version"))
        }
    }

    /** An A2 model holds the light submodel; among several, prefer the one marked lite, then the first. */
    fun pick(models: List<Model>): Model {
        val a2 = models.filter { it.architecture == 2 }
        if (a2.isEmpty()) throw Tone3000Exception(tr("Esse tom não tem modelo A2 (a Ampero só roda o NAM leve do A2)"))
        return a2.firstOrNull { it.size.equals("lite", true) } ?: a2.first()
    }

    /**
     * One entry per captured model of the tone (a tone can hold dozens: mic positions, gain settings…),
     * each resolved with [pick], in the site's order; the user chooses which one goes to the pedal.
     */
    /** IR tones: every impulse response once (a pack holds one per mic / position). */
    fun irChoices(models: List<Model>): List<Model> {
        val out = models.groupBy { it.name.trim() }.values.map { it.first() }
        if (out.isEmpty()) throw Tone3000Exception(tr("Esse tom não tem IRs para baixar"))
        return out
    }

    fun choices(models: List<Model>): List<Model> {
        pick(models) // same "no A2" error
        return models.filter { it.architecture == 2 }.groupBy { it.name.trim() }.values.map { pick(it) }
    }
}

/** Logged-in session of one Select round: Bearer header plus the tone's A2 models to choose from. */
class Tone3000Session(val auth: Map<String, String>, val models: List<Tone3000.Model>)

/** Minimal HTTP seam so the whole download can be tested without network. */
interface Http {
    /** Returns status code and body bytes. */
    fun request(method: String, url: String, headers: Map<String, String>, body: ByteArray? = null): Pair<Int, ByteArray>
}

/**
 * HTTP for TONE3000 on OkHttp with [RacingDns]. Regression: the first download of each app session waited
 * ~46 s in "connection + reply" (files.tone3000.com, reached through a redirect) and later ones took ~0.5 s,
 * the pattern of the phone first trying addresses that never answer (15 s connect timeout each) and then
 * remembering them. The addresses are now tried in the order a parallel quick connect found them reachable.
 */
object UrlHttp : Http {
    /** Receives one line per request with where the time went (DNS, connection + reply, body). Set by the app. */
    @Volatile var trace: ((String) -> Unit)? = null

    private val client: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .dns(RacingDns(log = { line -> trace?.invoke(line) }))
            .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .eventListener(object : okhttp3.EventListener() {
                private val started = java.util.concurrent.ConcurrentHashMap<okhttp3.Call, Long>()
                override fun connectStart(call: okhttp3.Call, inetSocketAddress: java.net.InetSocketAddress, proxy: java.net.Proxy) {
                    started[call] = System.nanoTime()
                }
                override fun connectFailed(call: okhttp3.Call, inetSocketAddress: java.net.InetSocketAddress, proxy: java.net.Proxy,
                                           protocol: okhttp3.Protocol?, ioe: java.io.IOException) {
                    val ms = started.remove(call)?.let { (System.nanoTime() - it) / 1_000_000 } ?: -1
                    trace?.invoke("HTTP conexão a ${inetSocketAddress.address?.hostAddress} falhou após $ms ms: ${ioe.javaClass.simpleName}")
                }
                override fun callEnd(call: okhttp3.Call) { started.remove(call) }
                override fun callFailed(call: okhttp3.Call, ioe: java.io.IOException) { started.remove(call) }
            })
            .build()
    }

    override fun request(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> {
        val asked = java.net.URL(url)
        val t0 = System.nanoTime()
        val rb = okhttp3.Request.Builder().url(url)
        headers.forEach { (k, v) -> rb.header(k, v) }
        val type = headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
        with(okhttp3.RequestBody.Companion) {
            rb.method(method, body?.toRequestBody(type?.let { with(okhttp3.MediaType.Companion) { it.toMediaTypeOrNull() } }))
        }
        try {
            client.newCall(rb.build()).execute().use { r ->
                val tReply = System.nanoTime()
                val b = r.body ?: return r.code to ByteArray(0)
                if (b.contentLength() > 32L * 1024 * 1024) throw Tone3000.Tone3000Exception(tr("Arquivo grande demais"))
                val bytes = b.bytes()
                val end = System.nanoTime()
                trace?.invoke(HttpTrace.line(method, asked, r.request.url.toUrl(), r.code, emptyList(),
                    -1, (tReply - t0) / 1_000_000, (end - tReply) / 1_000_000, bytes.size))
                return r.code to bytes
            }
        } catch (e: java.io.IOException) {
            trace?.invoke(HttpTrace.failed(method, asked, (System.nanoTime() - t0) / 1_000_000, e))
            throw e
        }
    }
}

/**
 * Resolves a host and tries a quick TCP connect to every address at once; addresses that answered come
 * first (fastest first), the rest after, so a dead address no longer costs a full connect timeout.
 * The order is kept for a while per host. Falls back to the system order when nothing answers in time.
 */
class RacingDns(private val log: (String) -> Unit, private val probe: (java.net.InetAddress) -> Boolean = ::tcpProbe) : okhttp3.Dns {
    private class Entry(val at: Long, val order: List<java.net.InetAddress>)
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Entry>()

    override fun lookup(hostname: String): List<java.net.InetAddress> {
        cache[hostname]?.takeIf { System.currentTimeMillis() - it.at < CACHE_MS }?.let { return it.order }
        val t0 = System.nanoTime()
        val all = okhttp3.Dns.SYSTEM.lookup(hostname)
        val tDns = System.nanoTime()
        if (all.size < 2) return all
        val answered = java.util.concurrent.ConcurrentLinkedQueue<java.net.InetAddress>()
        val first = java.util.concurrent.CountDownLatch(1)
        val done = java.util.concurrent.CountDownLatch(all.size)
        all.forEach { addr ->
            Thread {
                try { if (probe(addr)) { answered.add(addr); first.countDown() } } finally { done.countDown() }
            }.apply { isDaemon = true; name = "dns-race" }.start()
        }
        // wait for the first answer, then a short grace so near-equal addresses keep a sensible order
        if (first.await(PROBE_MS, java.util.concurrent.TimeUnit.MILLISECONDS)) done.await(GRACE_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
        val order = order(all, answered.toList())
        if (answered.isNotEmpty()) cache[hostname] = Entry(System.currentTimeMillis(), order)
        log(HttpTrace.dns(hostname, all, answered.toList(), (tDns - t0) / 1_000_000, (System.nanoTime() - tDns) / 1_000_000))
        return order
    }

    companion object {
        const val PROBE_MS: Long = 3_000
        const val GRACE_MS: Long = 150
        const val CACHE_MS: Long = 10 * 60_000

        /** Answered addresses first, in the order they answered, then the others in the system's order. */
        fun order(all: List<java.net.InetAddress>, answered: List<java.net.InetAddress>): List<java.net.InetAddress> =
            answered.filter { it in all } + all.filter { it !in answered }

        fun tcpProbe(addr: java.net.InetAddress): Boolean = try {
            java.net.Socket().use { it.connect(java.net.InetSocketAddress(addr, 443), PROBE_MS.toInt()); true }
        } catch (e: Exception) { false }
    }
}

/** Text of the HTTP timing lines. Never prints the query string: signed download links carry secrets there. */
object HttpTrace {
    fun where(u: java.net.URL): String = u.host + u.path.let { if (it.length > 40) it.take(40) + "…" else it }

    fun line(method: String, asked: java.net.URL, final: java.net.URL, code: Int, ipv6: List<Boolean>,
             dnsMs: Long, replyMs: Long, bodyMs: Long, bytes: Int): String {
        val v4 = ipv6.count { !it }; val v6 = ipv6.count { it }
        val redirect = if (final.host != asked.host) " → ${final.host}" else ""
        val dns = if (dnsMs < 0) "" else "DNS $dnsMs ms ($v4 IPv4, $v6 IPv6), "
        return "HTTP $method ${where(asked)}$redirect $code: ${dns}conexão+resposta $replyMs ms, corpo $bodyMs ms (${bytes / 1024} KB)"
    }

    fun dns(host: String, all: List<java.net.InetAddress>, answered: List<java.net.InetAddress>, dnsMs: Long, raceMs: Long): String {
        val v6 = all.count { it is java.net.Inet6Address }
        return "HTTP DNS $host: ${all.size - v6} IPv4, $v6 IPv6 em $dnsMs ms; responderam ${answered.size}/${all.size} em $raceMs ms" +
            (all.filter { it !in answered }.takeIf { it.isNotEmpty() }?.joinToString(", ", " (sem resposta: ", ")") { it.hostAddress ?: "?" } ?: "")
    }

    fun failed(method: String, asked: java.net.URL, ms: Long, e: Exception): String =
        "HTTP $method ${where(asked)} falhou após $ms ms: ${e.javaClass.simpleName} ${e.message.orEmpty().take(80)}"
}

/** Code → token → the tone's A2 models (one per capture). */
fun tone3000Login(http: Http, clientId: String, verifier: String, code: String, toneId: String, ir: Boolean = false): Tone3000Session {
    val (ts, tb) = http.request("POST", "${Tone3000.BASE}/oauth/token", mapOf("Content-Type" to "application/x-www-form-urlencoded"),
        Tone3000.tokenForm(clientId, code, verifier).toByteArray())
    if (ts !in 200..299) throw Tone3000.Tone3000Exception(trf("Login no TONE3000 falhou (%d)", ts))
    val auth = mapOf("Authorization" to "Bearer ${Tone3000.parseToken(String(tb))}")
    val arch = if (ir) "" else "&architecture=2"
    val (ms, mb) = http.request("GET", "${Tone3000.BASE}/models?tone_id=${java.net.URLEncoder.encode(toneId, "UTF-8")}$arch&page_size=100", auth)
    if (ms !in 200..299) throw Tone3000.Tone3000Exception(trf("Não foi possível listar os modelos (%d)", ms))
    val models = Tone3000.parseModels(String(mb))
    return Tone3000Session(auth, if (ir) Tone3000.irChoices(models) else Tone3000.choices(models))
}

/** The .nam file of one model chosen from the session. */
fun tone3000Fetch(http: Http, session: Tone3000Session, model: Tone3000.Model): ByteArray {
    val (fs, fb) = http.request("GET", model.url, session.auth)
    if (fs !in 200..299) throw Tone3000.Tone3000Exception(trf("Download do modelo falhou (%d)", fs))
    return fb
}

/** Whole flow taking the first model (tests / single-model tones). */
fun tone3000Download(http: Http, clientId: String, verifier: String, code: String, toneId: String): Pair<Tone3000.Model, ByteArray> {
    val session = tone3000Login(http, clientId, verifier, code, toneId)
    val model = session.models.first()
    return model to tone3000Fetch(http, session, model)
}
