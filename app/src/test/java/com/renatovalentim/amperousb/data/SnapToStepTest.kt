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

class TabIndicatorTest {
    @org.junit.Test fun indicatorSlidesBetweenTabsWithTheSwipe() {
        // regression: the underline jumped to the next tab at the end instead of following the finger
        val starts = listOf(10f, 110f, 300f)
        org.junit.Assert.assertEquals(10f, com.renatovalentim.amperousb.ui.lerpTab(starts, 0f), 0f)
        org.junit.Assert.assertEquals(60f, com.renatovalentim.amperousb.ui.lerpTab(starts, 0.5f), 1e-4f)
        org.junit.Assert.assertEquals(205f, com.renatovalentim.amperousb.ui.lerpTab(starts, 1.5f), 1e-4f)
        org.junit.Assert.assertEquals(300f, com.renatovalentim.amperousb.ui.lerpTab(starts, 2f), 0f)
        org.junit.Assert.assertEquals(300f, com.renatovalentim.amperousb.ui.lerpTab(starts, 5f), 0f)
        org.junit.Assert.assertEquals(0f, com.renatovalentim.amperousb.ui.lerpTab(emptyList(), 1f), 0f)
    }
}

class TabStretchTest {
    @org.junit.Test fun underlineStretchesMidwayAndRestsOnTabs() {
        org.junit.Assert.assertEquals(1f, com.renatovalentim.amperousb.ui.stretchFactor(0f, 1f), 1e-6f)
        org.junit.Assert.assertEquals(1f, com.renatovalentim.amperousb.ui.stretchFactor(2f, 1f), 1e-6f)
        org.junit.Assert.assertEquals(2f, com.renatovalentim.amperousb.ui.stretchFactor(0.5f, 1f), 1e-6f)
        org.junit.Assert.assertEquals(1.5f, com.renatovalentim.amperousb.ui.stretchFactor(1.5f, 0.5f), 1e-6f)
        org.junit.Assert.assertTrue(com.renatovalentim.amperousb.ui.stretchFactor(0.25f, 1f) in 1.6f..1.8f)
    }
}
