package io.github.l0gic0l.pepperjack.spice

import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.Circuit
import io.github.l0gic0l.pepperjack.model.CircuitKind
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.Repeat
import io.github.l0gic0l.pepperjack.model.SWEEP_TEMPERATURE
import io.github.l0gic0l.pepperjack.model.Schematic
import io.github.l0gic0l.pepperjack.model.SpiceDialect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VariationsTest {
    private fun part(id: Long, kind: PartKind, ref: String, value: String) = Part(id, kind, ref, 0, (id * 10).toInt(), value = value)

    private val parts = listOf(
        part(1, PartKind.RESISTOR, "R1", "10k"),
        part(2, PartKind.CAPACITOR, "C1", "1u Rser=2"),
        part(3, PartKind.VOLTAGE, "V1", "DC 5 AC 1"),
        part(4, PartKind.VOLTAGE, "V2", "SINE(0 1 1k)"),
        part(5, PartKind.RESISTOR, "R2", "{R}"),
        part(6, PartKind.INDUCTOR, "L1", "2.2Meg"),
    )

    private fun circuit(config: AnalysisConfig) = Circuit("t", "Test", CircuitKind.SCHEMATIC, Schematic(parts), analysis = config)
    private fun values(v: Variant, ref: String) = v.circuit.schematic.parts.first { it.ref == ref }.value
    private fun number(v: Variant, ref: String) = Variations.valueOf(v.circuit.schematic.parts.first { it.ref == ref })!!

    @Test
    fun onlyPlainNumbersCanChange() {
        assertEquals(listOf("R1", "C1", "V1", "L1"), Variations.sweepable(parts).map { it.ref })
        assertEquals(5.0, Variations.valueOf(parts[2])!!, 0.0)
    }

    @Test
    fun onceIsTheCircuitItself() {
        val once = Variations.of(circuit(AnalysisConfig())).variants.single()
        assertNull(once.label)
        assertEquals(parts, once.circuit.schematic.parts)
    }

    @Test
    fun sweepsGoEvenlyOrByRatio() {
        val config = AnalysisConfig(repeat = Repeat.SWEEP, sweepPart = "R1", sweepFrom = "1k", sweepTo = "100k", sweepPoints = 3)
        val even = Variations.of(circuit(config)).variants
        assertEquals(listOf("1k", "50.5k", "100k"), even.map { values(it, "R1") })
        assertEquals(listOf("R1=1k", "R1=50.5k", "R1=100k"), even.map { it.label })
        assertEquals(listOf("1k", "10k", "100k"), Variations.of(circuit(config.copy(sweepLog = true))).variants.map { values(it, "R1") })
        // What comes with the number stays.
        val source = Variations.of(circuit(config.copy(sweepPart = "V1", sweepFrom = "1", sweepTo = "3"))).variants
        assertEquals(listOf("DC 1 AC 1", "DC 2 AC 1", "DC 3 AC 1"), source.map { values(it, "V1") })
    }

    @Test
    fun theTemperatureIsSwept() {
        val config = AnalysisConfig(repeat = Repeat.SWEEP, sweepPart = SWEEP_TEMPERATURE, sweepFrom = "-40 °C", sweepTo = "85", sweepPoints = 3)
        val cold = circuit(config).let { it.copy(schematic = it.schematic.copy(directives = ".temp 50\n.options reltol=1e-4")) }
        val runs = Variations.of(cold).variants
        assertEquals(listOf("-40 °C", "22.5 °C", "85 °C"), runs.map { it.label })
        val lines = runs.map { run -> Netlister.netlist(run.circuit).text.lines().filter { it.startsWith(".temp") || it.startsWith(".options") } }
        assertEquals(listOf("-40", "22.5", "85").map { listOf(".temp $it", ".options reltol=1e-4") }, lines)
        val impossible = Variations.of(circuit(config.copy(sweepFrom = "-300")))
        assertNull(impossible.variants.single().label)
        assertEquals(1, impossible.warnings.size)
    }

    @Test
    fun aCircuitHasATemperature() {
        fun of(temperature: String, directives: String = "") = Netlister.netlist(circuit(AnalysisConfig(temperature = temperature)).let { it.copy(schematic = it.schematic.copy(directives = directives)) })
        fun lines(result: NetlistResult) = result.text.lines().filter { it.startsWith(".temp") }
        assertEquals(emptyList<String>(), lines(of("")))
        assertEquals(listOf(".temp 85"), lines(of("85C")))
        // As with the analysis, a directive is in charge.
        assertEquals(listOf(".temp 50"), lines(of("85", ".temp 50")))
        assertEquals(emptyList<String>(), lines(of("warm")))
        assertEquals(1, of("warm").warnings.size - of("").warnings.size)
    }

    @Test
    fun aSweepThatMakesNoSenseRunsOnce() {
        val config = AnalysisConfig(repeat = Repeat.SWEEP, sweepPart = "R9", sweepFrom = "1", sweepTo = "2")
        for (c in listOf(config, config.copy(sweepPart = "R1", sweepTo = "x"), config.copy(sweepPart = "R1", sweepFrom = "0", sweepLog = true))) {
            val set = Variations.of(circuit(c))
            assertEquals(1, set.variants.size)
            assertEquals(1, set.warnings.size)
        }
    }

    @Test
    fun randomRunsStayWithinTheTolerance() {
        val config = AnalysisConfig(repeat = Repeat.TOLERANCE, toleranceR = "1 %", toleranceC = "20", toleranceL = "0", toleranceRuns = 50)
        val set = Variations.of(circuit(config))
        assertEquals(51, set.variants.size)
        assertEquals(Variations.NOMINAL, set.variants.first().label)
        assertEquals(parts, set.variants.first().circuit.schematic.parts)
        val runs = set.variants.drop(1)
        assertTrue(runs.all { number(it, "R1") in 9_900.0..10_100.0 && number(it, "C1") in 0.8e-6..1.2e-6 })
        assertTrue(runs.maxOf { number(it, "C1") } > 1.1e-6 && runs.minOf { number(it, "C1") } < 0.9e-6)
        assertTrue(runs.all { values(it, "C1").endsWith(" Rser=2") && values(it, "V1") == "DC 5 AC 1" && values(it, "L1") == "2.2Meg" })
        assertEquals(set.variants, Variations.of(circuit(config)).variants)
    }

    @Test
    fun limitsAreEveryCombination() {
        val config = AnalysisConfig(repeat = Repeat.LIMITS, toleranceR = "10", toleranceC = "50", toleranceL = "0")
        val runs = Variations.of(circuit(config)).variants.drop(1)
        assertEquals(
            setOf("9k" to "500n Rser=2", "11k" to "500n Rser=2", "9k" to "1.5u Rser=2", "11k" to "1.5u Rser=2"),
            runs.map { values(it, "R1") to values(it, "C1") }.toSet(),
        )
        assertEquals(4, runs.size)
        assertEquals(1, Variations.of(circuit(AnalysisConfig(repeat = Repeat.LIMITS, toleranceR = "0", toleranceC = "0", toleranceL = ""))).warnings.size)
    }

    @Test
    fun aPartsOwnToleranceCounts() {
        val own = mapOf("R1" to "0.1%", "L1" to "0", "V1" to "x")
        val config = AnalysisConfig(repeat = Repeat.LIMITS, toleranceR = "10", toleranceC = "0", toleranceL = "50", toleranceSource = "20")
        val c = circuit(config).let { c -> c.copy(schematic = c.schematic.copy(parts = c.schematic.parts.map { it.copy(tolerance = own[it.ref] ?: "") })) }
        val runs = Variations.of(c).variants.drop(1)
        // What is no number counts as none of its own.
        assertEquals(setOf("9.99k" to "DC 4 AC 1", "10.01k" to "DC 4 AC 1", "9.99k" to "DC 6 AC 1", "10.01k" to "DC 6 AC 1"), runs.map { values(it, "R1") to values(it, "V1") }.toSet())
        assertTrue(runs.all { values(it, "L1") == "2.2Meg" })
    }

    @Test
    fun runsMultiplyWithAStep() {
        val step = "* t\nR1 a 0 {R}\nV1 a 0 1\n.step param R list 1 2\n.op\n.end\n"
        val deck = Preprocessor.prepare(listOf("A" to step, "B" to step), SpiceDialect.LTSPICE)
        assertEquals(listOf("A, R=1", "A, R=2", "B, R=1", "B, R=2"), deck.runs.map { it.label })
        assertEquals(listOf(null), Preprocessor.prepare(listOf(null to "* t\n.op\n.end"), SpiceDialect.LTSPICE).runs.map { it.label })
        val many = Preprocessor.prepare(List(60) { "$it" to step }, SpiceDialect.LTSPICE)
        assertEquals(Variations.MAX_RUNS + 1, many.runs.size)
        assertEquals(1, many.warnings.size)
    }
}
