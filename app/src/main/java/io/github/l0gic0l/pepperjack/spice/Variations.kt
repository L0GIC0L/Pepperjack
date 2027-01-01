package io.github.l0gic0l.pepperjack.spice

import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.Circuit
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.Repeat
import io.github.l0gic0l.pepperjack.model.SWEEP_TEMPERATURE
import io.github.l0gic0l.pepperjack.util.Si
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

/** One of the runs of a circuit that is simulated more than once, with values of its own. */
data class Variant(val label: String?, val circuit: Circuit)

data class VariantSet(val variants: List<Variant>, val warnings: List<String> = emptyList())

/** Runs a schematic over and over: with one part's value or the temperature swept, or with every part somewhere in its tolerance. */
object Variations {
    const val NOMINAL = "Nominal"
    const val MAX_RUNS = 100
    /** Up to this many parts every combination of their limits runs. */
    private const val ALL_LIMITS = 6

    private val number = Regex("""[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?[a-zA-Zµμ]*""")
    private val dc = Regex("""(?i)^(?:dc\s*=?\s*)?(${number.pattern})(?=\s|$)""")

    /** Parts whose value is a plain number that can be changed: "10k", "10u Rser=1", "DC 5 AC 1". */
    fun sweepable(parts: List<Part>): List<Part> = parts.filter { valueOf(it) != null }

    fun valueOf(part: Part): Double? = valueRange(part)?.let { Si.parse(part.value.substring(it)) }

    private fun valueRange(part: Part): IntRange? {
        val group = when (part.kind) {
            PartKind.RESISTOR, PartKind.CAPACITOR, PartKind.INDUCTOR, PartKind.VOLTAGE, PartKind.CURRENT -> dc.find(part.value)?.groups?.get(1)
            else -> null
        } ?: return null
        return group.range.takeIf { Si.parse(group.value) != null }
    }

    private fun Part.withValue(value: Double) = copy(value = value.let { v -> valueRange(this)!!.let { this.value.replaceRange(it, Si.formatSpice(v)) } })

    private fun Circuit.withParts(change: (Part) -> Part) = copy(schematic = schematic.copy(parts = schematic.parts.map(change)))

    fun of(circuit: Circuit): VariantSet = when (circuit.analysis.repeat) {
        Repeat.ONCE -> VariantSet(listOf(Variant(null, circuit)))
        Repeat.SWEEP -> sweep(circuit)
        Repeat.TOLERANCE, Repeat.LIMITS -> tolerance(circuit)
    }

    private fun sweep(circuit: Circuit): VariantSet {
        val config = circuit.analysis
        val once = listOf(Variant(null, circuit))
        if (config.sweepPart == SWEEP_TEMPERATURE) return temperatures(circuit)
        val part = sweepable(circuit.schematic.parts).firstOrNull { it.ref.equals(config.sweepPart, ignoreCase = true) }
            ?: return VariantSet(once, listOf("There is no part ${config.sweepPart} with a number to sweep; running once."))
        val from = Si.parse(config.sweepFrom)
        val to = Si.parse(config.sweepTo)
        if (from == null || to == null || (config.sweepLog && (from <= 0 || to <= 0))) {
            return VariantSet(once, listOf("The sweep of ${part.ref} needs two numbers to go between; running once."))
        }
        val points = config.sweepPoints.coerceIn(2, MAX_RUNS)
        return VariantSet(
            (0 until points).map { i ->
                val f = i / (points - 1.0)
                val value = if (config.sweepLog) from * (to / from).pow(f) else from + (to - from) * f
                val swept = part.withValue(value)
                Variant("${part.ref}=${Si.format(value, digits = 3)}", circuit.withParts { if (it.id == part.id) swept else it })
            },
        )
    }

    private fun temperatures(circuit: Circuit): VariantSet {
        val config = circuit.analysis
        val from = Temperature.parse(config.sweepFrom)
        val to = Temperature.parse(config.sweepTo)
        if (from == null || to == null) {
            return VariantSet(listOf(Variant(null, circuit)), listOf("The sweep of the temperature needs two numbers of °C to go between; running once."))
        }
        // A temperature among the directives would win over each run's own.
        val schematic = circuit.schematic.copy(directives = Temperature.removeFrom(circuit.schematic.directives))
        val points = config.sweepPoints.coerceIn(2, MAX_RUNS)
        return VariantSet(
            (0 until points).map { i ->
                val value = from + (to - from) * i / (points - 1)
                Variant(Si.format(value, "°C", digits = 4), circuit.copy(schematic = schematic, analysis = config.copy(temperature = Temperature.spice(value))))
            },
        )
    }

    /** The tolerance in percent that [part] has when it has none of its own. */
    fun usualTolerance(config: AnalysisConfig, part: Part): String = when (part.kind) {
        PartKind.RESISTOR -> config.toleranceR
        PartKind.CAPACITOR -> config.toleranceC
        PartKind.INDUCTOR -> config.toleranceL
        else -> config.toleranceSource
    }

    fun percent(text: String): Double? = Si.parse(text.trim().removeSuffix("%").trim())

    /** How far off [part] may be, as a part of its value. */
    private fun AnalysisConfig.toleranceOf(part: Part): Double = (percent(part.tolerance) ?: percent(usualTolerance(this, part)) ?: 0.0) / 100

    private fun tolerance(circuit: Circuit): VariantSet {
        val config = circuit.analysis
        val parts = sweepable(circuit.schematic.parts).filter { config.toleranceOf(it) > 0 && valueOf(it) != 0.0 }
        val nominal = Variant(NOMINAL, circuit)
        if (parts.isEmpty()) return VariantSet(listOf(Variant(null, circuit)), listOf("No part has a tolerance; running once."))
        // The same runs each time, so that a change in the results comes from a change in the circuit.
        val random = Random(1)
        val offsets: List<Map<Long, Double>> = if (config.repeat == Repeat.LIMITS && parts.size <= ALL_LIMITS) {
            (0 until (1 shl parts.size)).map { bits -> parts.withIndex().associate { (i, p) -> p.id to if (bits shr i and 1 == 1) 1.0 else -1.0 } }
        } else {
            val runs = if (config.repeat == Repeat.LIMITS) 1 shl ALL_LIMITS else config.toleranceRuns.coerceIn(2, MAX_RUNS)
            List(runs) { parts.associate { p -> p.id to if (config.repeat == Repeat.LIMITS) (if (random.nextBoolean()) 1.0 else -1.0) else random.nextDouble(-1.0, 1.0) } }
        }
        return VariantSet(
            listOf(nominal) + offsets.mapIndexed { i, offset ->
                Variant(
                    String.format(Locale.ROOT, "Run %d", i + 1),
                    circuit.withParts { p -> offset[p.id]?.let { p.withValue(valueOf(p)!! * (1 + it * config.toleranceOf(p))) } ?: p },
                )
            },
        )
    }
}
