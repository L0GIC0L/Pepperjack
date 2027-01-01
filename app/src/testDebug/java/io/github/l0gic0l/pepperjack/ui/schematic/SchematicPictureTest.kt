package io.github.l0gic0l.pepperjack.ui.schematic

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.test.core.app.ApplicationProvider
import io.github.l0gic0l.pepperjack.data.Examples
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.Schematic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SchematicPictureTest {
    private val fonts = createFontFamilyResolver(ApplicationProvider.getApplicationContext())

    private fun picture(schematic: Schematic, name: String? = null): Bitmap {
        val bitmap = schematicPicture(schematic, fonts).asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
        if (name != null && System.getProperty("roborazzi.test.record") == "true") {
            File("src/test/screenshots").mkdirs()
            File("src/test/screenshots/$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return bitmap
    }

    @Test
    fun drawsTheWholeSheetOnWhite() {
        val examples = listOf("Sallen-Key low-pass" to "share-picture", "SCR latch with reset" to "share-picture-notes", "Where the power goes" to "share-picture-power")
        for ((title, name) in examples) {
            val bitmap = picture(Examples.all.first { it.title == title }.build().schematic, name)
            val w = bitmap.width
            val h = bitmap.height
            // Nothing is cut off: the outermost dots are all white, and something is drawn inside.
            val white = android.graphics.Color.WHITE
            assertTrue(title, (0 until w).all { bitmap.getPixel(it, 0) == white && bitmap.getPixel(it, h - 1) == white })
            assertTrue(title, (0 until h).all { bitmap.getPixel(0, it) == white && bitmap.getPixel(w - 1, it) == white })
            assertTrue(title, (0 until w step 2).any { x -> (0 until h step 2).any { y -> bitmap.getPixel(x, y) != white } })
        }
    }

    @Test
    fun aVeryLargeSheetStaysWithinBounds() {
        val far = Schematic(listOf(Part(1, PartKind.RESISTOR, "R1", 0, 0, value = "1k"), Part(2, PartKind.RESISTOR, "R2", 900, 30, value = "1k")))
        val bitmap = picture(far)
        assertEquals(4096, bitmap.width)
        assertTrue("${bitmap.height}", bitmap.height in 100..300)
    }
}
