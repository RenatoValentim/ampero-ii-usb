package com.renatovalentim.amperousb.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URL

class HttpTraceTest {
    private val asked = URL("https://www.tone3000.com/api/v1/models/123/download?token=SECRET&sig=abc")

    @Test fun lineSplitsTheTimeAndHidesTheSignedQuery() {
        val line = HttpTrace.line("GET", asked, URL("https://cdn.example.com/f.nam?X-Amz-Signature=SECRET2"), 200,
            listOf(false, true, true), 12, 45000, 300, 295_000)
        assertEquals("HTTP GET www.tone3000.com/api/v1/models/123/download → cdn.example.com 200: DNS 12 ms (1 IPv4, 2 IPv6), " +
            "conexão+resposta 45000 ms, corpo 300 ms (288 KB)", line)
        assertFalse(line.contains("SECRET"))
    }

    @Test fun failureLineHasNoQueryEither() {
        val line = HttpTrace.failed("GET", asked, 15000, java.net.SocketTimeoutException("connect timed out"))
        assertTrue(line.startsWith("HTTP GET www.tone3000.com/api/v1/models/123/download falhou após 15000 ms: SocketTimeoutException"))
        assertFalse(line.contains("SECRET"))
    }

    @Test fun traceHookIsReleasedWithTheViewModel() {
        // regression guard (memory leak): the static hook holds a lambda that captures the ViewModel
        val vm = java.io.File("src/main/java/com/renatovalentim/amperousb/ui/AmperoViewModel.kt").readText()
        val cleared = vm.substring(vm.indexOf("override fun onCleared()"), vm.indexOf("private fun send("))
        assertTrue(cleared.contains("UrlHttp.trace = null"))
    }
}
