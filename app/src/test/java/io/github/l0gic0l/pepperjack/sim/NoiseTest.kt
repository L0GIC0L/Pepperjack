package io.github.l0gic0l.pepperjack.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoiseTest {
    private fun density(name: String, value: Double) = Vector(name, Quantity.VOLTAGE_DENSITY, doubleArrayOf(value, value))
    private fun total(name: String, value: Double) = Vector(name, Quantity.VOLTAGE, doubleArrayOf(value))
    private val frequency = Vector("frequency", Quantity.FREQUENCY, doubleArrayOf(1.0, 10.0))

    /** The names are ngspice 47's, for an R1, an R1_B, a Q1, a switch, and a subcircuit with two resistors. */
    private val spectrum = Plot(
        "noise1", "noise", PlotKind.NOISE, frequency,
        listOf(
            density("inoise_spectrum", 1.0), density("onoise_spectrum", 10.0),
            density("onoise_q1", 5.0), density("onoise_q1_1overf", 3.0), density("onoise_q1_ib", 4.0),
            density("onoise_r1", 2.0), density("onoise_r1_thermal", 2.0), density("onoise_r1_1overf", 0.0),
            density("onoise_r1_b", 1.0), density("onoise_r1_b_thermal", 1.0),
            density("onoise_s1", 0.5),
            density("onoise_r.xu1.r5", 3.0), density("onoise_r.xu1.r5_thermal", 3.0),
            density("onoise_r.xu1.r6", 4.0), density("onoise_r.xu1.r6_thermal", 4.0),
        ),
    )
    private val totals = Plot(
        "noise2", "noise", PlotKind.NOISE, total("onoise_total_r1_1overf", 0.0),
        listOf(
            Vector("inoise_total", Quantity.CURRENT, doubleArrayOf(0.1)), total("inoise_total_r1", 0.01), total("onoise_total", 6.0),
            total("onoise_total_r1", 2.0), total("onoise_total_r1_thermal", 2.0),
            total("onoise_total_r.xu1.r5", 3.0), total("onoise_total_r.xu1.r5_thermal", 3.0),
            total("onoise_total_r.xu1.r6", 4.0), total("onoise_total_r.xu1.r6_thermal", 4.0),
        ),
    )

    @Test
    fun oneTracePerPart() {
        val other = Plot("op1", "op", PlotKind.OP, null, listOf(total("out", 1.0)))
        val plots = Noise.tidy(listOf(other, spectrum, totals))
        assertEquals(listOf(other.name, "noise1"), plots.map { it.name })
        val vectors = plots.last().vectors
        assertEquals(listOf("Output noise", "Input noise", "Q1", "R1", "R1_B", "S1", "XU1"), vectors.map { it.label })
        assertEquals(listOf(10.0, 1.0, 5.0, 2.0, 1.0, 0.5, 5.0), vectors.map { it.real[1] })
        assertEquals(emptyList<Vector>(), vectors.filter { it.isInternal })
    }

    @Test
    fun totalsNameTheNoisiestFirst() {
        val noise = Noise.tidy(listOf(spectrum, totals)).single().noise!!
        assertEquals(6.0, noise.output, 0.0)
        assertEquals(0.1, noise.input, 0.0)
        assertEquals("A", noise.inputUnit)
        assertEquals(listOf("XU1" to 5.0, "R1" to 2.0), noise.parts)
    }

    @Test
    fun aNetlistMayAskForNoParts() {
        val plain = spectrum.copy(vectors = spectrum.vectors.take(2))
        assertEquals(2, Noise.tidy(listOf(plain)).single().vectors.size)
        assertNull(Noise.tidy(listOf(plain)).single().noise)
    }
}
