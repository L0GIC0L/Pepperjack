package io.github.l0gic0l.pepperjack.sim

import io.github.l0gic0l.pepperjack.model.AnalysisType
import io.github.l0gic0l.pepperjack.model.Circuit
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.Schematic
import io.github.l0gic0l.pepperjack.model.def
import io.github.l0gic0l.pepperjack.spice.NetlistResult
import io.github.l0gic0l.pepperjack.util.Si
import java.util.Locale
import kotlin.math.abs

/** What a part must not go beyond, which depends on its kind. */
enum class Rating(val label: String, val unit: String) {
    POWER("Power rating", "W"), VOLTAGE("Voltage rating", "V"), CURRENT("Current rating", "A");

    companion object {
        /** Sources, meters and ideal parts have none. */
        fun of(kind: PartKind): Rating? = when (kind) {
            PartKind.CAPACITOR -> VOLTAGE
            PartKind.INDUCTOR -> CURRENT
            PartKind.RESISTOR, PartKind.POT, PartKind.DIODE, PartKind.ZENER, PartKind.LED, PartKind.SCHOTTKY,
            PartKind.NPN, PartKind.PNP, PartKind.NMOS, PartKind.PMOS, PartKind.NJFET, PartKind.PJFET,
            PartKind.OPAMP5, PartKind.COMPARATOR, PartKind.REGULATOR, PartKind.REGULATOR_ADJ, PartKind.TIMER555,
            PartKind.OPTO, PartKind.SCR, PartKind.UJT, PartKind.CUSTOM -> POWER
            else -> null
        }

        /** "0.25", "250m" or "1/4"; null for what is not a number above zero. */
        fun parse(text: String): Double? {
            val parts = text.trim().split('/')
            val value = when (parts.size) {
                1 -> Si.parse(parts[0])
                2 -> Si.parse(parts[0])?.let { a -> Si.parse(parts[1])?.let { b -> a / b } }
                else -> null
            }
            return value?.takeIf { it > 0 && it.isFinite() }
        }
    }
}

/** What a part of the sheet took in one run. It is below zero for a part that gives power. */
data class PartPower(
    val partId: Long,
    val ref: String,
    /** The trace with its power. */
    val vector: String,
    /** Over the time of a run; of a DC sweep or an operating point there is none. */
    val average: Double?,
    val lowest: Double,
    val highest: Double,
    val rating: Rating?,
    /** What the part can take, if that is known, and what it had to. */
    val limit: Double?,
    val stress: Double,
    val canGive: Boolean,
) {
    val beyond: Boolean get() = limit != null && stress > limit
    /** The one figure to go by: a part warms up with its average, and a sweep has its worst point. */
    val typical: Double get() = average ?: if (abs(lowest) > abs(highest)) lowest else highest
}

object Power {
    private val unmeasured = setOf(PartKind.AMMETER, PartKind.LCD_AMMETER, PartKind.VOLTMETER, PartKind.LCD_VOLTMETER)

    fun limitOf(part: Part): Double? = Rating.of(part.kind)?.let { Rating.parse(part.rating) }

    /** The parts whose power a run of [circuit] works out: all of them if it is asked for, and otherwise those with a rating. */
    fun measured(circuit: Circuit): Set<Long> {
        if (circuit.analysis.type == AnalysisType.AC || circuit.analysis.type == AnalysisType.NOISE) return emptySet()
        return circuit.schematic.parts
            .filter { it.def.emitsSpice && it.kind !in unmeasured && (circuit.analysis.power || limitOf(it) != null) }
            .mapTo(LinkedHashSet()) { it.id }
    }

    /** [circuit] as others know it, without the meters that [measured] parts need. */
    fun unmeasured(circuit: Circuit): Circuit = circuit.copy(
        analysis = circuit.analysis.copy(power = false),
        schematic = circuit.schematic.copy(parts = circuit.schematic.parts.map { it.copy(rating = "") }),
    )

    /** Adds a trace P(R1) for each measured part to [plot], from the voltage and the current at each of its pins. */
    fun addTo(plot: Plot, schematic: Schematic, netlist: NetlistResult): Plot {
        if (netlist.measured.isEmpty() || (plot.kind != PlotKind.OP && plot.kind != PlotKind.TRAN && plot.kind != PlotKind.DC)) return plot
        val byName = plot.vectors.associateBy { it.name.lowercase(Locale.ROOT) }
        val times = plot.scale?.real?.takeIf { plot.kind == PlotKind.TRAN }
        val traces = mutableListOf<Vector>()
        val powers = mutableListOf<PartPower>()
        for (part in schematic.parts) {
            if (part.id !in netlist.measured) continue
            val currents = netlist.pinCurrents[part.id].orEmpty().map { byName[it]?.real ?: return@map null }
            val nets = netlist.pinNets[part.id].orEmpty()
            val voltages = nets.map { net -> if (net == "0") ZERO else byName[net.lowercase(Locale.ROOT)]?.real }
            if (currents.isEmpty() || currents.size != voltages.size || null in currents || null in voltages) continue
            val size = currents.minOf { it!!.size }
            fun v(pin: Int, i: Int) = voltages[pin]!!.let { if (it === ZERO) 0.0 else it.getOrElse(i) { Double.NaN } }
            val power = DoubleArray(size) { i -> currents.indices.sumOf { pin -> v(pin, i) * currents[pin]!![i] } }
            val valid = power.filterNot { it.isNaN() }
            if (valid.isEmpty()) continue
            val average = times?.let { WaveStats.of(it, power)?.mean }
            val rating = Rating.of(part.kind)
            val stress = when (rating) {
                Rating.VOLTAGE -> (0 until size).maxOf { abs(v(0, it) - v(1, it)) }
                Rating.CURRENT -> currents[0]!!.maxOf { abs(it) }
                else -> average ?: valid.max()
            }
            val name = "p(${part.ref.trim().lowercase(Locale.ROOT)})"
            traces += Vector(name, Quantity.POWER, power, title = "P(${part.ref.trim()})")
            powers += PartPower(
                part.id, part.ref, name, average, valid.min(), valid.max(), rating, limitOf(part), stress,
                canGive = part.kind != PartKind.CAPACITOR && part.kind != PartKind.INDUCTOR,
            )
        }
        return plot.copy(vectors = plot.vectors + traces, power = powers)
    }

    /** Takes out the meters that only served [addTo]. */
    fun withoutMeters(plot: Plot): Plot = plot.copy(vectors = plot.vectors.filterNot { it.name.startsWith("vpj_") || it.name.startsWith("pj_") && !it.name.startsWith("pj_probe_") })

    /** What the parts that give power give together. A capacitor or an inductor only gives back what it took. */
    fun given(powers: List<PartPower>): Double = powers.filter { it.canGive && it.typical < 0 }.sumOf { -it.typical }

    /** Each part beyond its rating once, as it was in the worst of the runs. */
    fun worst(plots: List<Plot>): List<Pair<PartPower, Plot>> = plots.flatMap { plot -> plot.power.orEmpty().filter { it.beyond }.map { it to plot } }
        .groupBy { it.first.partId }.values.map { runs -> runs.maxBy { it.first.stress } }

    fun warnings(plots: List<Plot>): List<String> = worst(plots).map { (part, plot) ->
        val rating = part.rating!!
        val what = when {
            rating == Rating.VOLTAGE -> "gets up to"
            rating == Rating.CURRENT -> "carries up to"
            part.average != null -> "takes"
            plot.kind == PlotKind.DC -> "takes up to"
            else -> "takes"
        }
        val average = if (rating == Rating.POWER && part.average != null) " on average" else ""
        val run = plot.stepLabel?.let { " ($it)" }.orEmpty()
        "${part.ref} $what ${Si.format(part.stress, rating.unit, 3)}$average$run, and is rated for ${Si.format(part.limit!!, rating.unit, 3)}."
    }

    private val ZERO = DoubleArray(0)
}
