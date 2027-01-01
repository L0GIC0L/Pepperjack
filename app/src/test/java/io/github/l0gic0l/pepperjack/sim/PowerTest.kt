package io.github.l0gic0l.pepperjack.sim

import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.AnalysisType
import io.github.l0gic0l.pepperjack.model.Circuit
import io.github.l0gic0l.pepperjack.model.CircuitKind
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.Schematic
import io.github.l0gic0l.pepperjack.model.Wire
import io.github.l0gic0l.pepperjack.spice.Netlister
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerTest {
    // V1 across R1 and C1, all between (0,0) and (0,4).
    private fun circuit(type: AnalysisType, all: Boolean, rating: String = "", volts: String = "") = Circuit(
        "t", "power", CircuitKind.SCHEMATIC,
        Schematic(
            parts = listOf(
                Part(1, PartKind.VOLTAGE, "V1", 0, 0, value = "DC 10"),
                Part(2, PartKind.RESISTOR, "R1", 4, 0, value = "100", rating = rating),
                Part(3, PartKind.CAPACITOR, "C1", 8, 0, value = "1u", rating = volts),
                Part(4, PartKind.GROUND, "GND", 0, 4),
            ),
            wires = listOf(Wire(10, 0, 0, 4, 0), Wire(11, 4, 0, 8, 0), Wire(12, 0, 4, 4, 4), Wire(13, 4, 4, 8, 4)),
        ),
        analysis = AnalysisConfig(type = type, power = all),
    )

    /** What ngspice would give for [volts] across the parts. */
    private fun run(circuit: Circuit, kind: PlotKind, volts: DoubleArray, label: String? = null): Plot {
        val netlist = Netlister.netlist(circuit)
        val r = DoubleArray(volts.size) { volts[it] / 100 }
        val flows = mapOf(1L to r.map { -it }, 2L to r.toList(), 3L to r.map { 0.0 })
        val vectors = listOf(Vector("n001", Quantity.VOLTAGE, volts)) + netlist.pinCurrents.flatMap { (id, names) ->
            names.mapIndexed { pin, name -> Vector(name, Quantity.CURRENT, flows.getValue(id).map { if (pin == 0) it else -it }.toDoubleArray()) }
        }
        val scale = if (kind == PlotKind.OP) null else Vector("x", Quantity.TIME, DoubleArray(volts.size) { it.toDouble() })
        return Power.withoutMeters(Power.addTo(Plot("p1", "", kind, scale, vectors, label), circuit.schematic, netlist))
    }

    @Test
    fun onlyWhatIsAskedForIsMeasured() {
        fun meters(c: Circuit) = Netlister.netlist(c).text.lines().count { it.startsWith(Netlister.LIVE_AMMETER) }
        assertEquals(0, meters(circuit(AnalysisType.TRAN, false)))
        assertEquals(2, meters(circuit(AnalysisType.TRAN, false, rating = "1/4")))
        assertEquals(6, meters(circuit(AnalysisType.DC, true)))
        assertEquals(0, meters(circuit(AnalysisType.AC, true, rating = "1/4")))
        // Live mode meters every part, and works out the power of the same ones.
        assertEquals(setOf(2L), Netlister.netlist(circuit(AnalysisType.TRAN, false, rating = "1/4"), live = true).measured)
    }

    @Test
    fun powerComesFromThePins() {
        val plot = run(circuit(AnalysisType.OP, true), PlotKind.OP, doubleArrayOf(10.0))
        assertEquals(listOf("n001", "p(v1)", "p(r1)", "p(c1)"), plot.vectors.map { it.name })
        assertEquals(listOf("P(V1)", "P(R1)"), plot.vectors.slice(1..2).map { it.label })
        val (v, r) = plot.power!!
        assertEquals(-1.0, v.typical, 1e-12)
        assertEquals(1.0, r.typical, 1e-12)
        assertNull(r.average)
        assertEquals(1.0, Power.given(plot.power), 1e-12)
        assertTrue(Power.warnings(listOf(plot)).isEmpty())
    }

    @Test
    fun aTransientCountsOnAverage() {
        // 10 V for half of the time: 1 W at most, and half of that on average.
        val volts = doubleArrayOf(10.0, 10.0, 10.0, 0.0, 0.0)
        val cool = run(circuit(AnalysisType.TRAN, false, rating = "1"), PlotKind.TRAN, volts)
        assertEquals(0.625, cool.power!!.single().average!!, 1e-12)
        assertEquals(1.0, cool.power!!.single().highest, 1e-12)
        assertTrue(Power.warnings(listOf(cool)).isEmpty())
        val hot = run(circuit(AnalysisType.TRAN, false, rating = "1/2", volts = "6.3"), PlotKind.TRAN, volts)
        assertEquals(
            listOf("R1 takes 625 mW on average, and is rated for 500 mW.", "C1 gets up to 10 V, and is rated for 6.3 V."),
            Power.warnings(listOf(hot)),
        )
    }

    @Test
    fun theWorstRunWarns() {
        val c = circuit(AnalysisType.DC, false, rating = "0.5")
        val runs = listOf(5.0, 12.0, 10.0).mapIndexed { i, v -> run(c, PlotKind.DC, doubleArrayOf(0.0, v), "Run $i") }
        assertEquals(listOf("R1 takes up to 1.44 W (Run 1), and is rated for 500 mW."), Power.warnings(runs))
    }

    @Test
    fun ratingsAreNumbersOrFractions() {
        assertEquals(0.25, Rating.parse(" 1/4 ")!!, 0.0)
        assertEquals(0.25, Rating.parse("250m")!!, 1e-12)
        for (text in listOf("", "0", "-1", "1/0", "a lot", "1/2/3")) assertNull(text, Rating.parse(text))
    }
}
