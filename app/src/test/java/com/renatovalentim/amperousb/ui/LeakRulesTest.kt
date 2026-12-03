package com.renatovalentim.amperousb.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards against the leaks fixed after LeakCanary warnings (they come back easily when code is edited). */
class LeakRulesTest {
    private fun src(path: String): String =
        listOf(File("src/main/java/com/renatovalentim/amperousb/$path"), File("app/src/main/java/com/renatovalentim/amperousb/$path")).first { it.isFile }.readText()

    @Test fun connectionStopReleasesEverything() {
        val c = src("transport/AmperoConnection.kt")
        val stop = c.substringAfter("fun stop()").substringBefore("\n    }")
        assertTrue("stop() must unregister the MIDI callback", stop.contains("unregisterDeviceCallback"))
        assertTrue("stop() must drop pending posts that hold the ViewModel", stop.contains("removeCallbacksAndMessages(null)"))
        assertTrue("stop() must mark the connection stopped", stop.contains("stopped = true"))
        assertTrue("a device opened after stop() must be closed at once", c.substringAfter("openDevice(info,").contains("if (stopped)"))
    }

    @Test fun viewModelPostsNothingAfterCleared() {
        val vm = src("ui/AmperoViewModel.kt")
        assertTrue(vm.substringAfter("override fun onCleared()").substringBefore("\n    }").contains("removeCallbacksAndMessages(null)"))
        assertTrue("the core must be closed (drops pending posts)", vm.substringAfter("override fun onCleared()").substringBefore("\n    }").contains("domain.close()"))
        // background work of the core runs through the Worker port and must check `cleared` before posting back
        val t3k = src("domain/Tone3000Flow.kt")
        val work = t3k.substringAfter("core.worker.run(\"t3k-work\"").substringBefore("\n    }")
        assertTrue("background threads must check `cleared` before posting", work.contains("if (!cleared) main.post"))
        assertTrue("AppCore.close() must drop everything pending", src("domain/Ports.kt").substringAfter("fun close()").substringBefore("\n    }").contains("main.cancelAll()"))
    }

    @Test fun toastsUseTheApplicationContext() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val bad = root.walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, l -> if (l.contains("Toast.makeText(") && !l.contains("applicationContext")) "${f.name}:${i + 1}" else null }
        }.toList()
        assertTrue("Toast with an Activity context leaks it:\n" + bad.joinToString("\n"), bad.isEmpty())
    }
}
