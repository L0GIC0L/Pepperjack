package io.github.l0gic0l.pepperjack.sim

import kotlin.math.sqrt

/** What a noise analysis adds up to over its frequency range, in rms. */
class NoiseTotals(
    /** At the output, in V. */
    val output: Double,
    /** The same noise as if it came in at the source, in V or A. */
    val input: Double,
    val inputUnit: String,
    /** Each part's own noise at the output, the noisiest first. */
    val parts: List<Pair<String, Double>>,
)

/**
 * ngspice leaves two plots per noise analysis: densities over frequency, and totals. Each holds a vector for
 * every part and for every mechanism inside it, e.g. "onoise_q1" and "onoise_q1_ib".
 */
object Noise {
    const val OUTPUT = "onoise_spectrum"
    const val INPUT = "inoise_spectrum"
    private const val OUTPUT_TOTAL = "onoise_total"
    private const val INPUT_TOTAL = "inoise_total"

    /** Joins the plots of one run into a density plot per noise analysis, with one trace per part. */
    fun tidy(plots: List<Plot>): List<Plot> {
        val (noise, others) = plots.partition { it.kind == PlotKind.NOISE }
        if (noise.isEmpty()) return plots
        val totals = noise.filter { plot -> plot.vectors.any { it.isNamed(OUTPUT_TOTAL) } || plot.scale?.isNamed(OUTPUT_TOTAL) == true }
        val spectra = noise.filter { plot -> plot.vectors.any { it.isNamed(OUTPUT) } }
        return others + spectra.mapIndexed { i, plot -> spectrum(plot).copy(noise = totals.getOrNull(i)?.let(::totals)) }
    }

    private fun Vector.isNamed(other: String) = name.equals(other, ignoreCase = true)

    private fun spectrum(plot: Plot): Plot {
        val named = plot.vectors.associateBy { it.name.lowercase() }
        fun main(name: String, title: String) = named[name]?.let { Vector(name, it.quantity, it.real, title = title) }
        val parts = parts(named.keys, "onoise_", OUTPUT).map { (part, names) ->
            val all = names.map { named.getValue(it) }
            val sum = DoubleArray(all.first().size) { i -> sqrt(all.sumOf { it.real[i] * it.real[i] }) }
            Vector("onoise_" + part.lowercase(), all.first().quantity, sum, title = part)
        }
        return plot.copy(vectors = listOfNotNull(main(OUTPUT, "Output noise"), main(INPUT, "Input noise")) + parts)
    }

    private fun totals(plot: Plot): NoiseTotals? {
        val named = (plot.vectors + listOfNotNull(plot.scale)).associateBy { it.name.lowercase() }
        fun value(name: String) = named[name]?.real?.firstOrNull()
        val output = value(OUTPUT_TOTAL) ?: return null
        val parts = parts(named.keys, "${OUTPUT_TOTAL}_", OUTPUT_TOTAL)
            .map { (part, names) -> part to sqrt(names.sumOf { n -> value(n)!!.let { it * it } }) }
        return NoiseTotals(
            output = output,
            input = value(INPUT_TOTAL) ?: Double.NaN,
            inputUnit = named[INPUT_TOTAL]?.quantity?.unit ?: "V",
            parts = parts.filter { it.second > 0 }.sortedByDescending { it.second },
        )
    }

    /**
     * The vectors that hold a whole device, by the part on the sheet they belong to: a device inside a
     * subcircuit ("onoise_r.xu1.r5") counts for the subcircuit's part. A mechanism has the name of its device
     * and more, and no such vectors of its own.
     */
    private fun parts(names: Set<String>, prefix: String, total: String): Map<String, List<String>> {
        val own = names.filter { it.startsWith(prefix) && it != total }
        val parents = own.filterTo(HashSet()) { name -> own.any { it.startsWith(name + "_") } }
        val devices = own.filter { name ->
            name in parents || generateSequence(name) { it.substringBeforeLast('_', "").ifEmpty { null } }.drop(1).none { it in parents }
        }
        return devices.groupBy { name ->
            val device = name.removePrefix(prefix)
            (if ('.' in device) device.split('.')[1] else device).uppercase()
        }
    }
}
