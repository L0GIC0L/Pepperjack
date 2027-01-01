package io.github.l0gic0l.pepperjack

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.l0gic0l.pepperjack.data.Examples
import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.AnalysisType
import io.github.l0gic0l.pepperjack.model.CircuitKind
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.Repeat
import io.github.l0gic0l.pepperjack.model.SpiceDialect
import io.github.l0gic0l.pepperjack.sim.EngineStatus
import io.github.l0gic0l.pepperjack.sim.LiveView
import io.github.l0gic0l.pepperjack.sim.Power
import io.github.l0gic0l.pepperjack.spice.ModelZoo
import io.github.l0gic0l.pepperjack.spice.Netlister
import io.github.l0gic0l.pepperjack.spice.Variations
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit
import org.junit.rules.Timeout
import org.junit.Rule
import org.junit.runner.RunWith

/** Runs the bundled ngspice on a real Android runtime: start-up, then every example. */
@RunWith(AndroidJUnit4::class)
class EngineInstrumentedTest {
    // Each run has its own limit; this one catches anything else that sticks, and names it.
    @get:Rule
    val timeout: Timeout = Timeout.builder().withTimeout(20, TimeUnit.MINUTES).withLookingForStuckThread(true).build()

    private val container =
        (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PepperjackApplication).container

    @Test
    fun engineStartsAndSimulatesEveryExample(): Unit = runBlocking {
        val status = container.engine.status()
        Log.i(TAG, "Engine status: $status")
        assertTrue("$status", status is EngineStatus.Ready)

        for (example in Examples.all) {
            val circuit = example.build()
            val dialect = circuit.dialect ?: SpiceDialect.Default
            // A run that stalls fails the test with its name, instead of hanging the job.
            val result = withTimeoutOrNull(RUN_TIMEOUT_MS) {
                if (circuit.kind == CircuitKind.SCHEMATIC) {
                    val netlist = Netlister.netlist(circuit)
                    container.engine.run(netlist.text, dialect, netlist.probeVectors, netlist.warnings)
                } else {
                    container.engine.run(circuit.netlist, dialect)
                }
            }
            assertNotNull("${example.title} took over ${RUN_TIMEOUT_MS / 1000} s", result)
            result!!
            Log.i(TAG, "${example.title}: ${result.plots.size} plots, error=${result.error}, ${result.elapsedMs} ms")
            result.log.filter { it.isError }.forEach { Log.w(TAG, "  ${it.text}") }
            assertTrue("${example.title}: ${result.error}", result.succeeded)
            result.probes.forEach { probe ->
                assertTrue(
                    "${example.title} probe ${probe.vector}",
                    result.plots.any { plot -> plot.vectors.any { it.name == probe.vector } },
                )
            }
        }
    }

    /** The figures are desktop ngspice 47's. */
    @Test
    fun noiseIsSharedOutOverTheParts(): Unit = runBlocking {
        val netlist = Netlister.netlist(Examples.all.first { it.title == "Amplifier noise" }.build())
        val plot = container.engine.run(netlist.text, SpiceDialect.Default, netlist.probeVectors, netlist.warnings).plots.single()
        val noise = plot.noise!!
        assertTrue("${noise.output}", noise.output in 4.9e-6..5.05e-6)
        assertTrue("${noise.input}", noise.input in 1.57e-6..1.63e-6)
        assertTrue("${noise.parts}", noise.parts.map { it.first }.take(3) == listOf("R4", "R3", "Q1"))
        assertTrue("${plot.vectors.map { it.label }}", plot.vectors.map { it.label }.containsAll(listOf("Output noise", "Input noise", "R4")))
    }

    /** The figures are desktop ngspice 47's. */
    @Test
    fun powerGoesToTheLoadAndTheTransistor(): Unit = runBlocking {
        val circuit = Examples.all.first { it.title == "Where the power goes" }.build()
        val netlist = Netlister.netlist(circuit)
        val result = container.engine.run(listOf(null to netlist.text), SpiceDialect.Default, finish = { Power.withoutMeters(Power.addTo(it, circuit.schematic, netlist)) })
        val powers = result.plots.single().power!!.associate { it.ref to it.typical }
        for ((ref, watts) in mapOf("V1" to -6.603, "RL" to 2.899, "Q1" to 3.526, "R1" to 0.105)) {
            assertTrue("$powers", kotlin.math.abs(powers.getValue(ref) - watts) < 0.01)
        }
        assertTrue("${result.warnings}", result.warnings.single().startsWith("Q1 takes 3.53 W"))
    }

    /**
     * 9 V over 10 k and 4.7 k, with both 10 % off, worked out by hand. The 10 MOhm of the
     * voltmeter hangs over the lower one: 4.23 k is 4.2282 k and gives 2.4989 V over 11 k,
     * 5.17 k is 5.1673 k and gives 3.2826 V over 9 k.
     */
    @Test
    fun limitsOfADividerAreItsWorstCases(): Unit = runBlocking {
        val circuit = Examples.all.first { it.title == "Voltage divider" }.build()
            .copy(analysis = AnalysisConfig(type = AnalysisType.OP, repeat = Repeat.LIMITS, toleranceR = "10"))
        val netlists = Variations.of(circuit).variants.map { it.label to Netlister.netlist(it.circuit) }
        val result = container.engine.run(netlists.map { (label, n) -> label to n.text }, SpiceDialect.Default, netlists[0].second.probeVectors, spread = true)
        assertTrue("${result.error}", result.succeeded && result.spread && result.plots.size == 5)
        assertTrue("${result.plots[0].stepLabel}", result.plots[0].stepLabel == Variations.NOMINAL)
        val out = result.plots[0].vectors.first { it.real[0] in 2.87..2.88 }.name
        val volts = result.plots.map { plot -> plot.vectors.first { it.name == out }.real[0] }
        assertTrue("$volts", volts.min() in 2.4988..2.4990 && volts.max() in 3.2825..3.2827)
    }

    /** Live netlists of every schematic example simulate and map onto their wires. */
    @Test
    fun liveViewForEverySchematicExample(): Unit = runBlocking {
        assertTrue(container.engine.status() is EngineStatus.Ready)
        for (example in Examples.all) {
            val circuit = example.build()
            if (circuit.kind != CircuitKind.SCHEMATIC) continue
            val netlist = Netlister.netlist(circuit, live = true)
            val result = withTimeoutOrNull(RUN_TIMEOUT_MS) {
                container.engine.run(netlist.text, circuit.dialect ?: SpiceDialect.Default, netlist.probeVectors, netlist.warnings)
            }
            assertNotNull("${example.title} (live) took over ${RUN_TIMEOUT_MS / 1000} s", result)
            result!!
            assertTrue("${example.title}: ${result.error}", result.succeeded)
            val view = LiveView.build(circuit.schematic, netlist, result)
            Log.i(
                TAG,
                "${example.title} live: ${view?.segments?.size} segments, ${view?.samples} samples, max ${view?.maxCurrent} A, " +
                    "native heap ${android.os.Debug.getNativeHeapAllocatedSize() shr 20} MB, Java heap " +
                    "${(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) shr 20} MB",
            )
            assertTrue(example.title, view != null && view.segments.isNotEmpty())
            // Live views show the DC operating point (or a transient); AC-only examples carry no DC current.
            if (example.title in drivenExamples) assertTrue("${example.title} has current", view!!.maxCurrent > 1e-4)
        }
    }

    /** Every built-in model on the device's ngspice, including the XSPICE logic and 555 models. */
    @Test
    fun everyBuiltInModelSimulates(): Unit = runBlocking {
        assertTrue(container.engine.status() is EngineStatus.Ready)
        for (circuit in ModelZoo.benches()) {
            for (live in listOf(false, true)) {
                val netlist = Netlister.netlist(circuit, live = live)
                val result = container.engine.run(netlist.text, SpiceDialect.Default, netlist.probeVectors, netlist.warnings)
                result.log.filter { it.isError }.forEach { Log.w(TAG, "  ${circuit.name}: ${it.text}") }
                assertTrue("${circuit.name} (live=$live): ${result.error}", result.succeeded)
            }
        }
        Log.i(TAG, "Simulated ${ModelZoo.benches().size} model benches, plain and live")
    }

    /**
     * The 15 V system supply reads its test-point table, at no load and with one 6 A load
     * switched in: the last two mains cycles' average, within 0.1 V of the table's range.
     */
    @Test
    fun systemPowerSupplyMatchesItsTestPoints(): Unit = runBlocking {
        assertTrue(container.engine.status() is EngineStatus.Ready)
        val circuit = Examples.all.first { it.title == "15 V system power supply" }.build()
        val noLoad = mapOf(
            "a" to 32.0..33.0, "b" to 28.0..30.0, "c" to 16.3..16.7, "d" to 15.7..16.0, "e" to 15.4..15.5,
            "f" to 15.0..15.0, "i" to 15.0..15.0, "j" to 15.0..15.0, "out" to 15.0..15.0,
        )
        val sixAmps = mapOf(
            "a" to 29.0..30.0, "b" to 25.0..27.0, "c" to 17.7..18.2, "d" to 17.1..17.5, "e" to 16.6..16.9,
            "f" to 16.0..16.2, "i" to 16.0..16.2, "j" to 15.3..15.4, "out" to 15.0..15.0,
        )
        for ((load, table) in listOf("open" to noLoad, "closed" to sixAmps)) {
            val parts = circuit.schematic.parts.map { if (it.ref == "LOAD1") it.copy(value = load) else it }
            val netlist = Netlister.netlist(circuit.copy(schematic = circuit.schematic.copy(parts = parts)))
            val result = container.engine.run(netlist.text, SpiceDialect.Default, netlist.probeVectors, netlist.warnings)
            assertTrue(result.error, result.succeeded)
            val plot = result.plots.first { it.scale?.name.equals("time", true) }
            val time = plot.scale!!.real
            val from = time.last() - 2 / 60.0
            for ((node, range) in table) {
                val v = plot.vectors.first { it.name.equals(node, true) || it.name.equals("v($node)", true) }.real
                // Time-weighted, since the steps aren't even.
                var area = 0.0
                for (k in 1 until time.size) if (time[k] > from) area += (v[k] + v[k - 1]) / 2 * (time[k] - time[k - 1])
                val average = area / (time.last() - from)
                Log.i(TAG, "System supply LOAD1 $load: $node = $average V")
                assertTrue("LOAD1 $load: $node = $average V, expected $range", average in range.start - 0.1..range.endInclusive + 0.1)
            }
        }
    }

    /**
     * The 15 V system supply against its electronic load, swept 0–16 A–0 in constant current: it holds
     * 15 V to the knee, collapses past it to near 0 V, stays there while the load asks for more
     * than the 3 A foldback floor, and recovers once it asks for less. In the same live run with
     * R15 turned down and both resistive loads on, K1 is in before the loads and out after.
     */
    @Test
    fun systemPowerSupplyLocksUpUnderAConstantCurrentLoad(): Unit = runBlocking {
        assertTrue(container.engine.status() is EngineStatus.Ready)
        val circuit = Examples.all.first { it.title == "15 V system power supply" }.build()
        fun with(vararg values: Pair<String, String>) = circuit.copy(
            schematic = circuit.schematic.copy(parts = circuit.schematic.parts.map { p -> values.toMap()[p.ref]?.let { p.copy(value = it) } ?: p }),
        )
        val swept = with("EL1" to "CC 16 on=30m sweep")
        val netlist = Netlister.netlist(swept)
        val result = container.engine.run(netlist.text, SpiceDialect.Default, netlist.probeVectors, netlist.warnings)
        assertTrue(result.error, result.succeeded)
        val plot = result.plots.first { it.scale?.name.equals("time", true) }
        val time = plot.scale!!.real
        val out = plot.vectors.first { it.name.equals("out", true) || it.name.equals("v(out)", true) }.real
        fun at(ms: Double) = out[time.indexOfFirst { it >= ms / 1000 }.coerceAtLeast(0)]
        Log.i(TAG, "System supply under EL1: ${listOf(55.0, 70.0, 85.0, 99.5).map { "$it ms ${at(it)} V" }}")
        assertTrue("regulating at 11 A: ${at(55.0)}", at(55.0) > 14.9)
        assertTrue("collapsed past the knee: ${at(70.0)}", at(70.0) < 1.0)
        assertTrue("still locked at 5 A: ${at(85.0)}", at(85.0) < 1.0)
        assertTrue("recovered below 3 A: ${at(99.5)}", at(99.5) > 14.5)

        val overloaded = with("LOAD1" to "closed", "LOAD2" to "closed", "R15" to "100 18%", "R36" to "200 11%")
        val live = Netlister.netlist(overloaded, live = true)
        val liveResult = container.engine.run(live.text, SpiceDialect.Default, live.probeVectors, live.warnings)
        assertTrue(liveResult.error, liveResult.succeeded)
        val view = LiveView.build(overloaded.schematic, live, liveResult)!!
        val k1 = overloaded.schematic.parts.first { it.ref == "K1" }.id
        val before = view.position(0.025)
        val after = view.position(0.099)
        assertTrue("K1 in at 25 ms", k1 in view.energizedAt(before))
        assertTrue("K1 out at the end", k1 !in view.energizedAt(after))
    }

    /**
     * The latching examples hold and let go: the SCR's lamp is out before the gate pulse, held on
     * after it, out after RESET, and the relay is in between START and STOP and out after.
     */
    @Test
    fun latchingExamplesHoldAndRelease(): Unit = runBlocking {
        assertTrue(container.engine.status() is EngineStatus.Ready)
        suspend fun run(title: String): Pair<DoubleArray, (String) -> DoubleArray> {
            val circuit = Examples.all.first { it.title == title }.build()
            val netlist = Netlister.netlist(circuit)
            val result = container.engine.run(netlist.text, SpiceDialect.Default, netlist.probeVectors, netlist.warnings)
            assertTrue("$title: ${result.error}", result.succeeded)
            val plot = result.plots.first { it.scale?.name.equals("time", true) }
            return plot.scale!!.real to { name -> plot.vectors.first { it.name.equals(name, true) }.real }
        }
        fun DoubleArray.at(time: DoubleArray, ms: Double) = this[time.indexOfFirst { it >= ms / 1000 }]

        val scr = Examples.all.first { it.title == "SCR latch with reset" }.build()
        val lampVector = Netlister.netlist(scr).probeVectors.first { it.label == "I(D1)" }.vector
        val (t1, scrVectors) = run("SCR latch with reset")
        val lamp = scrVectors(lampVector)
        Log.i(TAG, "SCR lamp: ${listOf(5.0, 20.0, 30.0, 50.0).map { "$it ms ${lamp.at(t1, it)} A" }}")
        assertTrue("out before the pulse", lamp.at(t1, 5.0) < 1e-3)
        assertTrue("held on after it", lamp.at(t1, 20.0) > 10e-3)
        assertTrue("out after RESET", lamp.at(t1, 30.0) < 1e-3)
        assertTrue("on again after the next pulse", lamp.at(t1, 50.0) > 10e-3)

        val (t2, relayVectors) = run("Relay start/stop (seal-in)")
        val coil = relayVectors("coil")
        Log.i(TAG, "Relay coil: ${listOf(10.0, 45.0, 90.0).map { "$it ms ${coil.at(t2, it)} V" }}")
        assertTrue("out before START", coil.at(t2, 10.0) < 1.0)
        assertTrue("sealed in after START", coil.at(t2, 45.0) > 11.0)
        assertTrue("out after STOP", coil.at(t2, 90.0) < 1.0)
    }

    /**
     * The four-channel summer: K adds TP11 to OUT one for one, all the way to full scale near
     * U11's swing limit, and the D bias adds TP12 to channel D one for one, before its gain of 0.5.
     */
    @Test
    fun summerBiasesAddOneForOne(): Unit = runBlocking {
        assertTrue(container.engine.status() is EngineStatus.Ready)
        val circuit = Examples.all.first { it.title == "Four-channel summer with bias" }.build()
        suspend fun out(vararg values: Pair<String, String>): Double {
            val set = circuit.copy(
                schematic = circuit.schematic.copy(parts = circuit.schematic.parts.map { p -> values.toMap()[p.ref]?.let { p.copy(value = it) } ?: p }),
            )
            val netlist = Netlister.netlist(set)
            val result = container.engine.run(netlist.text, SpiceDialect.Default, netlist.probeVectors, netlist.warnings)
            assertTrue(result.error, result.succeeded)
            return result.plots.flatMap { it.vectors }.first { it.name.equals("out", true) || it.name.equals("v(out)", true) }.real.last()
        }
        // A = 5 V at gain 1, B = 3 V at gain 0.5, both biases at mid-scale (0 V): 6.5 V.
        val cases = listOf(
            arrayOf<Pair<String, String>>() to 6.5,
            arrayOf("K_BIAS" to "10k 0%") to 0.25,
            arrayOf("K_BIAS" to "10k 100%") to 12.75,
            arrayOf("D_BIAS" to "10k 0%") to 3.375,
            arrayOf("D_BIAS" to "10k 100%") to 9.625,
        )
        for ((values, expected) in cases) {
            val v = out(*values)
            Log.i(TAG, "Summer ${values.toList()}: OUT = $v V")
            assertTrue("${values.toList()}: OUT = $v V, expected $expected V", kotlin.math.abs(v - expected) < 0.02)
        }
    }

    /** The online library end to end: download TI's LM358 model from GitHub, then simulate it in a schematic. */
    @Test
    fun anOnlineModelDownloadsAndSimulates(): Unit = runBlocking {
        assertTrue(container.engine.status() is EngineStatus.Ready)
        val index = container.onlineModels.index()
        val model = index.models.first { it.name == "LM358" && it.file.path.endsWith("Texas Instruments/lm358.mod") }
        val name = container.onlineModels.add(index, model.file)
        val stored = container.library.files.value.first { it.name == name }
        assertTrue(stored.source, index.isCopy(stored.source, model.file))
        assertTrue(stored.models.any { it.name == "LM358" && it.pins.size == 5 })

        // A non-inverting amplifier with a gain of 2 on ±12 V supplies.
        val circuit = ModelZoo.Bench("online-lm358").run {
            part(PartKind.VOLTAGE, "V1", "vp", "0", value = "DC 12")
            part(PartKind.VOLTAGE, "V2", "0", "vn", value = "DC 12")
            part(PartKind.VOLTAGE, "V3", "in", "0", value = "SIN(0 2 1k)")
            part(PartKind.RESISTOR, "R1", "out", "fb", value = "10k")
            part(PartKind.RESISTOR, "R2", "fb", "0", value = "10k")
            part(PartKind.OPAMP5, "U1", "in", "fb", "vp", "vn", "out", value = "LM358")
            circuit(ModelZoo.tran)
        }
        val netlist = Netlister.netlist(circuit, container.library.index())
        assertTrue(netlist.text, netlist.text.contains(".include $name"))
        val result = container.engine.run(netlist.text, SpiceDialect.Default, netlist.probeVectors, netlist.warnings)
        result.log.filter { it.isError }.forEach { Log.w(TAG, "  online LM358: ${it.text}") }
        assertTrue(result.error, result.succeeded)
        val out = result.plots.flatMap { it.vectors }.first { it.name.equals("v(out)", true) || it.name.equals("out", true) }
        val peak = out.real.maxOf { it }
        Log.i(TAG, "Online LM358: peak output $peak V")
        assertTrue("peak $peak", peak in 3.6..4.4)
    }

    private companion object {
        const val TAG = "PepperjackTest"
        const val RUN_TIMEOUT_MS = 5 * 60_000L
        val drivenExamples = setOf(
            "Light switch (try live mode)", "Potentiometer dimmer (live)", "555 LED blinker", "7805 regulator",
            "Half adder (logic gates)", "Voltage divider", "Kirchhoff's current law", "Wheatstone bridge",
            "Zener regulator", "Current mirror", "LM317 adjustable supply", "4–20 mA current loop",
            "Triple bench power supply", "15 V system power supply", "SCR latch with reset", "UJT relaxation oscillator",
            "LM317 on an electronic load", "Relay start/stop (seal-in)", "Four-channel summer with bias",
        )
    }
}
