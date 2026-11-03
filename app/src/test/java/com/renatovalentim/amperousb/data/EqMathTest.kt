package com.renatovalentim.amperousb.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EqMathTest {
    private fun table(): FloatArray = FloatArray(35).also {
        for (b in 0 until EqMath.BANDS) { val ix = EqMath.bandIndex(b); it[ix[1]] = 1000f; it[ix[2]] = 0.707f }
    }

    @Test fun allBandsOffIsFlat() {
        val eq = table()
        for (f in listOf(20.0, 100.0, 1000.0, 10000.0, 20000.0)) assertEquals(0.0, EqMath.totalDb(eq, f), 1e-9)
    }

    @Test fun peakReachesItsGainAtTheCentre() {
        val eq = table(); val ix = EqMath.bandIndex(3)
        eq[ix[0]] = 1f; eq[ix[1]] = 1000f; eq[ix[2]] = 1f; eq[ix[3]] = 12f
        assertEquals(12.0, EqMath.totalDb(eq, 1000.0), 0.05)
        assertTrue(EqMath.totalDb(eq, 100.0) < 1.0)
        eq[ix[3]] = -9f
        assertEquals(-9.0, EqMath.totalDb(eq, 1000.0), 0.05)
    }

    @Test fun lowCutIsMinus3dBAtItsFrequency() {
        val eq = table(); val ix = EqMath.bandIndex(0)
        eq[ix[0]] = 1f; eq[ix[1]] = 100f; eq[ix[2]] = 0.7071f
        assertEquals(-3.01, EqMath.totalDb(eq, 100.0), 0.05)
        assertTrue(EqMath.totalDb(eq, 25.0) < -20.0)
        assertEquals(0.0, EqMath.totalDb(eq, 5000.0), 0.05)
    }

    @Test fun badValuesFromThePedalNeverBreakTheCurve() {
        // regression guard: zeros/NaN in the table (offline, not yet read) must still give finite numbers
        val eq = FloatArray(35) { Float.NaN }.also { for (b in 0 until 8) it[EqMath.bandIndex(b)[0]] = 1f }
        for (i in 0..50) assertTrue(EqMath.totalDb(eq, EqMath.freqAt(i / 50.0)).isFinite())
        val zeros = FloatArray(35).also { for (b in 0 until 8) it[EqMath.bandIndex(b)[0]] = 1f }
        for (i in 0..50) assertTrue(EqMath.totalDb(zeros, EqMath.freqAt(i / 50.0)).isFinite())
        assertEquals(0.0, EqMath.totalDb(FloatArray(3), 1000.0), 0.0)
    }

    @Test fun logAxisRoundTripAndGrid() {
        assertEquals(20.0, EqMath.freqAt(0.0), 1e-9)
        assertEquals(20000.0, EqMath.freqAt(1.0), 1e-6)
        assertEquals(0.5, EqMath.posOf(EqMath.freqAt(0.5)), 1e-9)
        val g = EqMath.gridFreqs()
        assertEquals(20.0, g.first(), 0.0); assertEquals(20000.0, g.last(), 0.0)
        assertTrue(g.zipWithNext().all { (a, b) -> b > a })
    }
}

class EqPageTextTest {
    @Test fun labelsLikeTheStageApp() {
        assertEquals(listOf("Unbal.Output", "Bal.Output", "All Outputs"), com.renatovalentim.amperousb.ui.EQ_ACTION_ON)
        assertEquals("20Hz", com.renatovalentim.amperousb.ui.eqFreqText(20f))
        assertEquals("999Hz", com.renatovalentim.amperousb.ui.eqFreqText(999f))
        assertEquals("1.0kHz", com.renatovalentim.amperousb.ui.eqFreqText(1000f))
        assertEquals("12.5kHz", com.renatovalentim.amperousb.ui.eqFreqText(12500f))
    }
}
