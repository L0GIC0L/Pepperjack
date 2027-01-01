package io.github.l0gic0l.pepperjack.ui.results

import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.l0gic0l.pepperjack.data.ThemeMode
import io.github.l0gic0l.pepperjack.data.UiPrefs
import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.AnalysisType
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.Repeat
import io.github.l0gic0l.pepperjack.model.SWEEP_TEMPERATURE
import io.github.l0gic0l.pepperjack.model.SpiceDialect
import io.github.l0gic0l.pepperjack.sim.Noise
import io.github.l0gic0l.pepperjack.sim.NoiseTotals
import io.github.l0gic0l.pepperjack.sim.Plot
import io.github.l0gic0l.pepperjack.sim.PartPower
import io.github.l0gic0l.pepperjack.sim.PlotKind
import io.github.l0gic0l.pepperjack.sim.Power
import io.github.l0gic0l.pepperjack.sim.Quantity
import io.github.l0gic0l.pepperjack.sim.Rating
import io.github.l0gic0l.pepperjack.sim.SimulationResult
import io.github.l0gic0l.pepperjack.sim.Vector
import io.github.l0gic0l.pepperjack.ui.editor.AnalysisSheet
import io.github.l0gic0l.pepperjack.ui.editor.PartEditorSheet
import io.github.l0gic0l.pepperjack.ui.theme.PepperjackTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h797dp-xhdpi")
class ResultsPaneTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var exported: List<Plot> = emptyList()

    private fun show(plot: Plot, vararg traces: String) = show(listOf(plot), false, *traces)

    private var result by mutableStateOf<SimulationResult?>(null)
    private var kept by mutableStateOf<SimulationResult?>(null)

    private var toggled = ""

    private var measures by mutableStateOf(emptyMap<PlotKind, Int>())

    private fun show(plots: List<Plot>, spread: Boolean, vararg traces: String) {
        result = SimulationResult(plots, emptyList(), Power.warnings(plots), null, spread = spread)
        compose.setContent {
            PepperjackTheme(UiPrefs(theme = ThemeMode.LIGHT, dynamicColor = false)) {
                Surface {
                    ResultsPane(
                        result, kept, { kept = if (it) result else null }, false, null,
                        mapOf(plots.first().kind to traces.toSet()), { _, name -> toggled = name }, { measures[it] ?: 0 }, { kind, mask -> measures = measures + (kind to mask) }, {}, { exported = it },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun picture(name: String) = captureScreenRoboImage("src/test/screenshots/$name.png")

    @Test
    fun aTransientTurnsIntoItsSpectrum() {
        val t = DoubleArray(10_001) { it * 1e-6 }
        fun wave(second: Double) = DoubleArray(t.size) { sin(2 * PI * 1000 * t[it]) + second * sin(4 * PI * 1000 * t[it]) }
        show(
            Plot(
                "tran1", "Amplifier", PlotKind.TRAN, Vector("time", Quantity.TIME, t),
                listOf(Vector("in", Quantity.VOLTAGE, wave(0.0)), Vector("out", Quantity.VOLTAGE, wave(0.05))),
            ),
            "in", "out",
        )
        compose.onNodeWithContentDescription("X axis").performClick()
        compose.onNodeWithText("Frequency (spectrum)").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("THD").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(compose.onAllNodesWithText("5.00 %").fetchSemanticsNodes().isNotEmpty())
        picture("results-spectrum")
        compose.onNodeWithContentDescription("Export CSV").performClick()
        assertEquals(listOf("V(in)", "V(out)"), exported.map { it.name })
        assertTrue(plotsToCsv(exported).startsWith("frequency,V(in) (dB)"))
        compose.onNodeWithContentDescription("X axis").performClick()
        compose.onAllNodesWithText("Time")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("X: Time").assertIsDisplayed()
    }

    @Test
    fun noiseNamesTheNoisiestPart() {
        val f = DoubleArray(301) { 10.0.pow(1 + it / 60.0) }
        fun density(name: String, title: String?, white: Double) =
            Vector(name, Quantity.VOLTAGE_DENSITY, DoubleArray(f.size) { white * sqrt(1 + 1000 / f[it]) }, title = title)
        show(
            Plot(
                "noise1", "Noise Spectral Density Curves", PlotKind.NOISE, Vector("frequency", Quantity.FREQUENCY, f),
                listOf(density(Noise.OUTPUT, "Output noise", 12e-9), density("onoise_q1", "Q1", 9e-9), density("onoise_r3", "R3", 5e-9)),
                noise = NoiseTotals(5e-6, 1.6e-6, "V", listOf("Q1" to 4e-6, "R3" to 3e-6)),
            ),
            Noise.OUTPUT, "onoise_q1", "onoise_r3",
        )
        compose.onNodeWithText("Total: 5 µV rms at the output, 1.6 µV rms referred to the input").assertIsDisplayed()
        compose.onNodeWithText("64.0 %").assertIsDisplayed()
        picture("results-noise")
    }

    @Test
    fun noiseIsSetUpInTheSheet() {
        var applied: AnalysisConfig? = null
        compose.setContent {
            PepperjackTheme(UiPrefs(theme = ThemeMode.LIGHT, dynamicColor = false)) {
                AnalysisSheet(AnalysisConfig(), null, SpiceDialect.Default, true, listOf("VIN", "VCC"), listOf("R1" to 4700.0, "C1" to 1e-6), emptyList(), { "n003" }, {}) { config, _ -> applied = config }
            }
        }
        compose.onNodeWithText("Noise").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(".noise v(n003) VIN dec 100 1 1Meg 1").assertExists()
        picture("sheet-noise")
        compose.onNodeWithText("Apply").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(AnalysisType.NOISE, applied?.type)
        assertEquals("VIN", applied?.noiseSource)
    }

    @Test
    fun tolerancesSpreadAroundTheNominalRun() {
        val t = DoubleArray(1001) { it * 1e-5 }
        fun run(tau: Double, label: String) = Plot(
            "tran1", "RC step", PlotKind.TRAN, Vector("time", Quantity.TIME, t),
            listOf(Vector("out", Quantity.VOLTAGE, DoubleArray(t.size) { 5 * (1 - kotlin.math.exp(-t[it] / tau)) })), stepLabel = label,
        )
        show(listOf(run(2e-3, "Nominal")) + (0..20).map { run(1.6e-3 + it * 0.04e-3, "Run ${it + 1}") }, true, "out")
        compose.onNodeWithText("RC step · 21 runs").assertIsDisplayed()
        compose.onNodeWithText("Measure").performClick()
        compose.onNodeWithText("Mean (DC)").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("lowest").assertIsDisplayed()
        compose.onNodeWithText("highest").assertIsDisplayed()
        picture("results-tolerance")
    }

    private fun step(tau: Double) = DoubleArray(1001) { it * 1e-5 }.let { t ->
        Plot(
            "tran1", "RC step", PlotKind.TRAN, Vector("time", Quantity.TIME, t),
            listOf(Vector("out", Quantity.VOLTAGE, DoubleArray(t.size) { 5 * (1 - kotlin.math.exp(-t[it] / tau)) })),
        )
    }

    @Test
    fun aKeptRunStaysUnderTheNext() {
        show(step(2e-3), "out")
        compose.onNodeWithContentDescription("Keep this run to compare").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("V(out), kept").assertDoesNotExist()
        result = SimulationResult(listOf(step(1e-3)), emptyList(), emptyList(), null)
        compose.waitForIdle()
        compose.onNodeWithText("V(out), kept").assertIsDisplayed()
        compose.onNodeWithContentDescription("Plot of V(out), kept, V(out)").performClick()
        compose.waitForIdle()
        picture("results-kept")
        compose.onNodeWithContentDescription("Export CSV").performClick()
        assertEquals("only the run itself is exported", listOf(result!!.plots.first()), exported)
        compose.onNodeWithContentDescription("X axis").performClick()
        compose.onNodeWithText("Frequency (spectrum)").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("THD").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("A run is kept").performClick()
        compose.onNodeWithText("Keep this run instead").performClick()
        compose.waitForIdle()
        assertTrue(kept === result)
        compose.onNodeWithContentDescription("A run is kept").performClick()
        compose.onNodeWithText("Keep this run instead").assertDoesNotExist()
        compose.onNodeWithText("Let go of the kept run").performClick()
        compose.waitForIdle()
        assertEquals(null, kept)
    }

    @Test
    fun theOperatingPointSaysWhatChanged() {
        fun op(out: Double) = Plot("op1", "Bias", PlotKind.OP, null, listOf(Vector("out", Quantity.VOLTAGE, doubleArrayOf(out)), Vector("vcc", Quantity.VOLTAGE, doubleArrayOf(12.0))))
        kept = SimulationResult(listOf(op(3.0)), emptyList(), emptyList(), null)
        show(op(2.5))
        compose.onNodeWithText("Was 3 V, −500 mV").assertIsDisplayed()
        compose.onNodeWithText("Same as in the kept run").assertIsDisplayed()
        picture("results-kept-op")
    }

    @Test
    fun runsAreSetUpInTheSheet() {
        var applied: AnalysisConfig? = null
        compose.setContent {
            PepperjackTheme(UiPrefs(theme = ThemeMode.LIGHT, dynamicColor = false)) {
                AnalysisSheet(AnalysisConfig(), null, SpiceDialect.Default, true, listOf("V1"), listOf("R1" to 4700.0, "C1" to 1e-6), listOf("R1" to "0.1 %", "C1" to "20"), { "out" }, {}) { config, _ -> applied = config }
            }
        }
        compose.onNodeWithText("Sweep").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Apply").performScrollTo()
        compose.waitForIdle()
        picture("sheet-sweep")
        compose.onNodeWithText("Apply").performClick()
        assertEquals(listOf("R1", "2.35k", "9.4k"), applied!!.run { listOf(sweepPart, sweepFrom, sweepTo) })
        compose.onNodeWithText("Tolerances").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Apply").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithText("With one of their own: R1 ± 0.1 %, C1 ± 20 %.").assertExists()
        picture("sheet-tolerances")
        compose.onNodeWithText("Apply").performClick()
        assertEquals(Repeat.TOLERANCE, applied?.repeat)
    }

    @Test
    fun theTemperatureIsSetAndSwept() {
        var applied: AnalysisConfig? = null
        compose.setContent {
            PepperjackTheme(UiPrefs(theme = ThemeMode.LIGHT, dynamicColor = false)) {
                AnalysisSheet(AnalysisConfig(type = AnalysisType.DC), null, SpiceDialect.Default, true, listOf("V1"), listOf("R1" to 4700.0), emptyList(), { "out" }, {}) { config, _ -> applied = config }
            }
        }
        compose.onNodeWithText("Temperature (°C)").performScrollTo().performTextInput("85")
        compose.waitForIdle()
        picture("sheet-temperature")
        compose.onNodeWithText("Apply").performScrollTo().performClick()
        assertEquals(".dc V1 0 5 0.1", applied!!.toSpice())
        assertEquals("85", applied!!.temperature)
        assertTrue(!applied!!.power)
        compose.onNodeWithText("Power of every part").performScrollTo().performClick()
        compose.onNodeWithText("Apply").performScrollTo().performClick()
        assertTrue(applied!!.power)
        compose.onNodeWithText("Sweep V1").performScrollTo().performClick()
        compose.onNodeWithText("Temperature").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(".dc TEMP -40 125 1").assertExists()
        // The sweep sets it, so there is nothing to type.
        compose.onNodeWithText("Temperature (°C)").assertDoesNotExist()
        compose.onNodeWithText("Apply").performScrollTo()
        picture("sheet-temperature-sweep")
        compose.onNodeWithText("Apply").performClick()
        assertEquals(SWEEP_TEMPERATURE, applied!!.dcSource)
    }

    @Test
    fun aPartGetsAToleranceOfItsOwn() {
        var saved = ""
        compose.setContent {
            PepperjackTheme(UiPrefs(theme = ThemeMode.LIGHT, dynamicColor = false)) {
                PartEditorSheet(Part(1, PartKind.RESISTOR, "R1", 0, 0, value = "10k"), emptyList(), {}, {}, "5") { ref, value, tolerance, rating -> saved = "$ref $value $tolerance $rating" }
            }
        }
        compose.onNodeWithText("For runs with tolerances. Leave it empty for 5 %, as for all parts of this kind.").assertExists()
        compose.onNodeWithText("Tolerance ± %").performTextInput("0.1")
        compose.onNodeWithText("Power rating (W)").performScrollTo().performTextInput("1/4")
        compose.waitForIdle()
        picture("sheet-part")
        compose.onNodeWithText("Save").performScrollTo().performClick()
        assertEquals("R1 10k 0.1 1/4", saved)
    }

    @Test
    fun thePowerPageShowsWhereItGoes() {
        val t = DoubleArray(101) { it * 1e-5 }
        fun p(id: Long, ref: String, average: Double, peak: Double, limit: Double?) =
            PartPower(id, ref, "p(${ref.lowercase()})", average, minOf(average, 0.0), peak, Rating.POWER, limit, average, true)
        show(
            Plot(
                "tran1", "Regulator", PlotKind.TRAN, Vector("time", Quantity.TIME, t),
                listOf("v1", "rl", "q1").map { Vector("p($it)", Quantity.POWER, DoubleArray(t.size) { i -> sin(i / 10.0) }, title = "P(${it.uppercase()})") },
                power = listOf(p(1, "V1", -7.0, 0.0, null), p(2, "RL", 3.5, 4.0, 5.0), p(3, "Q1", 3.3, 6.0, 2.0)),
            ),
            "p(v1)",
        )
        compose.onNodeWithText("Q1 takes 3.3 W on average, and is rated for 2 W.").assertIsDisplayed()
        compose.onNodeWithText("Power").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("7 W from the sources").assertIsDisplayed()
        compose.onNodeWithText("50.0 % of what the sources give").assertIsDisplayed()
        compose.onNodeWithText("Beyond its rating of 2 W").assertIsDisplayed()
        picture("results-power")
        compose.onNodeWithText("RL").performClick()
        compose.waitForIdle()
        assertEquals("p(rl)", toggled)
        compose.onNodeWithText("Measure").assertIsDisplayed()
    }

    @Test
    fun aBodePlotGivesItsBandwidthAndMargins() {
        val f = DoubleArray(601) { 10.0.pow(it / 100.0) }
        fun loop(dc: Double, pole: Double): Vector {
            val pairs = f.map { x ->
                val angle = -3 * kotlin.math.atan(x / pole)
                val size = dc / sqrt(1 + (x / pole).pow(2)).pow(3)
                size * kotlin.math.cos(angle) to size * sin(angle)
            }
            return Vector("loop", Quantity.VOLTAGE, DoubleArray(f.size) { pairs[it].first }, DoubleArray(f.size) { pairs[it].second })
        }
        show(Plot("ac1", "Loop gain", PlotKind.AC, Vector("frequency", Quantity.FREQUENCY, f), listOf(loop(4.0, 1e3))), "loop")
        compose.onNodeWithText("Measure").performClick()
        for (name in listOf("Bandwidth, −3 dB", "Phase margin of a loop gain", "Gain margin of a loop gain")) compose.onNodeWithText(name).performClick()
        picture("results-bode-menu")
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("27.1°").assertExists()
        compose.onNodeWithText("6.0 dB").assertExists()
        assertEquals(setOf(PlotKind.AC), measures.keys)
        picture("results-bode")
    }
}
