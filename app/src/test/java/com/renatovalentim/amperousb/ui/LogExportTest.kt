package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.domain.*
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Lucide
import org.junit.Assert.assertEquals
import org.junit.Test

class LogExportTest {
    @Test fun copyReadsOldestFirstWithVersions() {
        val shown = listOf("third", "second", "first") // the screen shows newest first
        assertEquals("Ampero USB 0.1.142 · firmware V1.4.0\nfirst\nsecond\nthird", LogExport.text(shown, "0.1.142", "V1.4.0"))
    }

    @Test fun unknownFirmwareStillCopies() {
        assertEquals("Ampero USB 1 · firmware ?\nonly", LogExport.text(listOf("only"), "1", null))
    }

    @Test fun copyButtonUsesTheReadyMadeLucideGlyph() {
        assertEquals(Lucide.Copy, LOG_COPY_ICON)
    }
}
