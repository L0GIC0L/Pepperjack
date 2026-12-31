package io.github.l0gic0l.pepperjack.ui.schematic

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.l0gic0l.pepperjack.model.GlyphAlign
import io.github.l0gic0l.pepperjack.model.GridPoint
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartCategory
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.isAmmeter
import io.github.l0gic0l.pepperjack.model.isLcd
import io.github.l0gic0l.pepperjack.model.isVoltmeter
import io.github.l0gic0l.pepperjack.model.Schematic
import io.github.l0gic0l.pepperjack.model.Shape
import io.github.l0gic0l.pepperjack.model.bounds
import io.github.l0gic0l.pepperjack.model.def
import io.github.l0gic0l.pepperjack.model.transformPoint
import io.github.l0gic0l.pepperjack.ui.theme.CircuitColors

/** Maps grid units to screen pixels: screen = offset + grid * scale. */
data class GridTransform(val scale: Float, val offset: Offset) {
    fun toScreen(x: Float, y: Float) = Offset(offset.x + x * scale, offset.y + y * scale)
    fun toScreen(point: GridPoint) = toScreen(point.x.toFloat(), point.y.toFloat())
    fun toGrid(screen: Offset) = Offset((screen.x - offset.x) / scale, (screen.y - offset.y) / scale)

    companion object {
        /**
         * Fits [schematic] into [size] with a margin, never zooming past [maxScale] px per grid unit. A picture without
         * [labels] needs no room for them.
         */
        fun fit(schematic: Schematic, size: Size, maxScale: Float, minScale: Float, labels: Boolean = true): GridTransform {
            val raw = schematic.bounds() ?: floatArrayOf(-8f, -6f, 8f, 6f)
            // Reference/value text sits to the right of parts and above labels, so pad those sides more.
            val b = if (labels) floatArrayOf(raw[0] - 2f, raw[1] - 3f, raw[2] + 6f, raw[3] + 2f) else floatArrayOf(raw[0] - 1f, raw[1] - 1f, raw[2] + 1f, raw[3] + 1f)
            val least = if (labels) 8f else 4f
            val width = (b[2] - b[0]).coerceAtLeast(least)
            val height = (b[3] - b[1]).coerceAtLeast(least)
            val scale = minOf(size.width / width, size.height / height).coerceIn(minScale, maxScale)
            val cx = (b[0] + b[2]) / 2f
            val cy = (b[1] + b[3]) / 2f
            return GridTransform(scale, Offset(size.width / 2f - cx * scale, size.height / 2f - cy * scale))
        }
    }
}

fun Schematic.bounds(): FloatArray? {
    if (parts.isEmpty() && wires.isEmpty()) return null
    var left = Float.MAX_VALUE
    var top = Float.MAX_VALUE
    var right = -Float.MAX_VALUE
    var bottom = -Float.MAX_VALUE
    parts.forEach {
        val b = it.bounds()
        left = minOf(left, b[0]); top = minOf(top, b[1]); right = maxOf(right, b[2]); bottom = maxOf(bottom, b[3])
    }
    wires.forEach {
        left = minOf(left, it.x1.toFloat(), it.x2.toFloat()); right = maxOf(right, it.x1.toFloat(), it.x2.toFloat())
        top = minOf(top, it.y1.toFloat(), it.y2.toFloat()); bottom = maxOf(bottom, it.y1.toFloat(), it.y2.toFloat())
    }
    return floatArrayOf(left, top, right, bottom)
}

/**
 * Draws one part symbol. [dx]/[dy] shift it in grid units (used while dragging); [energized]
 * draws a relay pulled in.
 */
fun DrawScope.drawPart(
    part: Part,
    transform: GridTransform,
    color: Color,
    strokeWidth: Float,
    textMeasurer: TextMeasurer?,
    dx: Float = 0f,
    dy: Float = 0f,
    energized: Boolean = false,
) {
    val def = part.def
    fun point(x: Float, y: Float): Offset {
        val (tx, ty) = transformPoint(x, y, part.rotation, part.mirrored)
        return transform.toScreen(part.x + dx + tx, part.y + dy + ty)
    }
    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val shapes = (if (energized) def.energizedShapes else null) ?: def.shapesFor(part.value)
    for (shape in shapes) {
        when (shape) {
            is Shape.Line -> drawLine(color, point(shape.x1, shape.y1), point(shape.x2, shape.y2), strokeWidth, StrokeCap.Round)
            is Shape.Poly -> {
                val path = Path()
                shape.points.forEachIndexed { i, (x, y) ->
                    val p = point(x, y)
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                if (shape.closed) path.close()
                if (shape.filled) drawPath(path, color, style = Fill)
                drawPath(path, color, style = stroke)
            }
            is Shape.Circle -> drawCircle(
                color,
                radius = shape.r * transform.scale,
                center = point(shape.cx, shape.cy),
                style = if (shape.filled) Fill else stroke,
            )
            is Shape.Glyph -> if (textMeasurer != null && transform.scale * shape.size >= 5.dp.toPx()) {
                val layout = textMeasurer.measure(
                    shape.text,
                    TextStyle(
                        color = color,
                        fontSize = (transform.scale * shape.size).toSp(),
                        fontWeight = if (shape.bold) FontWeight.Bold else FontWeight.Normal,
                    ),
                )
                val anchor = point(shape.x, shape.y)
                // Text stays upright; alignment follows the mirrored/rotated x direction of the symbol.
                val (dirX, _) = transformPoint(1f, 0f, part.rotation, part.mirrored)
                val start = when (shape.align) {
                    GlyphAlign.CENTER -> 0.5f
                    GlyphAlign.START -> if (dirX < -0.5f) 1f else if (dirX > 0.5f) 0f else 0.5f
                    GlyphAlign.END -> if (dirX < -0.5f) 0f else if (dirX > 0.5f) 1f else 0.5f
                }
                drawText(layout, topLeft = anchor - Offset(layout.size.width * start, layout.size.height / 2f))
            }
        }
    }
}

/**
 * Reference and value text placed beside the symbol, LTspice style. A value wider than [valueWidth] grid steps goes on
 * over more lines.
 */
fun DrawScope.drawPartLabels(
    part: Part,
    transform: GridTransform,
    textMeasurer: TextMeasurer,
    color: Color,
    labelBackground: Color,
    labelText: Color,
    dx: Float = 0f,
    dy: Float = 0f,
    valueWidth: Float? = null,
) {
    if (transform.scale < 7.dp.toPx()) return
    val size = (transform.scale * 0.7f).coerceIn(9.dp.toPx(), 15.dp.toPx())
    val style = TextStyle(color = color, fontSize = size.toSp())
    val b = part.bounds()
    val left = b[0] + dx
    val top = b[1] + dy
    val right = b[2] + dx
    val bottom = b[3] + dy
    when (part.kind) {
        // A probe's name is on its tag; beside the probe it would sit on the net's label.
        // A text box's text is its symbol.
        PartKind.GROUND, PartKind.PROBE, PartKind.TEXT -> return
        PartKind.LABEL -> {
            val layout = textMeasurer.measure(part.value, style.copy(color = labelText, fontWeight = FontWeight.Medium))
            val anchor = transform.toScreen(part.x + dx, part.y + dy)
            val pad = 3.dp.toPx()
            val topLeft = Offset(anchor.x + 4.dp.toPx(), anchor.y - layout.size.height - 4.dp.toPx())
            drawRoundRect(
                labelBackground,
                topLeft = topLeft - Offset(pad, pad / 2),
                size = Size(layout.size.width + 2 * pad, layout.size.height + pad),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            drawText(layout, topLeft = topLeft)
            return
        }
        else -> Unit
    }
    val widest = valueWidth?.let { Constraints(maxWidth = (it * transform.scale).toInt()) } ?: Constraints()
    val ref = textMeasurer.measure(part.ref, style.copy(fontWeight = FontWeight.Medium))
    val value = displayValue(part)?.let { textMeasurer.measure(shortValue(it), style, constraints = widest) }
    // An LCD is wide, but its leads leave from the top and bottom: its name goes beside it.
    val vertical = (bottom - top) >= (right - left) || part.kind.isLcd
    if (vertical) {
        val x = transform.toScreen(right + 0.4f, 0f).x
        val topY = transform.toScreen(0f, top).y
        val bottomY = transform.toScreen(0f, bottom).y
        val totalHeight = ref.size.height + (value?.size?.height ?: 0)
        val centred = (topY + bottomY - totalHeight) / 2f
        // A net label at the lower pin sits just above it, as high as a line of text. Zoomed
        // out, the centred text would run into it, so it rises (no higher than the symbol).
        val labelHeight = 4.dp.toPx() + ref.size.height + 1.5.dp.toPx()
        val y = minOf(centred, bottomY - labelHeight - totalHeight).coerceAtLeast(minOf(topY, centred))
        drawText(ref, topLeft = Offset(x, y))
        value?.let { drawText(it, topLeft = Offset(x, y + ref.size.height)) }
    } else {
        val cx = transform.toScreen((left + right) / 2f, 0f).x
        val above = transform.toScreen(0f, top - 0.2f).y
        drawText(ref, topLeft = Offset(cx - ref.size.width / 2f, above - ref.size.height))
        value?.let {
            val below = transform.toScreen(0f, bottom + 0.2f).y
            drawText(it, topLeft = Offset(cx - it.size.width / 2f, below))
        }
    }
}

/** A long value (a behavioral expression, say) cut short; the part's editor shows it all. */
internal fun shortValue(value: String, max: Int = 40): String = if (value.length <= max) value else value.take(max - 1) + "…"

/** The value text shown beside a part, or null when the symbol already shows it. */
fun displayValue(part: Part): String? = when {
    part.kind == PartKind.SPST || part.kind == PartKind.SPDT || part.kind.isAmmeter || part.kind == PartKind.PROBE -> null
    part.kind == PartKind.TEXT -> null
    part.kind.isVoltmeter && part.value.trim().let { it.isEmpty() || it.equals("10Meg", true) } -> null
    part.kind == PartKind.CUSTOM -> listOfNotNull(part.symbol?.title, part.value.takeIf { it.isNotBlank() }).joinToString(" ")
    part.def.category == PartCategory.DIGITAL -> part.value.trim().takeIf { it.isNotEmpty() && it != "5" }?.let { "$it V" }
    else -> part.value.takeIf { it.isNotBlank() }
}

/** A compact, label-free rendering used for thumbnails and the parts palette. */
fun DrawScope.drawSchematicPreview(schematic: Schematic, colors: CircuitColors, textMeasurer: TextMeasurer?) {
    val transform = GridTransform.fit(schematic, size, maxScale = 14.dp.toPx(), minScale = 1f, labels = false)
    val stroke = (transform.scale * 0.12f).coerceIn(1f, 2.dp.toPx())
    schematic.wires.forEach {
        drawLine(colors.wire, transform.toScreen(it.start), transform.toScreen(it.end), stroke, StrokeCap.Round)
    }
    schematic.parts.forEach { drawPart(it, transform, colors.part, stroke, textMeasurer) }
}
