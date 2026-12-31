package io.github.l0gic0l.pepperjack.ui.results

import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.l0gic0l.pepperjack.data.ThemeMode
import io.github.l0gic0l.pepperjack.data.UiPrefs
import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.AnalysisType
import io.github.l0gic0l.pepperjack.model.SpiceDialect
import io.github.l0gic0l.pepperjack.sim.Noise
import io.github.l0gic0l.pepperjack.sim.NoiseTotals
import io.github.l0gic0l.pepperjack.sim.Plot
import io.github.l0gic0l.pepperjack.sim.PlotKind
import io.github.l0gic0l.pepperjack.sim.Quantity
import io.github.l0gic0l.pepperjack.sim.SimulationResult
import io.github.l0gic0l.pepperjack.sim.Vector
import io.github.l0gic0l.pepperjack.ui.editor.AnalysisSheet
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

    private fun show(plot: Plot, vararg traces: String) {
        compose.setContent {
            PepperjackTheme(UiPrefs(theme = ThemeMode.LIGHT, dynamicColor = false)) {
                Surface {
                    ResultsPane(
                        SimulationResult(listOf(plot), emptyList(), emptyList(), null), false, null,
                        mapOf(plot.kind to traces.toSet()), { _, _ -> }, {}, { exported = it },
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
                AnalysisSheet(AnalysisConfig(), null, SpiceDialect.Default, true, listOf("VIN", "VCC"), { "n003" }, {}) { config, _ -> applied = config }
            }
        }
        compose.onNodeWithText("Noise").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(".noise v(n003) VIN dec 100 1 1Meg 1").assertExists()
        picture("sheet-noise")
        compose.onNodeWithText("Apply").performClick()
        compose.waitForIdle()
        assertEquals(AnalysisType.NOISE, applied?.type)
        assertEquals("VIN", applied?.noiseSource)
    }
}
