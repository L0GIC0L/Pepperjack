package io.github.l0gic0l.pepperjack.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

class MeasurementsTest {
    private fun sampled(cycles: Int, perCycle: Int, f: (Double) -> Double): Pair<DoubleArray, DoubleArray> {
        val n = cycles * perCycle + 1
        val t = DoubleArray(n) { it * 1e-3 / perCycle }
        return t to DoubleArray(n) { f(t[it]) }
    }

    @Test
    fun sineWithOffset() {
        val (t, v) = sampled(10, 400) { 2 + sin(2 * PI * 1000 * it) }
        val s = WaveStats.of(t, v)!!
        assertEquals(2.0, s.mean, 1e-6)
        assertEquals(sqrt(4.5), s.rms, 1e-5)
        assertEquals(1 / sqrt(2.0), s.acRms, 1e-4)
        assertEquals(2.0, s.peakToPeak, 1e-4)
        assertEquals(1000.0, s.frequency!!, 0.5)
        assertEquals(1e-3, s[Measure.PERIOD]!!, 1e-6)
    }

    @Test
    fun windowInterpolatesAtItsEdges() {
        val t = doubleArrayOf(0.0, 1.0)
        val v = doubleArrayOf(0.0, 1.0)
        val s = WaveStats.of(t, v, from = 0.75, to = 0.25)!!
        assertEquals(0.25, s.min, 1e-12)
        assertEquals(0.75, s.max, 1e-12)
        assertEquals(0.5, s.mean, 1e-12)
        assertNull(s.frequency)
    }

    @Test
    fun meanIsWeightedByTimeNotBySample() {
        // Five samples crowd into the last tenth of the run, as SPICE does at an edge.
        val t = doubleArrayOf(0.0, 0.9, 0.92, 0.94, 0.96, 0.98, 1.0)
        val v = doubleArrayOf(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        val s = WaveStats.of(t, v)!!
        assertEquals(0.91, s.mean, 1e-9)
    }

    @Test
    fun operatingPointIsAFlatLine() {
        val s = WaveStats.of(null, doubleArrayOf(-3.0))!!
        assertEquals(-3.0, s.mean, 0.0)
        assertEquals(3.0, s.rms, 0.0)
        assertEquals(0.0, s.peakToPeak, 0.0)
        assertNull(s.frequency)
    }

    @Test
    fun noiseNearTheMidLevelCountsOnce() {
        // A square wave with a little ringing on each edge still reads its true rate.
        val (t, v) = sampled(20, 200) { time ->
            val phase = (time * 500) % 1.0
            (if (phase < 0.5) 0.0 else 5.0) + 0.3 * sin(2 * PI * 20_000 * time)
        }
        assertEquals(500.0, WaveStats.of(t, v)!!.frequency!!, 1.0)
    }

    @Test
    fun maskToggles() {
        var mask = 0
        mask = Measure.toggle(mask, Measure.RMS)
        mask = Measure.toggle(mask, Measure.FREQUENCY)
        assertEquals(listOf(Measure.RMS, Measure.FREQUENCY), Measure.fromMask(mask))
        mask = Measure.toggle(mask, Measure.RMS)
        assertEquals(listOf(Measure.FREQUENCY), Measure.fromMask(mask))
    }

    @Test
    fun anRcStepRisesInTwoPointTwoTimeConstants() {
        val t = DoubleArray(20_001) { it * 1e-6 }
        val s = WaveStats.of(t, DoubleArray(t.size) { 5 * (1 - exp(-t[it] / 1e-3)) })!!
        assertEquals(ln(9.0) * 1e-3, s[Measure.RISE_TIME]!!, 2e-5)
        assertNull(s[Measure.FALL_TIME])
        assertEquals(0.0, s[Measure.OVERSHOOT]!!, 1.0)
        assertEquals("— s", Measure.FALL_TIME.text(null, "V"))
    }

    @Test
    fun ringingIsOvershootAndNotHeight() {
        // A second order step with a damping of 0.5 overshoots by 16.3 %, up or down.
        val zeta = 0.5
        val wd = sqrt(1 - zeta * zeta)
        val t = DoubleArray(40_001) { it * 1e-3 }
        val step = DoubleArray(t.size) { 1 - exp(-zeta * t[it]) * (cos(wd * t[it]) + zeta / wd * sin(wd * t[it])) }
        val up = WaveStats.of(t, step)!!
        assertEquals(16.3, up[Measure.OVERSHOOT]!!, 0.3)
        assertEquals(1.64, up[Measure.RISE_TIME]!!, 0.03)
        assertEquals("16.3 %", Measure.OVERSHOOT.text(16.3, "V"))
        val down = WaveStats.of(t, DoubleArray(t.size) { 3 - 2 * step[it] })!!
        assertEquals(16.3, down[Measure.OVERSHOOT]!!, 0.3)
        assertEquals(1.64, down[Measure.FALL_TIME]!!, 0.03)
    }

    @Test
    fun edgesOfASquareWaveAndASine() {
        // 5 V with edges of 10 µs up and 20 µs down.
        val t = doubleArrayOf(0.0, 1e-4, 1.1e-4, 5e-4, 5.2e-4, 1e-3, 1.01e-3, 1.5e-3)
        val square = WaveStats.of(t, doubleArrayOf(0.0, 0.0, 5.0, 5.0, 0.0, 0.0, 5.0, 5.0))!!
        assertEquals(8e-6, square[Measure.RISE_TIME]!!, 1e-9)
        assertEquals(16e-6, square[Measure.FALL_TIME]!!, 1e-9)
        assertEquals(0.0, square[Measure.OVERSHOOT]!!, 0.01)
        // A sine takes 0.295 of its period from 10 to 90 %.
        val (x, v) = sampled(5, 1000) { sin(2 * PI * 1000 * it) }
        val sine = WaveStats.of(x, v)!!
        assertEquals(0.295e-3, sine[Measure.RISE_TIME]!!, 0.01e-3)
        assertEquals(0.0, sine[Measure.OVERSHOOT]!!, 1.0)
    }

    @Test
    fun aFlatLineHasNoEdges() {
        val s = WaveStats.of(doubleArrayOf(0.0, 1.0, 2.0), doubleArrayOf(3.0, 3.0, 3.0))!!
        assertNull(s[Measure.RISE_TIME])
        assertNull(s[Measure.OVERSHOOT])
    }
}
