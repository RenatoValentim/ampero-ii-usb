package com.renatovalentim.amperousb.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ValueTextTest {
    @Test fun formatsLikeTheEditor() {
        assertEquals("Off", ValueText.format("ValToStr_022", 19.0))
        assertEquals("250Hz", ValueText.format("ValToStr_022", 250.0))
        assertEquals("Mute", ValueText.format("ValToStr_116", -61.0))
        assertEquals("-12dB", ValueText.format("ValToStr_116", -12.0))
        assertEquals("Prev FX", ValueText.format("ValToStr_154", 4.0))
        assertEquals("Limit", ValueText.format("ValToStr_059", 20.1f.toDouble(), 1))
        assertEquals("42", ValueText.format("ValToStr_021", 42.0))
        assertEquals("0.50", ValueText.format("ValToStr_021", 0.5, ValueText.precisionOf(0.01f)))
        assertEquals(-1, ValueText.precisionOf(1f))
        assertEquals(1, ValueText.precisionOf(0.1f))
    }

    @Test fun catalogSelectorsHaveItemNames() {
        val catalog = AlgCatalog.parse(File("src/main/assets/alg.json").readText())
        val gate = catalog.all().first { it.name == "Fast Gate" }
        val mode = gate.widgets.first { it.name == "Mode" }
        assertEquals(true, mode.isSelector)
        assertEquals(2, mode.options.size)
        assertEquals("Input L", gate.widgets.first { it.name == "Side Chain" }.text(0f))
    }
}
