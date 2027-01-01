package io.github.l0gic0l.pepperjack.ui.results

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.l0gic0l.pepperjack.sim.PartPower
import io.github.l0gic0l.pepperjack.sim.Plot
import io.github.l0gic0l.pepperjack.sim.PlotKind
import io.github.l0gic0l.pepperjack.sim.Power
import io.github.l0gic0l.pepperjack.sim.Rating
import io.github.l0gic0l.pepperjack.util.Si
import kotlin.math.abs

/** Where the power goes: what each part takes, as a share of what the sources give. Of several runs it shows the first. */
@Composable
internal fun PowerPage(kind: PlotKind, plots: List<Plot>, onPlot: ((PartPower) -> Unit)?) {
    val first = plots.first { !it.power.isNullOrEmpty() }
    val parts = remember(first) { first.power.orEmpty().sortedByDescending { it.typical } }
    // A share of a sweep makes no sense, as each part has its worst point elsewhere.
    val given = remember(first) { if (kind == PlotKind.DC) 0.0 else Power.given(parts) }
    val worst = remember(plots) { Power.worst(plots).associate { (part, plot) -> part.partId to (part to plot) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (given > 0) Text("${Si.format(given, "W", 3)} from the sources", style = MaterialTheme.typography.titleLarge)
                Text(
                    when (kind) {
                        PlotKind.TRAN -> "On average over the whole run. Start saving later in the simulation settings to leave out the start."
                        PlotKind.DC -> "The most each part takes anywhere in the sweep."
                        else -> "At the operating point."
                    } + (if (plots.size > 1) " Of ${plots.size} runs this is the first, ${first.stepLabel}." else "") +
                        if (given == 0.0 && kind != PlotKind.DC) " These are the parts with a rating: switch on \"Power of every part\" in the simulation settings to see the others." else "",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(parts, key = { it.partId }) { part ->
            val share = if (given > 0 && part.typical > 0) part.typical / given else null
            val beyond = worst[part.partId]
            val notes = listOfNotNull(
                share?.let { "%.1f %% of what the sources give".format(it * 100) },
                if (part.typical < 0) "Gives power" else null,
                if (part.average != null) "Peak ${Si.format(if (abs(part.lowest) > abs(part.highest)) part.lowest else part.highest, "W", 3)}" else null,
                part.limit?.let { limit ->
                    val unit = part.rating!!.unit
                    val (shown, run) = beyond?.let { (p, plot) -> p to plot.stepLabel } ?: (part to null)
                    val at = if (part.rating == Rating.POWER && run == null) "" else ", gets ${Si.format(shown.stress, unit, 3)}" + run?.let { " ($it)" }.orEmpty()
                    (if (beyond != null) "Beyond its rating of " else "Rated for ") + Si.format(limit, unit, 3) + at
                },
            )
            ListItem(
                headlineContent = { Text(part.ref, fontFamily = FontFamily.Monospace) },
                supportingContent = {
                    Column {
                        notes.forEach { note ->
                            Text(note, color = if (note.startsWith("Beyond")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (share != null) {
                            LinearProgressIndicator(
                                progress = { share.toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 6.dp),
                                color = if (beyond != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                trailingContent = { Text(Si.format(part.typical, "W", 3), style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Monospace) },
                modifier = if (onPlot == null) Modifier else Modifier.clickable(onClickLabel = "Plot its power") { onPlot(part) },
            )
        }
    }
}
