package com.renatovalentim.amperousb.data

import com.renatovalentim.amperousb.protocol.PresetDump
import com.renatovalentim.amperousb.protocol.Reassembler
import com.renatovalentim.amperousb.protocol.Routing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression: sending a split/mix value outside the editor's range made the pedal show
 * "Record the error and restart / Para >= GetParamMinVal" (seen twice on firmware 1.4.0).
 */
class RoutingSafetyTest {
    private val awkward = floatArrayOf(-1e9f, -1000f, -62f, -61f, -51f, -50f, -1f, -0.5f, 0f, 0.5f, 1f, 1.5f, 3f, 4f, 50f, 51f, 100f, 101f,
        1e9f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.MIN_VALUE, Float.MAX_VALUE)

    @Test fun splitValuesAlwaysStayInTheEditorRange() {
        for (mode in 0..1) for (i in 0..3) for (v in awkward) {
            val c = Routing.clampSplitParam(mode, i, v)
            val pan = mode == 1 && (i == 1 || i == 3)
            val (lo, hi) = if (pan) -50f to 50f else 0f to 100f
            assertFalse("NaN leaked for mode=$mode i=$i v=$v", c.isNaN())
            assertTrue("mode=$mode i=$i v=$v -> $c", c in lo..hi)
        }
    }

    @Test fun mixValuesAlwaysStayInTheEditorRange() {
        for (i in 0..6) for (v in awkward) {
            val c = Routing.clampMixParam(i, v)
            val (lo, hi) = when (i) { 1, 3 -> -50f to 50f; 4, 6 -> 0f to 1f; else -> 0f to 100f }
            assertFalse(c.isNaN())
            assertTrue("i=$i v=$v -> $c", c in lo..hi)
        }
    }

    @Test fun inputAndOutputValuesAlwaysStayInRange() {
        for (v in awkward) {
            assertTrue(Routing.clampInputParam(0, v) in 0f..3f)
            assertTrue(Routing.clampInputParam(1, v) in -61f..20f)
            assertTrue(Routing.clampOutputParam(0, v) in -61f..20f)
            assertTrue(Routing.clampOutputParam(1, v) in -50f..50f)
        }
    }

    @Test fun valuesInsideTheRangeAreKept() {
        assertEquals(46f, Routing.clampSplitParam(0, 2, 46f), 0f)
        assertEquals(-20f, Routing.clampSplitParam(1, 1, -20f), 0f)
        assertEquals(1f, Routing.clampMixParam(4, 1f), 0f)
        assertEquals(-12f, Routing.clampOutputParam(0, -12f), 0f)
    }

    @Test fun emptyPatchesWithUninitialisedRoutingNeverExposeNaN() {
        val text = javaClass.classLoader!!.getResource("frames.txt")!!.readText()
        val rs = Reassembler()
        val msg = text.lines().filter { it.startsWith("preset_152_dump|") }
            .mapNotNull { l -> rs.feed(l.substringAfter('|').trim().split(' ').map { it.toInt(16).toByte() }.toByteArray()) }.single()
        val r = PresetDump.parseOrNull(msg.data)!!.routing
        for (i in 0 until 10) {
            assertFalse("split $i", r.splitParam(i).isNaN())
            assertFalse("mix $i", r.mixParam(i).isNaN())
        }
        for (c in 0..1) for (p in 0..3) { assertFalse(r.inputParam(c, p).isNaN()); assertFalse(r.outputParam(c, p).isNaN()) }
    }
}

/** Regression: dragging the Split/Mix circle must snap to a valid boundary; Split+serial must not draw two wires. */
class RoutingDragTest {
    @Test fun snapsToNearestBoundaryAndClamps() {
        assertEquals(0, Routing.snapBoundary(-500f, 100f, 50f))
        assertEquals(0, Routing.snapBoundary(120f, 100f, 50f))
        assertEquals(1, Routing.snapBoundary(130f, 100f, 50f))
        assertEquals(3, Routing.snapBoundary(250f, 100f, 50f))
        assertEquals(6, Routing.snapBoundary(9999f, 100f, 50f))
        assertEquals(0, Routing.snapBoundary(Float.NaN, 100f, 50f))
        assertEquals(0, Routing.snapBoundary(200f, 100f, 0f))
    }
}
