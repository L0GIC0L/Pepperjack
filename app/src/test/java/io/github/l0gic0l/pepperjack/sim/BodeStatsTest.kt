package io.github.l0gic0l.pepperjack.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class BodeStatsTest {
    private val f = DoubleArray(801) { 10.0.pow(it / 100.0) }

    /** A gain of [dc] with poles at [poles] and a zero at 0 Hz against [highPass], plotted with 1 V in. */
    private fun gain(dc: Double, vararg poles: Double, highPass: Double? = null, inverted: Boolean = false): Vector {
        val magnitude = DoubleArray(f.size) { i ->
            poles.fold(dc) { m, p -> m / sqrt(1 + (f[i] / p).pow(2)) } * (highPass?.let { (f[i] / it) / sqrt(1 + (f[i] / it).pow(2)) } ?: 1.0)
        }
        val phase = DoubleArray(f.size) { i ->
            poles.fold(if (inverted) PI else 0.0) { a, p -> a - atan(f[i] / p) } + (highPass?.let { PI / 2 - atan(f[i] / it) } ?: 0.0)
        }
        return Vector("out", Quantity.VOLTAGE, DoubleArray(f.size) { magnitude[it] * cos(phase[it]) }, DoubleArray(f.size) { magnitude[it] * sin(phase[it]) })
    }

    @Test
    fun aLowPassReachesDownToDc() {
        val s = BodeStats.of(f, gain(10.0, 1591.5))!!
        assertEquals(20.0, s[BodeMeasure.PEAK]!!, 0.01)
        assertEquals(1591.5, s[BodeMeasure.BANDWIDTH]!!, 2.0)
        assertEquals(1591.5, s[BodeMeasure.UPPER]!!, 2.0)
        assertNull(s[BodeMeasure.LOWER])
        assertEquals("— Hz", BodeMeasure.LOWER.text(s[BodeMeasure.LOWER]))
    }

    @Test
    fun aBandPassHasTwoCorners() {
        val s = BodeStats.of(f, gain(1.0, 1e5, highPass = 100.0))!!
        assertEquals(100.0, s[BodeMeasure.LOWER]!!, 1.0)
        assertEquals(1e5, s[BodeMeasure.UPPER]!!, 500.0)
        assertEquals(1e5 - 100, s[BodeMeasure.BANDWIDTH]!!, 500.0)
        assertNull("it never gains more than 1", s[BodeMeasure.UNITY])
    }

    @Test
    fun marginsOfALoopWithThreePoles() {
        // Three poles at 1 kHz: −180° at √3 kHz, where the gain is down by 8.
        for (inverted in listOf(false, true)) {
            val s = BodeStats.of(f, gain(4.0, 1e3, 1e3, 1e3, inverted = inverted))!!
            assertEquals(20 * log10(2.0), s[BodeMeasure.GAIN_MARGIN]!!, 0.05)
            val unity = 1e3 * sqrt(4.0.pow(2.0 / 3) - 1)
            assertEquals(unity, s[BodeMeasure.UNITY]!!, unity / 200)
            assertEquals(180 - 3 * Math.toDegrees(atan(unity / 1e3)), s[BodeMeasure.PHASE_MARGIN]!!, 0.3)
            assertEquals("27.1°", BodeMeasure.PHASE_MARGIN.text(s[BodeMeasure.PHASE_MARGIN]))
        }
    }

    @Test
    fun anUnstableLoopHasNegativeMargins() {
        val s = BodeStats.of(f, gain(100.0, 1e3, 1e3, 1e3))!!
        assertEquals(-20 * log10(12.5), s[BodeMeasure.GAIN_MARGIN]!!, 0.05)
        assertEquals(true, s[BodeMeasure.PHASE_MARGIN]!! < 0)
    }

    @Test
    fun onlyBetweenTheCursors() {
        val s = BodeStats.of(f, gain(10.0, 1e3), from = 1.0, to = 500.0)!!
        assertNull(s[BodeMeasure.BANDWIDTH])
        assertNull(BodeStats.of(f, gain(10.0, 1e3), from = 5.0, to = 5.001))
    }
}
