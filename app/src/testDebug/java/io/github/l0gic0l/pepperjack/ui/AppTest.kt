package io.github.l0gic0l.pepperjack.ui

import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.l0gic0l.pepperjack.AppContainer
import io.github.l0gic0l.pepperjack.PepperjackApplication
import io.github.l0gic0l.pepperjack.data.AccentColor
import io.github.l0gic0l.pepperjack.data.Corners
import io.github.l0gic0l.pepperjack.data.Examples
import io.github.l0gic0l.pepperjack.data.PaletteStyle
import io.github.l0gic0l.pepperjack.data.ThemeMode
import io.github.l0gic0l.pepperjack.data.UiPrefs
import io.github.l0gic0l.pepperjack.model.SpiceDialect
import io.github.l0gic0l.pepperjack.ui.adaptive.Fold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The whole app with a few of its examples, but without ngspice, which is built for phones only. It is not with the other
 * unit tests, as those run on the emulator too. With -Proborazzi.test.record=true it leaves pictures in src/test/screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class AppTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var container: AppContainer

    private val builtIn = UiPrefs(theme = ThemeMode.LIGHT, dynamicColor = false)
    private val titles = listOf("RC low-pass filter", "RC step response", "RL step response", "Light switch (try live mode)")

    private fun await(condition: () -> Boolean) = compose.waitUntil(20_000) { shadowOf(Looper.getMainLooper()).idle(); condition() }

    private fun settings() = runBlocking { container.settings.settings.first() }

    private fun open(prefs: UiPrefs = builtIn, fold: Fold = Fold()) {
        container = (compose.activity.application as PepperjackApplication).container
        runBlocking {
            container.settings.setDialect(SpiceDialect.Default)
            container.circuits.refresh()
            container.circuits.circuits.value.forEach { container.circuits.delete(it.id) }
            for (title in titles.reversed()) {
                container.circuits.save(Examples.all.first { it.title == title }.build())
                Thread.sleep(2) // The newest comes first.
            }
        }
        container.settings.changeLook { prefs }
        compose.setContent { PepperjackApp(container, MutableStateFlow(null), fold) }
        compose.waitForIdle()
        await { compose.onAllNodesWithText(titles[0]).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tap(text: String) {
        compose.onAllNodesWithText(text).onFirst().performClick()
        compose.waitForIdle()
    }

    /** A tab's name can be a title on the page too; the tab comes after it. */
    private fun tab(name: String) {
        compose.onAllNodesWithText(name).onLast().performClick()
        compose.waitForIdle()
    }

    private fun page(name: String) {
        tab("Settings")
        tap(name)
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun picture(name: String) = captureScreenRoboImage("src/test/screenshots/$name.png")

    private fun tour(name: String, prefs: UiPrefs) {
        open(prefs)
        picture("$name-circuits")
        tap(titles[0])
        await { compose.onAllNodesWithContentDescription("Run simulation").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        picture("$name-editor")
        back()
        tab("Models")
        picture("$name-models")
        tab("Settings")
        picture("$name-settings")
        for (page in listOf("Simulation", "Look")) {
            tap(page)
            if (page == "Simulation") await { compose.onAllNodesWithText("Checking ngspice…").fetchSemanticsNodes().isEmpty() }
            picture("$name-${page.lowercase()}")
            back()
        }
    }

    @Test fun light() = tour("light", builtIn)

    @Test fun dark() = tour("dark", builtIn.copy(theme = ThemeMode.DARK))

    @Test fun own() = tour("own", builtIn.copy(accent = AccentColor.PEPPERJACK))

    @Test fun another() = tour("another", UiPrefs(theme = ThemeMode.DARK, dynamicColor = false, pureBlack = true, accent = AccentColor.RED, palette = PaletteStyle.PLAYFUL, corners = Corners.SHARP))

    /** The screens on the outer and the inner display of a foldable. */
    private fun displays(name: String, prefs: UiPrefs = builtIn, twoPanes: Boolean = false) {
        open(prefs)
        picture("$name-circuits")
        compose.onNodeWithText("New circuit", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Blank schematic").assertIsDisplayed()
        picture("$name-new")
        back()
        tap(titles[0])
        await { compose.onAllNodesWithContentDescription("Run simulation").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Draw wires").performClick()
        compose.waitForIdle()
        picture("$name-editor")
        compose.onNodeWithContentDescription("Add part").performClick()
        compose.waitForIdle()
        picture("$name-parts")
        back()
        tap("Netlist")
        picture("$name-netlist")
        if (!twoPanes) {
            tap("Results")
            picture("$name-results")
        }
        back()
        tab("Models")
        picture("$name-models")
        compose.onNodeWithText("Browse online models").performClick()
        compose.waitForIdle()
        await { compose.onAllNodesWithText("Try").fetchSemanticsNodes().isNotEmpty() }
        picture("$name-online")
        back()
        tab("Circuits")
        runBlocking { container.circuits.circuits.value.forEach { container.circuits.delete(it.id) } }
        await { compose.onAllNodesWithText("No circuits yet").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        picture("$name-empty")
    }

    @Test
    @Config(qualifiers = "w411dp-h797dp-xhdpi")
    fun folded() = displays("folded")

    @Test
    @Config(qualifiers = "w411dp-h797dp-xhdpi")
    fun foldedDark() = displays("folded-dark", builtIn.copy(theme = ThemeMode.DARK, accent = AccentColor.PEPPERJACK))

    /** Every screen is there at once with Reduce motion on. */
    @Test fun withoutMotion() = displays("still", builtIn.copy(reduceMotion = true))

    @Test
    @Config(qualifiers = "w841dp-h701dp-xhdpi")
    fun unfolded() = displays("unfolded", twoPanes = true)

    @Test
    @Config(qualifiers = "w701dp-h841dp-xhdpi")
    fun upright() = displays("upright", twoPanes = true)

    @Test
    fun theDialectIsChosenByItsRow() {
        open()
        page("Simulation")
        compose.onNodeWithText(SpiceDialect.HSPICE.label).performScrollTo().performClick()
        await { settings().dialect == SpiceDialect.HSPICE }
    }

    @Test
    fun accentsWaitForDynamicColorToGoOff() {
        open(UiPrefs(theme = ThemeMode.LIGHT))
        page("Look")
        compose.onNodeWithContentDescription("Pepper jack").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Dynamic color").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Pepper jack").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(AccentColor.PEPPERJACK, container.settings.look.value.accent)
    }

    @Test
    fun theSearchFindsASettingAndChangesIt() {
        open()
        page("Search settings")
        compose.onNode(hasSetTextAction()).performTextInput("reduce mot")
        compose.onNodeWithText("Reduce motion").performClick()
        compose.waitForIdle()
        assertTrue(container.settings.look.value.reduceMotion)
        picture("light-search")
    }

    @Test
    fun theResetAsksFirstAndKeepsTheRest() {
        open()
        page("Simulation")
        compose.onNodeWithText(SpiceDialect.HSPICE.label).performScrollTo().performClick()
        await { settings().dialect == SpiceDialect.HSPICE }
        back()
        tap("About and reset")
        compose.onNodeWithText("Reset look and motion").performScrollTo().performClick()
        assertEquals(builtIn, container.settings.look.value)
        compose.onNode(hasText("Reset") and hasClickAction()).performClick()
        compose.waitForIdle()
        assertEquals(UiPrefs(), container.settings.look.value)
        assertEquals(SpiceDialect.HSPICE, settings().dialect)
        assertEquals(titles.size, container.circuits.circuits.value.size)
    }

    @Test
    fun backGoesThroughSettingsToTheCircuits() {
        open()
        page("Motion")
        picture("light-motion")
        back()
        compose.onNodeWithText("Search settings").assertIsDisplayed()
        tap("Motion")
        tab("Settings")
        compose.onNodeWithText("Search settings").assertIsDisplayed()
        back()
        compose.onNodeWithText(titles[0]).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w841dp-h701dp-xhdpi")
    fun cardsKeepClearOfAHingeInTheMiddle() {
        // 841 dp at two pixels each, with a hinge of 20 pixels.
        val hinge = Rect(831f, 0f, 851f, 1402f)
        open(fold = Fold(book = true, hinge = hinge))
        val menus = compose.onAllNodesWithContentDescription("More options").fetchSemanticsNodes().map { it.boundsInWindow }
        assertTrue("$menus", menus[0].right <= hinge.left)
        val right = compose.onNodeWithText(titles[1]).fetchSemanticsNode().boundsInWindow
        assertTrue("$right", right.left >= hinge.right)
        picture("book-circuits")
        page("Look")
        picture("book-look")
    }

    @Test
    @Config(qualifiers = "w701dp-h841dp-xhdpi")
    fun settingsKeepClearOfAHingeAcross() {
        val hinge = Rect(0f, 831f, 1402f, 851f)
        open(fold = Fold(tabletop = true, hinge = hinge))
        page("Look")
        val rows = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().maxOf { it.boundsInWindow.top }
        assertTrue("$rows", rows >= hinge.bottom)
        picture("tabletop-look")
    }

    /** Shares through a menu item of an open circuit, and gives back the file that went out. */
    private fun share(item: String): Pair<Intent, ByteArray> {
        compose.onNodeWithContentDescription("More options").performClick()
        compose.waitForIdle()
        tap(item)
        val activity = shadowOf(compose.activity)
        var chooser: Intent? = null
        await { chooser = chooser ?: activity.nextStartedActivity; chooser != null }
        val send = chooser!!.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        val uri = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)!!
        return send to compose.activity.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
    }

    @Test
    fun aCircuitIsSharedAsAPictureAndForLtspice() {
        open()
        tap(titles[0])
        await { compose.onAllNodesWithContentDescription("Run simulation").fetchSemanticsNodes().isNotEmpty() }
        val (picture, png) = share("Share as a picture")
        assertEquals("image/png", picture.type)
        assertEquals("PNG", String(png, 1, 3))
        val (_, asc) = share("Share for LTspice")
        assertTrue(String(asc).startsWith("Version 4") && "SYMBOL res" in String(asc))
    }
}
