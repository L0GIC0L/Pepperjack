package io.github.l0gic0l.pepperjack.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class SpectrumTest {
    /** Unevenly spaced points, as SPICE makes them. */
    private fun sampled(stop: Double, step: Double, f: (Double) -> Double): Pair<DoubleArray, DoubleArray> {
        val times = ArrayList<Double>()
        var t = 0.0
        var i = 0
        while (t < stop) {
            times += t
            t += step * (1 + 0.5 * sin(i++ * 0.7))
        }
        times += stop
        return times.toDoubleArray() to DoubleArray(times.size) { f(times[it]) }
    }

    private fun Spectrum.near(hz: Double) = db.filterIndexed { i, _ -> abs(frequency[i] - hz) < hz * 0.05 }.max()

    @Test
    fun aSineIsOnePeakAtItsRmsLevel() {
        val (t, v) = sampled(20e-3, 1e-6) { 3 + 2 * sin(2 * PI * 1000 * it) }
        val s = Spectrum.of(t, v)!!
        assertEquals(20 * log10(sqrt(2.0)), s.near(1000.0), 0.05)
        assertEquals(1000.0, s.frequency[s.db.indices.maxBy { s.db[it] }], 1.0)
        assertTrue("${s.near(3000.0)}", s.near(3000.0) < -90)
        assertEquals(50.0, s.frequency.first(), 1e-6)
    }

    @Test
    fun squareWavesHaveOddHarmonics() {
        // Slightly slanted edges, so that interpolation has something to go by.
        val (t, v) = sampled(10e-3, 0.5e-6) { (sin(2 * PI * 1000 * it) * 500).coerceIn(-1.0, 1.0) }
        val d = Distortion.of(t, v)!!
        assertEquals(1000.0, d.frequency, 0.1)
        assertEquals(4 / PI, d.level, 0.002)
        assertEquals(1 / 3.0, d.harmonics[1], 0.001)
        assertEquals(1 / 5.0, d.harmonics[3], 0.001)
        assertTrue(d.harmonics[0] < 0.001)
        // 1/9 + 1/25 + 1/49 + 1/81, up to the tenth harmonic.
        assertEquals(0.4288, d.thd, 0.002)
        assertTrue("${d.cycles}", d.cycles in 9..10)
    }

    @Test
    fun knownDistortionIsMeasured() {
        val (t, v) = sampled(5e-3, 1e-6) { sin(2 * PI * 1000 * it) + 0.03 * sin(4 * PI * 1000 * it) + 0.04 * sin(6 * PI * 1000 * it) }
        assertEquals(0.05, Distortion.of(t, v)!!.thd, 1e-4)
    }

    @Test
    fun cursorsCutOffTheStart() {
        val (t, v) = sampled(10e-3, 1e-6) { if (it < 2e-3) 5.0 else sin(2 * PI * 1000 * it) }
        assertTrue(Distortion.of(t, v, 3e-3, 10e-3)!!.thd < 1e-3)
        assertEquals(0.0, Spectrum.of(t, v, 3e-3, 10e-3)!!.near(1000.0) + 20 * log10(sqrt(2.0)), 0.05)
    }

    @Test
    fun nothingToMeasure() {
        val (t, v) = sampled(1e-3, 1e-6) { 1.0 }
        assertNull(Distortion.of(t, v))
        assertNotNull(Spectrum.of(t, v))
        assertNull(Spectrum.of(doubleArrayOf(0.0, 1.0), doubleArrayOf(0.0, 1.0)))
        assertNull(Spectrum.of(t, v, 2.0, 3.0))
    }
}
