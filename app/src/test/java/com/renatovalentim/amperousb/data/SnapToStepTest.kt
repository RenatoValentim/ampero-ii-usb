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
