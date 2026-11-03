package com.renatovalentim.amperousb.data

import com.renatovalentim.amperousb.ui.snapToStep
import org.junit.Assert.assertEquals
import org.junit.Test

class SnapToStepTest {
    @Test fun roundsToTheStepAndClamps() {
        assertEquals(15f, snapToStep(15.4f, -61f, 20f, 1f), 0f)
        assertEquals(20f, snapToStep(99f, -61f, 20f, 1f), 0f)
        assertEquals(-61f, snapToStep(-500f, -61f, 20f, 1f), 0f)
        assertEquals(0.5f, snapToStep(0.52f, 0f, 10f, 0.1f), 0.001f)
        assertEquals(1.23f, snapToStep(1.2349f, 0.1f, 10f, 0.01f), 0.001f)
    }
    @Test fun badInputFallsBackToTheMinimum() {
        assertEquals(-50f, snapToStep(Float.NaN, -50f, 50f, 1f), 0f)
        assertEquals(10f, snapToStep(Float.POSITIVE_INFINITY, 0f, 10f, 1f), 0f)
        assertEquals(7f, snapToStep(7f, 0f, 10f, 0f), 0f)
    }
}

class InlineNumberTest {
    @org.junit.Test fun typedTextIsParsedClampedAndSnapped() {
        val p: (String, Float, Float, Float) -> Float? = { t, a, b, s -> com.renatovalentim.amperousb.ui.parseTyped(t, a, b, s) }
        org.junit.Assert.assertEquals(-12f, p("-12", -60f, 12f, 1f)!!, 0f)
        org.junit.Assert.assertEquals(12f, p("40", -60f, 12f, 1f)!!, 0f) // clamped
        org.junit.Assert.assertEquals(0.7f, p("0,71", 0.1f, 10f, 0.1f)!!, 1e-4f) // comma + step
        org.junit.Assert.assertEquals(3f, p(" 2.6 ", 0f, 10f, 1f)!!, 0f)
        org.junit.Assert.assertNull(p("", 0f, 10f, 1f))
        org.junit.Assert.assertNull(p("abc", 0f, 10f, 1f))
        org.junit.Assert.assertNull(p("NaN", 0f, 10f, 1f))
        org.junit.Assert.assertNull(p("Infinity", 0f, 10f, 1f))
        org.junit.Assert.assertEquals(0, com.renatovalentim.amperousb.ui.decimalsFor(1f))
        org.junit.Assert.assertEquals(1, com.renatovalentim.amperousb.ui.decimalsFor(0.1f))
        org.junit.Assert.assertEquals(2, com.renatovalentim.amperousb.ui.decimalsFor(0.01f))
    }
}

class SwipeTabsTest {
    @org.junit.Test fun swipeChangesTabOnlyPastTheThresholdAndInsideTheRange() {
        val t: (Int, Int, Float, Float) -> Int? = { i, c, d, th -> com.renatovalentim.amperousb.ui.swipeTarget(i, c, d, th) }
        org.junit.Assert.assertEquals(1, t(0, 2, -100f, 72f))      // left: next
        org.junit.Assert.assertEquals(0, t(1, 2, 100f, 72f))       // right: previous
        org.junit.Assert.assertNull(t(0, 2, 100f, 72f))            // already first
        org.junit.Assert.assertNull(t(1, 2, -100f, 72f))           // already last
        org.junit.Assert.assertNull(t(0, 4, -50f, 72f))            // too short
        org.junit.Assert.assertEquals(3, t(2, 4, -72f, 72f))
    }
}
