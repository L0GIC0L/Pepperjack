package io.github.l0gic0l.pepperjack.ui.schematic

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.Probe
import io.github.l0gic0l.pepperjack.model.ProbeType
import io.github.l0gic0l.pepperjack.model.Schematic
import io.github.l0gic0l.pepperjack.spice.junctions
import io.github.l0gic0l.pepperjack.ui.theme.circuitColors
import kotlin.math.ceil

/** Dots per grid step in a picture, and the longest side it may have. */
private const val PICTURE_SCALE = 40f
private const val PICTURE_SIDE = 4096f

/**
 * The whole sheet as a picture to share: dark on white whatever the app's theme, with the names and values, without
 * the editor's grid and marks.
 */
fun schematicPicture(schematic: Schematic, fonts: FontFamily.Resolver): ImageBitmap {
    val raw = schematic.bounds() ?: floatArrayOf(0f, 0f, 8f, 6f)
    // Room for the names and values, which stand to the right of parts, and for labels above them.
    val left = raw[0] - 2f
    val top = raw[1] - 3f
    val width = raw[2] + 7f - left
    val height = raw[3] + 2f - top
    val scale = minOf(PICTURE_SCALE, PICTURE_SIDE / maxOf(width, height))
    val transform = GridTransform(scale, Offset(-left * scale, -top * scale))
    // As if on a screen where a grid step is 14 dp: the sizes of text and lines follow the scale.
    val density = Density(scale / 14f)
    val measurer = TextMeasurer(fonts, density, LayoutDirection.Ltr)
    val scheme = lightColorScheme()
    val colors = circuitColors(scheme)
    val probeColors = schematic.allProbes.mapIndexed { i, probe -> probe to colors.traces[i % colors.traces.size] }.toMap()
    val picture = ImageBitmap(ceil(width * scale).toInt(), ceil(height * scale).toInt())
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(picture), Size(picture.width.toFloat(), picture.height.toFloat())) {
        drawRect(Color.White)
        val stroke = 1.6.dp.toPx()
        schematic.wires.forEach { drawLine(colors.wire, transform.toScreen(it.start), transform.toScreen(it.end), stroke, StrokeCap.Round) }
        schematic.junctions().forEach { drawCircle(colors.wire, radius = 3.dp.toPx(), center = transform.toScreen(it)) }
        schematic.parts.forEach { part ->
            val color = if (part.kind == PartKind.PROBE) probeColors[Probe(ProbeType.VOLTAGE, part.x, part.y)] ?: colors.part else colors.part
            drawPart(part, transform, color, stroke, measurer)
            drawPartLabels(part, transform, measurer, colors.part, scheme.tertiaryContainer, scheme.onTertiaryContainer, valueWidth = 5.5f)
        }
        drawProbes(schematic, transform, probeColors)
    }
    return picture
}
