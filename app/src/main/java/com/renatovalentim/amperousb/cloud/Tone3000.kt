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

    fun authorizeUrl(clientId: String, verifier: String, state: String): String = "$BASE/oauth/authorize?" + listOf(
        "client_id" to clientId, "redirect_uri" to REDIRECT, "response_type" to "code",
        "code_challenge" to challenge(verifier), "code_challenge_method" to "S256", "state" to state,
        "prompt" to "select_tone", "format" to "nam", "architecture" to "2", "menubar" to "true",
    ).joinToString("&") { (k, v) -> "$k=${enc(v)}" }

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

object UrlHttp : Http {
    /** Receives one line per request with where the time went (DNS, connection + reply, body). Set by the app. */
    @Volatile var trace: ((String) -> Unit)? = null

    override fun request(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> {
        val u = java.net.URL(url)
        val t0 = System.nanoTime()
        // resolved up front only to time DNS and see which addresses (IPv4/IPv6) the phone gets
        val addrs = runCatching { java.net.InetAddress.getAllByName(u.host).toList() }.getOrDefault(emptyList())
        val tDns = System.nanoTime()
        val c = u.openConnection() as java.net.HttpURLConnection
        var code = -1
        var tReply = tDns
        var size = 0
        try {
            c.requestMethod = method
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body) } }
            code = c.responseCode
            tReply = System.nanoTime()
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val bytes = stream?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > 32 * 1024 * 1024) throw Tone3000.Tone3000Exception(tr("Arquivo grande demais"))
                }
                out.toByteArray()
            } ?: ByteArray(0)
            size = bytes.size
            return code to bytes
        } catch (e: Exception) {
            trace?.invoke(HttpTrace.failed(method, u, (System.nanoTime() - t0) / 1_000_000, e))
            throw e
        } finally {
            val end = System.nanoTime()
            if (code >= 0) trace?.invoke(HttpTrace.line(method, u, c.url, code, addrs.map { it is java.net.Inet6Address },
                (tDns - t0) / 1_000_000, (tReply - tDns) / 1_000_000, (end - tReply) / 1_000_000, size))
            c.disconnect()
        }
    }
}

/** Text of the HTTP timing lines. Never prints the query string: signed download links carry secrets there. */
object HttpTrace {
    fun where(u: java.net.URL): String = u.host + u.path.let { if (it.length > 40) it.take(40) + "…" else it }

    fun line(method: String, asked: java.net.URL, final: java.net.URL, code: Int, ipv6: List<Boolean>,
             dnsMs: Long, replyMs: Long, bodyMs: Long, bytes: Int): String {
        val v4 = ipv6.count { !it }; val v6 = ipv6.count { it }
        val redirect = if (final.host != asked.host) " → ${final.host}" else ""
        return "HTTP $method ${where(asked)}$redirect $code: DNS $dnsMs ms ($v4 IPv4, $v6 IPv6), " +
            "conexão+resposta $replyMs ms, corpo $bodyMs ms (${bytes / 1024} KB)"
    }

    fun failed(method: String, asked: java.net.URL, ms: Long, e: Exception): String =
        "HTTP $method ${where(asked)} falhou após $ms ms: ${e.javaClass.simpleName} ${e.message.orEmpty().take(80)}"
}

/** Code → token → the tone's A2 models (one per capture). */
fun tone3000Login(http: Http, clientId: String, verifier: String, code: String, toneId: String): Tone3000Session {
    val (ts, tb) = http.request("POST", "${Tone3000.BASE}/oauth/token", mapOf("Content-Type" to "application/x-www-form-urlencoded"),
        Tone3000.tokenForm(clientId, code, verifier).toByteArray())
    if (ts !in 200..299) throw Tone3000.Tone3000Exception(trf("Login no TONE3000 falhou (%d)", ts))
    val auth = mapOf("Authorization" to "Bearer ${Tone3000.parseToken(String(tb))}")
    val (ms, mb) = http.request("GET", "${Tone3000.BASE}/models?tone_id=${java.net.URLEncoder.encode(toneId, "UTF-8")}&architecture=2&page_size=100", auth)
    if (ms !in 200..299) throw Tone3000.Tone3000Exception(trf("Não foi possível listar os modelos (%d)", ms))
    return Tone3000Session(auth, Tone3000.choices(Tone3000.parseModels(String(mb))))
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
