package com.renatovalentim.amperousb.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Frequency response of the pedal's global EQ (8 bands: low cut, low shelf, 4 peaks, high shelf, high cut),
 * computed with the standard RBJ "Audio EQ Cookbook" biquads at 48 kHz. Pure math, so the curve is a
 * handful of points per frame instead of drawing pixel by pixel.
 *
 * [eq] is the pedal's table: per band switch, freq, Q and gain (the cuts have no gain), see [bandIndex].
 */
object EqMath {
    const val BANDS: Int = 8
    const val SAMPLE_RATE: Double = 48000.0
    const val F_MIN: Double = 20.0
    const val F_MAX: Double = 20000.0

    /** Index of switch/freq/q/gain of band b in the table (gain -1 for the cuts). */
    fun bandIndex(b: Int): IntArray = when (b) {
        0 -> intArrayOf(0, 1, 2, -1)
        7 -> intArrayOf(27, 28, 29, -1)
        else -> { val base = 3 + (b - 1) * 4; intArrayOf(base, base + 1, base + 2, base + 3) }
    }

    /** Gain in dB of band [b] at frequency [f]; 0 when the band is off or the table is short. */
    fun bandDb(eq: FloatArray, b: Int, f: Double): Double {
        val ix = bandIndex(b)
        if (ix.any { it >= eq.size } || eq[ix[0]] != 1f) return 0.0
        val f0 = eq[ix[1]].toDouble().let { if (it.isFinite()) it.coerceIn(F_MIN, F_MAX) else 1000.0 }
        val q = eq[ix[2]].toDouble().let { if (it.isFinite()) it.coerceIn(0.1, 20.0) else 0.707 }
        val gain = if (ix[3] >= 0) eq[ix[3]].toDouble().let { if (it.isFinite()) it.coerceIn(-30.0, 30.0) else 0.0 } else 0.0
        val a = 10.0.pow(gain / 40)
        val w0 = 2 * PI * f0 / SAMPLE_RATE
        val alpha = sin(w0) / (2 * q)
        val cw = cos(w0)
        val c: DoubleArray = when (b) {
            0 -> doubleArrayOf((1 + cw) / 2, -(1 + cw), (1 + cw) / 2, 1 + alpha, -2 * cw, 1 - alpha) // high-pass
            7 -> doubleArrayOf((1 - cw) / 2, 1 - cw, (1 - cw) / 2, 1 + alpha, -2 * cw, 1 - alpha) // low-pass
            1 -> { val sa = 2 * sqrt(a) * alpha
                doubleArrayOf(a * ((a + 1) - (a - 1) * cw + sa), 2 * a * ((a - 1) - (a + 1) * cw), a * ((a + 1) - (a - 1) * cw - sa),
                    (a + 1) + (a - 1) * cw + sa, -2 * ((a - 1) + (a + 1) * cw), (a + 1) + (a - 1) * cw - sa) }
            6 -> { val sa = 2 * sqrt(a) * alpha
                doubleArrayOf(a * ((a + 1) + (a - 1) * cw + sa), -2 * a * ((a - 1) + (a + 1) * cw), a * ((a + 1) + (a - 1) * cw - sa),
                    (a + 1) - (a - 1) * cw + sa, 2 * ((a - 1) - (a + 1) * cw), (a + 1) - (a - 1) * cw - sa) }
            else -> doubleArrayOf(1 + alpha * a, -2 * cw, 1 - alpha * a, 1 + alpha / a, -2 * cw, 1 - alpha / a) // peak
        }
        val ww = 2 * PI * f / SAMPLE_RATE
        val nr = c[0] + c[1] * cos(ww) + c[2] * cos(2 * ww); val ni = -(c[1] * sin(ww) + c[2] * sin(2 * ww))
        val dr = c[3] + c[4] * cos(ww) + c[5] * cos(2 * ww); val di = -(c[4] * sin(ww) + c[5] * sin(2 * ww))
        val num = nr * nr + ni * ni
        val den = dr * dr + di * di
        if (num <= 0.0 || den <= 0.0) return -120.0
        return 10 * log10(num / den)
    }

    /** Sum of all bands at [f]. */
    fun totalDb(eq: FloatArray, f: Double): Double = (0 until BANDS).sumOf { bandDb(eq, it, f) }

    /** Frequency at position t (0..1) of a log axis from 20 Hz to 20 kHz, and its inverse. */
    fun freqAt(t: Double): Double = F_MIN * (F_MAX / F_MIN).pow(t)
    fun posOf(f: Double): Double = (log10(f) - log10(F_MIN)) / (log10(F_MAX) - log10(F_MIN))

    /** Grid lines of a log axis: every 1..9 × decade between 20 Hz and 20 kHz. */
    fun gridFreqs(): List<Double> = (1..4).flatMap { d -> (1..9).map { it * 10.0.pow(d) } }.filter { it in F_MIN..F_MAX }

    /** Labels shown under the graph, as in the Stage app. */
    val LABELS: List<Pair<Double, String>> = listOf(20.0 to "20", 50.0 to "50", 100.0 to "100", 200.0 to "200", 500.0 to "500",
        1000.0 to "1.0k", 2000.0 to "2.0k", 5000.0 to "5.0k", 10000.0 to "10.0k", 20000.0 to "20.0k")
}
