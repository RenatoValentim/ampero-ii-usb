package com.renatovalentim.amperousb.cloud

import com.renatovalentim.amperousb.protocol.NamConverter
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Base64

class Tone3000Test {
    @Test fun pkceChallengeFollowsRfc7636() {
        // RFC 7636 appendix B
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", Tone3000.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
        val v = Tone3000.newVerifier()
        assertTrue(v.length in 43..128)
        assertTrue(v.all { it.isLetterOrDigit() || it in "-._~" })
        assertFalse(v == Tone3000.newVerifier())
    }

    @Test fun authorizeUrlAsksForANamA2Selection() {
        val url = Tone3000.authorizeUrl("pk_123", "verifier-verifier-verifier-verifier-verifier", "st8")
        assertTrue(url.startsWith("https://www.tone3000.com/api/v1/oauth/authorize?"))
        val q = url.substringAfter('?').split('&').associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        assertEquals("pk_123", q["client_id"])
        assertEquals("amperousb://tone3000", q["redirect_uri"])
        assertEquals("code", q["response_type"])
        assertEquals("S256", q["code_challenge_method"])
        assertEquals(Tone3000.challenge("verifier-verifier-verifier-verifier-verifier"), q["code_challenge"])
        assertEquals("st8", q["state"])
        assertEquals("select_tone", q["prompt"])
        assertEquals("2", q["architecture"])
        assertEquals("nam", q["format"])
    }

    @Test fun parsesTheRedirect() {
        val cb = Tone3000.parseCallback("amperousb://tone3000?code=abc%2B1&state=st8&tone_id=42")!!
        assertEquals("abc+1", cb.code); assertEquals("st8", cb.state); assertEquals("42", cb.toneId)
        assertFalse(cb.canceled); assertNull(cb.error)
        assertTrue(Tone3000.parseCallback("amperousb://tone3000?canceled=true&state=x")!!.canceled)
        assertEquals("access_denied", Tone3000.parseCallback("amperousb://tone3000?error=access_denied")!!.error)
        assertNull(Tone3000.parseCallback("https://evil.example/?code=1"))
        assertNull(Tone3000.parseCallback("amperousb://tone3000")!!.code)
    }

    @Test fun tokenParsing() {
        assertEquals("tok", Tone3000.parseToken("""{"access_token":"tok","token_type":"bearer"}"""))
        assertThrows(Tone3000.Tone3000Exception::class.java) { Tone3000.parseToken("""{"error":"invalid_grant"}""") }
        assertThrows(Tone3000.Tone3000Exception::class.java) { Tone3000.parseToken("<html>") }
    }

    private fun model(id: Int, arch: Any?, size: String = "standard", url: String = "https://cdn.tone3000.com/m$id.nam") =
        JSONObject().put("id", id).put("name", "M$id").put("size", size).put("model_url", url).put("architecture_version", arch ?: JSONObject.NULL)

    @Test fun modelListShapesAndPick() {
        val arr = JSONArray().put(model(1, 1)).put(model(2, 2)).put(model(3, 2, "lite")).put(model(4, 2, url = "http://insecure"))
        for (body in listOf(arr.toString(), JSONObject().put("data", arr).toString(), JSONObject().put("models", arr).toString())) {
            val ms = Tone3000.parseModels(body)
            assertEquals(3, ms.size) // the plain http one is dropped
            assertEquals("3", Tone3000.pick(ms).id)
        }
        assertEquals("2", Tone3000.pick(Tone3000.parseModels(JSONArray().put(model(1, 1)).put(model(2, 2)).toString())).id)
        assertThrows(Tone3000.Tone3000Exception::class.java) { Tone3000.pick(Tone3000.parseModels(JSONArray().put(model(1, 1)).put(model(5, null)).toString())) }
        assertThrows(Tone3000.Tone3000Exception::class.java) { Tone3000.parseModels("nope") }
    }

    private class FakeHttp(val routes: (String, String, Map<String, String>, ByteArray?) -> Pair<Int, ByteArray>) : Http {
        val calls = mutableListOf<String>()
        override fun request(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> {
            calls += "$method $url"
            return routes(method, url, headers, body)
        }
    }

    @Test fun downloadFlowSendsVerifierAndBearer() {
        val file = "{\"fake\":true}".toByteArray()
        var form = ""
        val http = FakeHttp { m, url, h, body ->
            when {
                m == "POST" && url.endsWith("/oauth/token") -> { form = String(body!!); 200 to """{"access_token":"T"}""".toByteArray() }
                url.contains("/models?tone_id=42") -> { assertEquals("Bearer T", h["Authorization"]); 200 to JSONObject().put("data", JSONArray().put(model(9, 2, "lite"))).toString().toByteArray() }
                url == "https://cdn.tone3000.com/m9.nam" -> { assertEquals("Bearer T", h["Authorization"]); 200 to file }
                else -> 404 to ByteArray(0)
            }
        }
        val (m, bytes) = tone3000Download(http, "pk", "VER", "CODE", "42")
        assertEquals("9", m.id)
        assertArrayEquals(file, bytes)
        val f = form.split('&').associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        assertEquals("authorization_code", f["grant_type"]); assertEquals("CODE", f["code"]); assertEquals("VER", f["code_verifier"])
        assertEquals("pk", f["client_id"]); assertEquals("amperousb://tone3000", f["redirect_uri"])
        assertEquals(3, http.calls.size)
    }

    private fun named(id: Int, name: String, size: String = "standard") = model(id, 2, size).put("name", name)

    @Test fun everyCaptureOfTheToneIsOfferedNotOnlyTheFirst() {
        // regression: a tone with several captures always sent the first one to the pedal
        val arr = JSONArray().put(named(1, "KD-EV53-RH-D-75")).put(named(2, "KD-EV53-RH-D-75", "lite"))
            .put(named(3, "KD-EV53-BL-B-MIX")).put(model(4, 1).put("name", "A1 only")).put(named(5, "KD-EV53-BL-B-MIX", "lite"))
        val c = Tone3000.choices(Tone3000.parseModels(arr.toString()))
        assertEquals(listOf("KD-EV53-RH-D-75", "KD-EV53-BL-B-MIX"), c.map { it.name }) // site order, A1 left out
        assertEquals(listOf("2", "5"), c.map { it.id }) // lite file of each capture
        assertThrows(Tone3000.Tone3000Exception::class.java) { Tone3000.choices(Tone3000.parseModels(JSONArray().put(model(1, 1)).toString())) }
    }

    @Test fun chosenCaptureIsTheOneDownloaded() {
        val http = FakeHttp { m, url, _, _ ->
            when {
                m == "POST" -> 200 to """{"access_token":"T"}""".toByteArray()
                url.contains("/models?") -> 200 to JSONArray().put(named(1, "A")).put(named(2, "B")).put(named(3, "C")).toString().toByteArray()
                url.endsWith("/m2.nam") -> 200 to "B-file".toByteArray()
                else -> 404 to ByteArray(0)
            }
        }
        val session = tone3000Login(http, "pk", "v", "c", "7")
        assertEquals(listOf("A", "B", "C"), session.models.map { it.name })
        assertEquals(2, http.calls.size) // nothing downloaded before the choice
        assertEquals("B-file", String(tone3000Fetch(http, session, session.models[1])))
        assertEquals(3, http.calls.size)
        assertEquals("Bearer T", session.auth["Authorization"])
    }

    @Test fun downloadErrorsAreReported() {
        assertThrows(Tone3000.Tone3000Exception::class.java) { tone3000Download(FakeHttp { _, _, _, _ -> 401 to ByteArray(0) }, "pk", "v", "c", "1") }
        val noModels = FakeHttp { m, _, _, _ -> if (m == "POST") 200 to """{"access_token":"T"}""".toByteArray() else 500 to ByteArray(0) }
        assertThrows(Tone3000.Tone3000Exception::class.java) { tone3000Download(noModels, "pk", "v", "c", "1") }
    }

    @Test fun nonA2DownloadIsRefusedByTheConverter() {
        // a full-size model must never reach the pedal
        val big = JSONObject().put("architecture", "WaveNet").put("config", JSONObject().put("layers", JSONArray()))
            .put("weights", JSONArray(List(13000) { 0.1 }))
        assertThrows(NamConverter.NamException::class.java) { NamConverter.convert(big.toString()) }
        assertEquals(43, Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(ByteArray(1))).length)
    }
}
