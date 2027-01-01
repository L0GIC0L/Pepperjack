package io.github.l0gic0l.pepperjack.model

import kotlinx.serialization.Serializable

@Serializable
enum class CircuitKind { SCHEMATIC, NETLIST }

/** A saved circuit: either a schematic (netlist generated) or a hand-written netlist. */
@Serializable
data class Circuit(
    val id: String,
    val name: String,
    val kind: CircuitKind,
    val schematic: Schematic = Schematic(),
    val netlist: String = "",
    val analysis: AnalysisConfig = AnalysisConfig(),
    /** Null means "use the default dialect from Settings". */
    val dialect: SpiceDialect? = null,
    val modifiedAt: Long = 0L,
    /** The measurements its results show: bits of [io.github.l0gic0l.pepperjack.sim.Measure] for waveforms. */
    val measures: Int = 0,
    /** The same for Bode plots, bits of [io.github.l0gic0l.pepperjack.sim.BodeMeasure]. */
    val bodeMeasures: Int = 0,
)

/** Integer coordinates on the schematic grid. */
@Serializable
data class GridPoint(val x: Int, val y: Int)

@Serializable
data class Schematic(
    val parts: List<Part> = emptyList(),
    val wires: List<Wire> = emptyList(),
    /** Extra SPICE lines, like LTspice's "SPICE directive" text on the sheet. */
    val directives: String = "",
    val probes: List<Probe> = emptyList(),
) {
    val nextId: Long
        get() = maxOf(parts.maxOfOrNull { it.id } ?: 0L, wires.maxOfOrNull { it.id } ?: 0L) + 1

    /**
     * Every probe: the measurement-probe parts (as voltage probes at their tips), then the
     * listed ones (current probes on parts, and voltage probes from older files).
     */
    val allProbes: List<Probe>
        get() = (parts.filter { it.kind == PartKind.PROBE }.map { Probe(ProbeType.VOLTAGE, it.x, it.y) } + probes).distinct()

    /**
     * The schematic with its listed voltage probes (from older files) turned into
     * measurement-probe parts, which can be selected, moved and deleted like any part.
     */
    fun withProbeParts(): Schematic {
        val voltage = probes.filter { it.type == ProbeType.VOLTAGE }
        if (voltage.isEmpty()) return this
        var id = nextId
        var number = parts.filter { it.kind == PartKind.PROBE }.mapNotNull { it.ref.removePrefix("PR").toIntOrNull() }.maxOrNull() ?: 0
        val added = voltage.map { Part(id++, PartKind.PROBE, "PR${++number}", it.x, it.y, value = ProbeValue.DEFAULT) }
        return copy(parts = parts + added, probes = probes - voltage.toSet())
    }

    /** The measurement-probe part a voltage probe stands for, if any. */
    fun probePart(probe: Probe): Part? =
        if (probe.type != ProbeType.VOLTAGE) null else parts.firstOrNull { it.kind == PartKind.PROBE && it.x == probe.x && it.y == probe.y }
}

@Serializable
data class Part(
    val id: Long,
    val kind: PartKind,
    val ref: String,
    val x: Int,
    val y: Int,
    /** Quarter turns clockwise, 0..3. */
    val rotation: Int = 0,
    val mirrored: Boolean = false,
    val value: String = "",
    /** The symbol of a [PartKind.CUSTOM] part (a library subcircuit). */
    val symbol: CustomSymbol? = null,
    /** What an ammeter or voltmeter reads while live simulating. */
    val meter: MeterMode = MeterMode.NOW,
    /** In percent, in place of the one for all parts of its kind; empty without one of its own. */
    val tolerance: String = "",
    /** What it can take: watts, volts for a capacitor, amperes for an inductor; empty when that is not known. */
    val rating: String = "",
) {
    val origin: GridPoint get() = GridPoint(x, y)
}

/** A meter's reading: the value now, or a measurement over the whole run, like a multimeter's modes. */
@Serializable
enum class MeterMode(val label: String, val suffix: String) {
    NOW("Now", ""),
    DC("DC", " dc"),
    AC("AC", " ac"),
    RMS("RMS", " rms"),
    PP("P-P", " p-p"),
}

@Serializable
data class Wire(val id: Long, val x1: Int, val y1: Int, val x2: Int, val y2: Int) {
    val start: GridPoint get() = GridPoint(x1, y1)
    val end: GridPoint get() = GridPoint(x2, y2)

    /** The grid point on this wire nearest [p]; a slanted wire offers only its ends. */
    fun nearestGridPoint(p: GridPoint): GridPoint = when {
        y1 == y2 -> GridPoint(p.x.coerceIn(minOf(x1, x2), maxOf(x1, x2)), y1)
        x1 == x2 -> GridPoint(x1, p.y.coerceIn(minOf(y1, y2), maxOf(y1, y2)))
        else -> {
            fun d(q: GridPoint) = (q.x - p.x).toLong() * (q.x - p.x) + (q.y - p.y).toLong() * (q.y - p.y)
            if (d(start) <= d(end)) start else end
        }
    }
}

@Serializable
enum class ProbeType { VOLTAGE, CURRENT }

/**
 * A trace the user asked to plot. Voltage probes are anchored to a grid point
 * (whatever net touches it); current probes are anchored to a part.
 */
@Serializable
data class Probe(
    val type: ProbeType,
    val x: Int = 0,
    val y: Int = 0,
    val partId: Long = 0L,
)

@Serializable
enum class AnalysisType(val label: String) {
    OP("DC operating point"),
    TRAN("Transient"),
    AC("AC sweep"),
    DC("DC sweep"),
    NOISE("Noise over frequency"),
}

/** Whether a circuit runs once, or many times with other values. */
@Serializable
enum class Repeat {
    ONCE,
    /** Once per value of one part. */
    SWEEP,
    /** With every part somewhere at random within its tolerance. */
    TOLERANCE,
    /** With every part at one end of its tolerance or the other. */
    LIMITS,
}

/** Stands for the temperature where a source or a part is swept; ngspice knows it by this name too. */
const val SWEEP_TEMPERATURE = "TEMP"

@Serializable
data class AnalysisConfig(
    val type: AnalysisType = AnalysisType.TRAN,
    val tranStop: String = "10m",
    val tranStep: String = "10u",
    val tranStart: String = "0",
    val tranMaxStep: String = "",
    val tranUic: Boolean = false,
    val acSweep: String = "dec",
    val acPoints: Int = 100,
    val acStart: String = "1",
    val acStop: String = "1Meg",
    val dcSource: String = "V1",
    val dcStart: String = "0",
    val dcStop: String = "5",
    val dcStep: String = "0.1",
    /** The net whose noise is measured; empty for the first voltage probe's that is not on the source. Noise sweeps as AC does. */
    val noiseOutput: String = "",
    val noiseSource: String = "V1",
    val repeat: Repeat = Repeat.ONCE,
    val sweepPart: String = "",
    val sweepFrom: String = "",
    val sweepTo: String = "",
    val sweepPoints: Int = 5,
    val sweepLog: Boolean = false,
    /** Tolerances in percent, by kind of part, for the parts without one of their own. */
    val toleranceR: String = "5",
    val toleranceC: String = "10",
    val toleranceL: String = "10",
    val toleranceSource: String = "0",
    val toleranceRuns: Int = 30,
    /** In °C; empty for the 27 °C that models are specified at. */
    val temperature: String = "",
    /** Whether to work out the power of every part, and not only of those with a rating. */
    val power: Boolean = false,
) {
    /** [probedNet] is the net [noiseOutput] stands for when it is empty. */
    fun toSpice(probedNet: String = "out"): String = when (type) {
        AnalysisType.OP -> ".op"
        AnalysisType.TRAN -> buildString {
            append(".tran ").append(tranStep).append(' ').append(tranStop)
            val start = tranStart.ifBlank { "0" }
            if (tranMaxStep.isNotBlank()) {
                append(' ').append(start).append(' ').append(tranMaxStep)
            } else if (start != "0") {
                append(' ').append(start)
            }
            if (tranUic) append(" uic")
        }
        AnalysisType.AC -> ".ac $acSweep $acPoints $acStart $acStop"
        AnalysisType.DC -> ".dc $dcSource $dcStart $dcStop $dcStep"
        // The last 1 asks for the noise of every part.
        AnalysisType.NOISE -> ".noise v(${noiseOutput.trim().ifEmpty { probedNet }}) $noiseSource $acSweep $acPoints $acStart $acStop 1"
    }
}

/**
 * Netlist dialects. ngspice translates these through its `ngbehavior` compatibility
 * modes; the trailing "a" applies the translation to the whole netlist, not only to
 * included model libraries.
 */
@Serializable
enum class SpiceDialect(val label: String, val description: String, val ngBehavior: String?) {
    NGSPICE(
        "ngspice / SPICE3 / XSPICE",
        "Native ngspice syntax. Best for SPICE3 and XSPICE netlists.",
        null,
    ),
    LTSPICE(
        "LTspice",
        "LTspice syntax and model libraries, including Rser/Cpar and LTspice B-source functions.",
        "lta",
    ),
    PSPICE(
        "PSpice / OrCAD",
        "PSpice syntax and vendor model libraries (VALUE, TABLE, IF expressions).",
        "psa",
    ),
    LTSPICE_PSPICE(
        "LTspice + PSpice models",
        "LTspice syntax that also accepts PSpice vendor models. The most forgiving choice.",
        "ltpsa",
    ),
    HSPICE(
        "HSPICE",
        "HSPICE syntax and foundry model cards.",
        "hsa",
    ),
    SPICE3(
        "Berkeley SPICE3",
        "Strict SPICE3f5 behaviour without ngspice extensions.",
        "s3",
    ),
    ;

    companion object {
        val Default = LTSPICE_PSPICE
    }
}
