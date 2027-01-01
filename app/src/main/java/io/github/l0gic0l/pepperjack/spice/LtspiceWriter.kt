package io.github.l0gic0l.pepperjack.spice

import io.github.l0gic0l.pepperjack.data.LibraryModel
import io.github.l0gic0l.pepperjack.model.AnalysisType
import io.github.l0gic0l.pepperjack.model.Circuit
import io.github.l0gic0l.pepperjack.model.GridPoint
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.def
import io.github.l0gic0l.pepperjack.model.pinPositions
import io.github.l0gic0l.pepperjack.sim.Power
import java.nio.charset.Charset
import java.util.Locale

/**
 * Writes a schematic as an LTspice schematic (.asc).
 *
 * The sheet is drawn at twice LTspice's grid, so that LTspice's symbols, which are larger than Pepperjack's on their
 * own grid, fit inside the ones they stand for, with short wires from their pins to where Pepperjack's pins were. A
 * part that LTspice has no symbol for (a potentiometer, a regulator, a user's own symbol) becomes its SPICE line on
 * the sheet, tied to the wires by net labels, so the circuit stays whole.
 */
object LtspiceWriter {
    class Written(val bytes: ByteArray, val warnings: List<String>) {
        val text: String get() = LtspiceSchematic.decode(bytes)
    }

    /** LTspice units per grid step of Pepperjack. */
    private const val SCALE = 32
    /** LTspice's own grid. */
    private const val STEP = 16

    private val symbolNames = mapOf(
        PartKind.RESISTOR to "res", PartKind.CAPACITOR to "cap", PartKind.INDUCTOR to "ind",
        PartKind.VOLTAGE to "voltage", PartKind.CURRENT to "current",
        PartKind.DIODE to "diode", PartKind.SCHOTTKY to "schottky", PartKind.ZENER to "zener", PartKind.LED to "LED",
        PartKind.NPN to "npn", PartKind.PNP to "pnp", PartKind.NMOS to "nmos", PartKind.PMOS to "pmos",
        PartKind.NJFET to "njf", PartKind.PJFET to "pjf",
        PartKind.VCVS to "e", PartKind.VCCS to "g2", PartKind.CCCS to "f", PartKind.CCVS to "h", PartKind.SWITCH to "sw",
        PartKind.OPAMP to "Opamps\\\\opamp", PartKind.OPAMP5 to "Opamps\\\\opamp2", PartKind.COMPARATOR to "Opamps\\\\opamp2",
        // Meters and switches are what they are to the simulator: 0 V, a large resistance, a small or a huge one.
        PartKind.AMMETER to "voltage", PartKind.LCD_AMMETER to "voltage",
        PartKind.VOLTMETER to "res", PartKind.LCD_VOLTMETER to "res", PartKind.SPST to "res",
    )
    private val opAmps = setOf(PartKind.OPAMP, PartKind.OPAMP5, PartKind.COMPARATOR)
    private val mosfets = setOf(PartKind.NMOS, PartKind.PMOS)
    private val orientations = listOf("R0", "R90", "R180", "R270", "M0", "M90", "M180", "M270")
    private val automaticNet = Regex("""N\d{3,}""")
    private val sine = Regex("""(?i)\bsin(?=\s*\()""")
    /** XSPICE devices, which only ngspice has. */
    private val xspice = Regex("""(?im)^\s*A\w*\s""")

    private class Placement(val x: Int, val y: Int, val orientation: String, val stubs: List<List<Segment>>)

    fun write(circuit: Circuit, library: Map<String, LibraryModel> = emptyMap()): Written =
        // Probes stay behind: LTspice picks its traces while it runs.
        write(circuit.copy(schematic = circuit.schematic.copy(probes = emptyList())), library, emptySet())

    /** [asText] are parts that have a symbol in LTspice, but no room for it on this sheet. */
    private fun write(circuit: Circuit, library: Map<String, LibraryModel>, asText: Set<Long>): Written {
        val warnings = mutableListOf<String>()
        val labelled = withNetLabels(circuit, library, asText)
        val schematic = labelled.schematic
        val netlist = Netlister.netlist(Power.unmeasured(labelled), library)

        fun at(p: GridPoint) = GridPoint(p.x * SCALE, p.y * SCALE)
        val pins = schematic.parts.filter { it.kind != PartKind.PROBE && it.kind != PartKind.TEXT }
            .associate { part -> part.id to part.pinPositions().map(::at) }
        val wires = schematic.wires.map { Segment(at(it.start), at(it.end)) }.filter { it.a != it.b }

        val symbols = mutableListOf<String>()
        val texts = mutableListOf<String>()
        val stubs = mutableListOf<Segment>()
        var idealOpAmp = false
        for (part in schematic.parts) {
            val origin = at(GridPoint(part.x, part.y))
            if (part.kind == PartKind.TEXT) {
                texts += text(origin.x, origin.y, ";" + part.value)
                continue
            }
            val lines = netlist.elements[part.id] ?: continue
            if (part.id in asText || !isDrawn(part, lines)) {
                texts += text(origin.x, origin.y, "!" + lines.joinToString("\n") { spice(it) })
                continue
            }
            val words = lines.single().split(' ', limit = part.def.pins.size + (if (part.kind in mosfets && hasBulk(part, lines.single(), netlist)) 3 else 2))
            val value = spice(words.last())
            val current = part.kind == PartKind.BEHAVIORAL && value.startsWith("I", ignoreCase = true)
            val name = if (part.kind == PartKind.BEHAVIORAL) (if (current) "bi" else "bv") else symbolNames.getValue(part.kind)
            val own = pins.getValue(part.id)
            val otherPins = pins.filterKeys { it != part.id }.values.flatten()
            val placed = place(LtspiceSchematic.symbols.getValue(name.substringAfterLast('\\').lowercase(Locale.ROOT)), own, wires + stubs, otherPins)
                ?: return write(circuit, library, asText + part.id)
            stubs += placed.stubs.flatten()
            symbols += "SYMBOL $name ${placed.x} ${placed.y} ${placed.orientation}"
            // LTspice puts the X in front of a subcircuit's name itself.
            symbols += "SYMATTR InstName ${if (part.kind in opAmps) words[0].removePrefix("X") else words[0]}"
            if (part.kind == PartKind.OPAMP) idealOpAmp = true else symbols += "SYMATTR Value $value"
        }

        val ngspiceOnly = netlist.models.filter { xspice.containsMatchIn(it.text) }.map { it.name }
        if (ngspiceOnly.isNotEmpty()) warnings += "LTspice cannot run the models of ${ngspiceOnly.joinToString()}: they are made of ngspice's own devices."
        if (netlist.includes.isNotEmpty()) warnings += "Keep these library files with it: ${netlist.includes.joinToString()}."

        val directives = buildList {
            netlist.analysis?.let { add(if (labelled.analysis.type == AnalysisType.NOISE) it.removeSuffix(" 1") else it) }
            netlist.temperature?.let { add(it) }
            if (schematic.directives.isNotBlank()) add(spice(schematic.directives.trim()))
            if (idealOpAmp) add(".lib opamp.sub")
            netlist.includes.forEach { add(".include $it") }
            netlist.models.forEach { add(it.text.trim()) }
        }
        val all = pins.values.flatten() + wires.flatMap { listOf(it.a, it.b) }
        val left = all.minOfOrNull { it.x } ?: 0
        var y = (all.maxOfOrNull { it.y } ?: 0) + 4 * SCALE
        for (directive in directives) {
            texts += text(left, y, "!$directive")
            y += SCALE * (directive.lines().size + 1)
        }

        // LTspice joins wires where they end, so a wire is cut at every pin and wire end on it.
        val joints = (all + stubs.flatMap { listOf(it.a, it.b) }).distinct()
        val out = buildString {
            appendLine("Version 4")
            appendLine("SHEET 1 ${maxOf(880, (all.maxOfOrNull { it.x } ?: 0) - left)} ${maxOf(680, y)}")
            (wires + stubs).forEach { wire ->
                val cuts = (joints.filter { it in wire } + wire.a + wire.b).distinct().sortedWith(compareBy({ it.x }, { it.y }))
                cuts.zipWithNext { a, b -> appendLine("WIRE ${a.x} ${a.y} ${b.x} ${b.y}") }
            }
            schematic.parts.forEach { part ->
                val name = when (part.kind) {
                    PartKind.GROUND -> "0"
                    PartKind.LABEL -> Connectivity.netName(part.value)
                    else -> return@forEach
                }
                pins.getValue(part.id)[0].let { appendLine("FLAG ${it.x} ${it.y} $name") }
            }
            symbols.forEach { appendLine(it) }
            texts.forEach { appendLine(it) }
        }
        return Written(out.replace("\n", "\r\n").toByteArray(Charset.forName("windows-1252")), warnings)
    }

    /** Whether LTspice has a symbol for a part that became [lines]. */
    private fun isDrawn(part: Part, lines: List<String>): Boolean {
        if (lines.size != 1 || (part.kind !in symbolNames && part.kind != PartKind.BEHAVIORAL)) return false
        // A transistor or diode whose model is a subcircuit is an X element, which LTspice's symbol for it is not.
        return part.kind in opAmps || !lines[0].startsWith("X", ignoreCase = true)
    }

    /** LTspice's MOSFET symbols tie the bulk to the source by themselves. */
    private fun hasBulk(part: Part, line: String, netlist: NetlistResult): Boolean {
        val source = netlist.pinNets.getValue(part.id)[2]
        return line.split(' ').let { it.size > 5 && it[3] == source && it[4] == source }
    }

    /** Names the nets that a SPICE line on the sheet has to refer to, by a label at the pin. */
    private fun withNetLabels(circuit: Circuit, library: Map<String, LibraryModel>, asText: Set<Long>): Circuit {
        val netlist = Netlister.netlist(Power.unmeasured(circuit), library)
        val used = netlist.pinNets.values.flatten().mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
        val labels = LinkedHashMap<String, Part>()
        var id = circuit.schematic.nextId
        fun label(part: Part, pin: Int) {
            val net = netlist.pinNets[part.id]?.get(pin) ?: return
            if (!automaticNet.matches(net) || net in labels) return
            val base = Connectivity.netName("${part.ref}_${part.def.pins[pin].name}").replace('+', 'p').replace('-', 'n')
            var name = base
            var n = 2
            while (!used.add(name.lowercase(Locale.ROOT))) name = "${base}_${n++}"
            val at = part.pinPositions()[pin]
            labels[net] = Part(id++, PartKind.LABEL, name, at.x, at.y, value = name)
        }
        val noiseNet = netlist.analysis?.takeIf { circuit.analysis.type == AnalysisType.NOISE }
            ?.let { Regex("""(?i)v\(([^),]+)""").find(it)?.groupValues?.get(1) }
        for (part in circuit.schematic.parts) {
            val nets = netlist.pinNets[part.id] ?: continue
            val lines = netlist.elements[part.id]
            if (lines != null && (part.id in asText || !isDrawn(part, lines))) nets.indices.forEach { label(part, it) }
            nets.forEachIndexed { pin, net -> if (net.equals(noiseNet, ignoreCase = true)) label(part, pin) }
        }
        return circuit.copy(schematic = circuit.schematic.copy(parts = circuit.schematic.parts + labels.values))
    }

    /** Finds room for LTspice's [symbol], or null where there is none. */
    private fun place(symbol: LtspiceSchematic.Symbol, own: List<GridPoint>, wires: List<Segment>, otherPins: List<GridPoint>): Placement? {
        val turns = orientations.map { turn -> symbol.pins.map { (x, y) -> LtspiceSchematic.orient(x, y, turn).let { GridPoint(it.first, it.second) } } }
        val fit = PinFitter.fit(turns, orientations.map { if (it.startsWith("M")) 1 else 0 }, own, wires, otherPins, STEP) ?: return null
        return Placement(fit.x, fit.y, orientations[fit.turn], fit.stubs)
    }

    private fun text(x: Int, y: Int, content: String) = "TEXT $x $y Left 2 ${content.replace("\r", "").replace("\n", "\\n")}"

    private fun spice(text: String) = text.replace('µ', 'u').replace('μ', 'u').replace("Ω", "").replace(sine, "SINE")
}
