package io.github.l0gic0l.pepperjack.spice

import io.github.l0gic0l.pepperjack.data.Examples
import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.Circuit
import io.github.l0gic0l.pepperjack.model.CircuitKind
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.PartLibrary
import io.github.l0gic0l.pepperjack.model.Schematic
import io.github.l0gic0l.pepperjack.model.SpiceDialect
import io.github.l0gic0l.pepperjack.model.Wire
import io.github.l0gic0l.pepperjack.model.pinPositions
import io.github.l0gic0l.pepperjack.sim.Power
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class LtspiceWriterTest {
    private val drawn = setOf(
        PartKind.RESISTOR, PartKind.CAPACITOR, PartKind.INDUCTOR, PartKind.VOLTAGE, PartKind.CURRENT, PartKind.DIODE,
        PartKind.NPN, PartKind.PNP, PartKind.NMOS, PartKind.PMOS, PartKind.OPAMP, PartKind.OPAMP5, PartKind.VCVS, PartKind.VCCS,
        PartKind.SWITCH, PartKind.BEHAVIORAL,
    )
    private val separators = Regex("""[\s(),]+""")

    /** The element lines of a netlist by name, without the models. */
    private fun elements(text: String): Map<String, List<String>> {
        var depth = 0
        val out = LinkedHashMap<String, List<String>>()
        text.lines().map { it.trim() }.forEach { line ->
            when {
                line.startsWith(".subckt", ignoreCase = true) -> depth++
                line.startsWith(".ends", ignoreCase = true) -> depth--
                depth > 0 || line.isEmpty() || line[0] in ".*+" -> Unit
                else -> line.lowercase(Locale.ROOT).replace("sine(", "sin(").replace('µ', 'u').split(separators).filter { it.isNotEmpty() }.let {
                    assertTrue("two of ${it[0]}", out.put(it[0], it.drop(1)) == null)
                }
            }
        }
        return out
    }

    private fun back(circuit: Circuit): Circuit {
        val written = LtspiceWriter.write(circuit)
        val read = LtspiceSchematic.parse(written.text)
        assertTrue("${circuit.name}: ${read.warnings}", read.warnings.isEmpty())
        return circuit.copy(schematic = read.schematic, analysis = AnalysisConfig(), dialect = SpiceDialect.LTSPICE)
    }

    /** What comes back joins the same parts in the same way; only the names of nets may differ. */
    private fun assertSame(title: String, before: Circuit, after: Circuit) {
        val a = elements(Netlister.netlist(Power.unmeasured(before.copy(schematic = before.schematic.copy(probes = emptyList())))).text)
        val b = elements(Netlister.netlist(after).text)
        assertEquals(title, a.keys, b.keys)
        val nets = Netlister.netlist(before).pinNets.values.flatten().map { it.lowercase(Locale.ROOT) }.toSet()
        val there = HashMap<String, String>()
        val back = HashMap<String, String>()
        a.forEach { (name, tokens) ->
            val others = b.getValue(name)
            assertEquals("$title: $name $tokens $others", tokens.size, others.size)
            tokens.zip(others).forEach { (x, y) ->
                if (x in nets) {
                    assertEquals("$title: $name, net $x", there.getOrPut(x) { y }, y)
                    assertEquals("$title: $name, net $x", back.getOrPut(y) { x }, x)
                    if (x == "0") assertEquals("$title: $name", "0", y)
                } else {
                    assertEquals("$title: $name", x, y)
                }
            }
        }
    }

    /** With PEPPERJACK_EXPORT_DIR set, what comes back is also written there for scripts/check-netlists.sh. */
    @Test
    fun everyExampleComesBackTheSame() {
        val dir = System.getenv("PEPPERJACK_EXPORT_DIR")?.let { File(it, "asc").apply { mkdirs() } }
        Examples.all.map { it.title to it.build() }.filter { it.second.kind == CircuitKind.SCHEMATIC }.forEach { (title, circuit) ->
            val after = back(circuit)
            assertSame(title, circuit, after)
            if (dir != null) {
                val slug = title.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-')
                File(dir, "$slug.asc").writeBytes(LtspiceWriter.write(circuit).bytes)
                Preprocessor.prepare(Netlister.netlist(after).text, SpiceDialect.LTSPICE).runs.forEachIndexed { i, run ->
                    File(dir, "$slug-$i.${SpiceDialect.LTSPICE.ngBehavior}.cir").writeText(run.netlist)
                }
            }
        }
    }

    /** Every part, turned every way, with a wire from each pin to a label of its own. */
    @Test
    fun everyPartTurnedEveryWayKeepsItsPins() {
        for (kind in PartKind.entries) {
            if (kind in setOf(PartKind.GROUND, PartKind.LABEL, PartKind.PROBE, PartKind.TEXT, PartKind.CUSTOM)) continue
            for (turn in 0..7) {
                val def = PartLibrary[kind]
                val part = Part(1, kind, def.refPrefix + "1", 0, 0, turn % 4, turn >= 4, value = def.defaultValue)
                var id = 2L
                val labels = def.pins.indices.map { i ->
                    val pin = part.pinPositions()[i]
                    Part(id++, PartKind.LABEL, "p$i", pin.x, pin.y, value = "p$i")
                }
                val circuit = Circuit("t", "$kind $turn", CircuitKind.SCHEMATIC, Schematic(listOf(part) + labels))
                assertSame("$kind $turn", circuit, back(circuit))
                if (kind in drawn) assertTrue("$kind $turn", "SYMBOL" in LtspiceWriter.write(circuit).text)
            }
        }
    }

    @Test
    fun writesWhatLtspiceReads() {
        val circuit = Circuit(
            "t", "RC", CircuitKind.SCHEMATIC,
            Schematic(
                parts = listOf(
                    Part(1, PartKind.VOLTAGE, "V1", 0, 0, value = "SIN(0 1 1k)"),
                    Part(2, PartKind.RESISTOR, "R1", 4, 0, rotation = 3, value = "1k"),
                    Part(3, PartKind.CAPACITOR, "C1", 8, 0, value = "4.7µ"),
                    Part(4, PartKind.GROUND, "GND", 0, 4),
                    Part(5, PartKind.GROUND, "GND", 8, 4),
                    Part(6, PartKind.TEXT, "T1", 0, -8, value = "First\nsecond"),
                    Part(7, PartKind.LABEL, "out", 8, 0, value = "out"),
                ),
                wires = listOf(Wire(8, 0, 0, 4, 0)),
            ),
        )
        val lines = LtspiceWriter.write(circuit).text.trim().lines()
        assertEquals("Version 4", lines[0])
        assertTrue(lines.toString(), "WIRE 0 0 128 0" in lines)
        assertTrue("FLAG 0 128 0" in lines && "FLAG 256 0 out" in lines)
        assertTrue("SYMATTR Value SINE(0 1 1k)" in lines && "SYMATTR Value 4.7u" in lines)
        assertTrue(lines.any { it.endsWith("""Left 2 ;First\nsecond""") })
        assertTrue(lines.any { it.contains("Left 2 !.") })
        assertSame("RC", circuit, back(circuit))
    }

    @Test
    fun saysWhatLtspiceCannotRun() {
        val dff = Part(1, PartKind.DFF, "U1", 0, 0, value = "5")
        val written = LtspiceWriter.write(Circuit("t", "t", CircuitKind.SCHEMATIC, Schematic(listOf(dff))))
        assertTrue("${written.warnings}", written.warnings.single().startsWith("LTspice cannot run the models of"))
    }
}
