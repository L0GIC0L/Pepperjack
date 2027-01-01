package io.github.l0gic0l.pepperjack.ui.results

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.l0gic0l.pepperjack.sim.BodeMeasure
import io.github.l0gic0l.pepperjack.sim.BodeStats
import io.github.l0gic0l.pepperjack.sim.Distortion
import io.github.l0gic0l.pepperjack.sim.Measure
import io.github.l0gic0l.pepperjack.sim.Plot
import io.github.l0gic0l.pepperjack.sim.PlotKind
import io.github.l0gic0l.pepperjack.sim.Quantity
import io.github.l0gic0l.pepperjack.sim.SimulationResult
import io.github.l0gic0l.pepperjack.sim.Spectrum
import io.github.l0gic0l.pepperjack.sim.Vector
import io.github.l0gic0l.pepperjack.sim.WaveStats
import io.github.l0gic0l.pepperjack.ui.expressive.EmptyNotice
import io.github.l0gic0l.pepperjack.ui.expressive.TabPages
import io.github.l0gic0l.pepperjack.ui.live.HeaderCell
import io.github.l0gic0l.pepperjack.ui.live.MeasureMenu
import io.github.l0gic0l.pepperjack.ui.live.ValueCell
import io.github.l0gic0l.pepperjack.ui.live.textWidth
import io.github.l0gic0l.pepperjack.ui.motion.decorativeMotion
import io.github.l0gic0l.pepperjack.ui.theme.LocalCircuitColors
import io.github.l0gic0l.pepperjack.ui.theme.corner
import io.github.l0gic0l.pepperjack.util.Si
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.log10

/** Color of a selected trace: by position among the plot's selected vectors, then by .step. */
fun traceColor(palette: List<Color>, selectedIndex: Int, selectedCount: Int, stepIndex: Int): Color =
    palette[(selectedIndex + stepIndex * maxOf(selectedCount, 1)) % palette.size]

/** Selected vectors of [plots] in plot order, so colors are stable as traces are toggled. */
fun orderedSelection(plots: List<Plot>, selected: Set<String>): List<Vector> =
    plots.firstOrNull()?.vectors?.filter { it.name in selected }.orEmpty()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ResultsPane(
    result: SimulationResult?,
    /** The run that is kept for comparison; it can be [result] itself. */
    kept: SimulationResult?,
    onKeep: (Boolean) -> Unit,
    running: Boolean,
    progress: String?,
    traces: Map<PlotKind, Set<String>>,
    onToggleTrace: (PlotKind, String) -> Unit,
    /** The measurements chosen for this circuit: bits of [Measure] for a waveform, and of [BodeMeasure] for a Bode plot. */
    measures: (PlotKind) -> Int,
    onMeasures: (PlotKind, Int) -> Unit,
    onRun: () -> Unit,
    onExport: (List<Plot>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        AnimatedVisibility(running, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                LinearWavyProgressIndicator(Modifier.fillMaxWidth(), amplitude = if (decorativeMotion()) 1f else 0f)
                Text(
                    progress ?: "Simulating…",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        if (result == null) {
            if (!running) EmptyResults(onRun)
            return@Column
        }
        val groups = remember(result) { result.plots.groupBy { it.kind }.toSortedMap(compareBy { it.ordinal }) }
        val tabs = groups.keys.toList()
        var selectedTab by rememberSaveable(result) { mutableIntStateOf(if (result.succeeded) 0 else Int.MAX_VALUE) }
        // Of an analysis beside others, such as an operating point before a transient, the one that took time.
        val powered = remember(result) { groups.entries.lastOrNull { (_, plots) -> plots.any { !it.power.isNullOrEmpty() } } }
        val logTab = tabs.size + if (powered != null) 1 else 0
        val tabIndex = selectedTab.coerceIn(0, logTab)

        PrimaryScrollableTabRow(selectedTabIndex = tabIndex, edgePadding = 8.dp) {
            tabs.forEachIndexed { index, kind ->
                Tab(selected = tabIndex == index, onClick = { selectedTab = index }, text = { Text(kind.label) })
            }
            if (powered != null) Tab(selected = tabIndex == tabs.size, onClick = { selectedTab = tabs.size }, text = { Text("Power") })
            Tab(selected = tabIndex == logTab, onClick = { selectedTab = logTab }, text = { Text("Log") })
        }
        result.error?.let { MessageCard(it, isError = true) }
        if (result.warnings.isNotEmpty()) WarningsCard(result.warnings)

        TabPages(tabIndex, Modifier.weight(1f).clipToBounds()) { page ->
            // A page on its way out may be past the tabs of a newer result.
            val kind = tabs.getOrNull(page)
            if (kind == null && powered != null && page == tabs.size) {
                val (from, plots) = powered
                PowerPage(from, plots, if (from == PlotKind.OP) null else { part ->
                    if (part.vector !in traces[from].orEmpty()) onToggleTrace(from, part.vector)
                    selectedTab = tabs.indexOf(from)
                })
            } else if (kind == null) {
                LogView(result)
            } else {
                val plots = groups.getValue(kind)
                // Of a kept run with steps or tolerances the first, which is the circuit as drawn.
                val before = kept?.takeIf { it !== result }?.plots?.firstOrNull { it.kind == kind }
                val keep: @Composable () -> Unit = { KeepButton(kept != null, kept === result, onKeep) }
                when (kind) {
                    PlotKind.OP -> OperatingPointTable(plots, before, keep)
                    else -> PlotView(kind, plots, before, result.spread, traces[kind].orEmpty(), { onToggleTrace(kind, it) }, measures(kind), { onMeasures(kind, it) }, keep, onExport)
                }
            }
        }
    }
}

@Composable
private fun EmptyResults(onRun: () -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        EmptyNotice(
            Icons.AutoMirrored.Outlined.ShowChart, "No results yet",
            "Run the simulation to plot waveforms, Bode plots and operating points.", Modifier.widthIn(max = 420.dp),
        ) {
            Button(onClick = onRun, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Run")
            }
        }
    }
}

@Composable
private fun MessageCard(message: String, isError: Boolean) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        ),
        shape = corner(20.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.WarningAmber, null)
            Spacer(Modifier.width(12.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun WarningsCard(warnings: List<String>) {
    var expanded by remember(warnings) { mutableStateOf(false) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = corner(20.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        onClick = { expanded = !expanded },
    ) {
        Column(Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.WarningAmber, null)
                Spacer(Modifier.width(12.dp))
                Text(
                    if (warnings.size == 1) warnings.first() else "${warnings.size} warnings",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (expanded && warnings.size > 1) {
                warnings.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlotView(
    kind: PlotKind,
    plots: List<Plot>,
    /** The same analysis of the kept run, drawn dashed. */
    before: Plot?,
    /** The first plot is the circuit as drawn, and the others are runs within its tolerances, drawn faintly behind it. */
    spread: Boolean,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    measureMask: Int,
    onMeasure: (Int) -> Unit,
    keep: @Composable () -> Unit,
    onExport: (List<Plot>) -> Unit,
) {
    val palette = LocalCircuitColors.current.traces
    val scheme = MaterialTheme.colorScheme
    val chartColors = ChartColors(grid = scheme.outlineVariant.copy(alpha = 0.6f), axis = scheme.outline, label = scheme.onSurfaceVariant, cursor = scheme.tertiary)
    val cursors = remember(plots) { Cursors() }
    val window = remember(plots) { ChartWindow() }
    val phaseWindow = remember(plots) { ChartWindow() }
    val first = plots.first()
    val scale = first.scale
    val chosen = orderedSelection(plots, selected)

    data class Series(val vector: Vector, val plot: Plot, val color: Color, val label: String, val kept: Boolean = false)
    val series = plots.flatMapIndexed { stepIndex, plot ->
        chosen.mapIndexedNotNull { i, chosenVector ->
            val vector = plot.vectors.firstOrNull { it.name == chosenVector.name } ?: return@mapIndexedNotNull null
            if (spread) {
                Series(vector, plot, traceColor(palette, i, chosen.size, 0).copy(alpha = if (stepIndex == 0) 1f else 0.3f), vector.label)
            } else {
                val label = vector.label + (plot.stepLabel?.let { " [$it]" } ?: "")
                Series(vector, plot, traceColor(palette, i, chosen.size, stepIndex), label)
            }
        }
    }
    // An XY plot: another trace as the x axis in place of time or the sweep, e.g. V(out) against I(load).
    var xName by rememberSaveable(kind) { mutableStateOf<String?>(null) }
    val earlier = before?.takeIf { plot -> xName == null || plot.vectors.any { it.name == xName } }?.let { plot ->
        chosen.mapIndexedNotNull { i, chosenVector ->
            plot.vectors.firstOrNull { it.name == chosenVector.name }
                ?.let { Series(it, plot, traceColor(palette, i, chosen.size, 0).copy(alpha = 0.75f), "${it.label}, kept", kept = true) }
        }
    }.orEmpty()
    // The nominal run on top of the others, and alone in the tables.
    val drawn = earlier + if (spread) series.sortedBy { it.plot === first } else series
    val listed = (if (spread) series.filter { it.plot === first } else series) + earlier
    fun runsOf(s: Series) = series.filter { it.vector.name == s.vector.name }
    val xs = { plot: Plot -> plot.scale?.real ?: DoubleArray(plot.vectors.firstOrNull()?.size ?: 0) { it.toDouble() } }
    val xVector = xName?.takeIf { kind != PlotKind.AC }?.let { name -> first.vectors.firstOrNull { it.name == name } }
    val chartX = { plot: Plot -> xVector?.let { v -> plot.vectors.firstOrNull { it.name == v.name }?.real } ?: xs(plot) }
    val xUnit = xVector?.quantity?.unit ?: scale?.quantity?.unit ?: ""
    // The traces' spectrum: over the whole run, or the part between the cursors placed on the waveform.
    var asSpectrum by rememberSaveable(kind) { mutableStateOf(false) }
    val spectral = asSpectrum && kind == PlotKind.TRAN
    val spectrumCursors = remember(plots) { Cursors() }
    val spectrumWindow = remember(plots) { ChartWindow() }
    val (from, to) = cursors.span()
    val narrowed = from.isFinite()
    val lines by produceState<List<SpectrumLine>?>(null, spectral, plots, before, chosen.map { it.name }, from, to, palette) {
        if (!spectral) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            drawn.map { s ->
                ensureActive()
                val time = xs(s.plot)
                SpectrumLine(s.label, s.color, !spread || s.kept || s.plot === first, s.kept, s.vector, Spectrum.of(time, s.vector.real, from, to), Distortion.of(time, s.vector.real, from, to))
            }
        }
    }
    val logX = (kind == PlotKind.AC || kind == PlotKind.NOISE) && first.scale?.real?.all { it > 0 } == true

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
            Text(
                (if (kind == PlotKind.NOISE) "Noise density, " + series.map { it.vector.quantity.unit }.distinct().joinToString(" and ").ifEmpty { "V/√Hz" } else first.title) + if (plots.size > 1) " · ${if (spread) "${plots.size - 1} runs" else "${plots.size} steps"}" else "",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (kind == PlotKind.TRAN || kind == PlotKind.DC) {
                XAxisMenu(scale?.label?.replaceFirstChar { it.uppercase() } ?: "Time", first.vectors.filterNot { it.isInternal }, xVector, spectral, onSpectrum = if (kind == PlotKind.TRAN) ({ asSpectrum = true; xName = null }) else null) {
                    // The cursors keep their place in time through a look at the spectrum.
                    if (!spectral || it != null) { window.reset(); cursors.clear() }
                    asSpectrum = false
                    xName = it?.name
                }
            }
            if (kind == PlotKind.TRAN && !spectral && series.isNotEmpty()) MeasureMenu(measureMask, onMask = onMeasure)
            if (kind == PlotKind.AC && series.isNotEmpty()) MeasureMenu(measureMask, BodeMeasure.entries.map { it.label }, onMeasure)
            keep()
            val shown = if (spectral) spectrumCursors else cursors
            if (shown.a != null || shown.b != null) TextButton(onClick = { shown.clear() }) { Text("Clear cursors") }
            IconButton(onClick = { onExport(if (spectral) lines.orEmpty().filterNot { it.kept }.mapNotNull { it.toPlot() } else plots) }) { Icon(Icons.Outlined.IosShare, contentDescription = "Export CSV") }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 4.dp)) {
            if (series.isEmpty()) {
                Text(
                    "Pick traces below to plot them.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else if (spectral) {
                val spectra = lines.orEmpty().mapNotNull { line -> line.spectrum?.let { Trace(line.label, line.color, it.frequency, it.db, line.kept) } }
                if (lines != null && spectra.isEmpty()) {
                    Text("There are too few points here for a spectrum.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
                } else if (spectra.isNotEmpty()) {
                    WaveformChart(spectra, "Hz", "dB", true, spectrumCursors, spectrumWindow, chartColors, Modifier.fillMaxSize())
                }
            } else if (kind == PlotKind.NOISE) {
                val densities = drawn.map { s -> Trace(s.label, s.color, xs(s.plot), DoubleArray(s.vector.size) { log10(s.vector.real[it]) }, s.kept) }
                WaveformChart(densities, xUnit, "", logX, cursors, window, chartColors, Modifier.fillMaxSize(), logY = true)
            } else if (kind == PlotKind.AC) {
                Column {
                    val magnitude = drawn.map { s ->
                        Trace(s.label, s.color, xs(s.plot), DoubleArray(s.vector.size) { s.vector.magnitudeDb(it) }, s.kept)
                    }
                    val phase = drawn.map { s ->
                        Trace(s.label, s.color, xs(s.plot), DoubleArray(s.vector.size) { s.vector.phaseDegrees(it) }, s.kept)
                    }
                    WaveformChart(magnitude, xUnit, "dB", logX, cursors, window, chartColors, Modifier.weight(1f).fillMaxWidth())
                    WaveformChart(phase, xUnit, "°", logX, cursors, phaseWindow, chartColors, Modifier.weight(0.7f).fillMaxWidth(), sharedX = window)
                }
            } else {
                val unit = series.map { it.vector.quantity }.distinct().singleOrNull()?.unit ?: ""
                val traceList = drawn.map { s -> Trace(s.label, s.color, chartX(s.plot), s.vector.real, s.kept) }
                WaveformChart(traceList, xUnit, unit, logX, cursors, window, chartColors, Modifier.fillMaxSize(), xy = xVector != null)
            }
        }
        if (spectral) {
            val measured = lines.orEmpty().filter { it.listed }
            if (spectrumCursors.a != null || spectrumCursors.b != null) {
                CursorReadout(
                    measured.mapNotNull { line ->
                        val spectrum = line.spectrum ?: return@mapNotNull null
                        ReadoutRow(line.label, line.color) { x -> interpolate(spectrum.frequency, spectrum.db, x)?.let { "%.1f dB".format(it) } }
                    },
                    spectrumCursors, "Hz",
                )
            }
            if (measured.isNotEmpty()) DistortionTable(measured, narrowed)
        } else if (series.isNotEmpty() && xVector == null && (cursors.a != null || cursors.b != null)) {
            CursorReadout(
                listed.map { s ->
                    if (spread && !s.kept) {
                        spreadRow(s.label, s.color, runsOf(s).map { it.vector to xs(it.plot) }, kind == PlotKind.AC)
                    } else {
                        ReadoutRow(s.label, s.color, s.vector, xs(s.plot), kind == PlotKind.AC)
                    }
                },
                cursors, xUnit,
            )
        }
        if (series.isNotEmpty() && measureMask != 0 && (kind == PlotKind.AC || kind == PlotKind.TRAN && !spectral)) {
            val waves = Measure.fromMask(measureMask)
            val bode = BodeMeasure.fromMask(measureMask)
            // What each run measures, and how it reads.
            val columns = if (kind == PlotKind.AC) bode.map { it.short } else waves.map { it.short }
            fun texts(s: Series, values: List<Double?>) =
                if (kind == PlotKind.AC) bode.mapIndexed { i, m -> m.text(values[i]) } else waves.mapIndexed { i, m -> m.text(values[i], s.vector.quantity.unit) }
            val all = series + earlier
            val figures = remember(all.map { it.vector }, from, to, measureMask) {
                all.associate { s ->
                    s.vector to if (kind == PlotKind.AC) {
                        val stats = BodeStats.of(xs(s.plot), s.vector, from, to)
                        bode.map { stats?.get(it) }
                    } else {
                        val stats = WaveStats.of(xs(s.plot), s.vector.real, from, to)
                        waves.map { stats?.get(it) }
                    }
                }
            }
            val rows = listed.flatMap { s ->
                val own = Triple(s.color, s.label, texts(s, figures.getValue(s.vector)))
                if (!spread || s.kept) return@flatMap listOf(own)
                val runs = runsOf(s).map { figures.getValue(it.vector) }
                listOf(
                    own,
                    Triple(null, "lowest", texts(s, columns.indices.map { i -> runs.mapNotNull { it[i] }.minOrNull() })),
                    Triple(null, "highest", texts(s, columns.indices.map { i -> runs.mapNotNull { it[i] }.maxOrNull() })),
                )
            }
            FigureTable(
                if (narrowed) "Measured between cursors A and B" else "Measured over the whole ${if (kind == PlotKind.AC) "sweep" else "run"} (place cursors A and B to narrow it)",
                columns, rows,
            )
        }
        if (kind == PlotKind.NOISE) NoiseTable(plots, before)
        if (listed.size > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                listed.take(24).forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(s.color, CircleShape))
                        Spacer(Modifier.width(4.dp))
                        Text(s.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        HorizontalDivider()
        val choices = first.vectors.filterNot { it.isInternal }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            choices.forEach { vector ->
                val index = chosen.indexOfFirst { it.name == vector.name }
                FilterChip(
                    selected = index >= 0,
                    onClick = { onToggle(vector.name) },
                    label = { Text(vector.label) },
                    leadingIcon = if (index >= 0) {
                        { Box(Modifier.size(10.dp).background(traceColor(palette, index, chosen.size, 0), CircleShape)) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/**
 * Picks the x axis: the plot's own scale (time, or the swept source), or any trace, which
 * makes an XY plot of the chosen traces against it. For a transient also frequency.
 */
@Composable
private fun XAxisMenu(
    scaleLabel: String,
    vectors: List<Vector>,
    selected: Vector?,
    spectral: Boolean,
    onSpectrum: (() -> Unit)?,
    onSelect: (Vector?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected != null || spectral,
            onClick = { open = true },
            label = { Text("X: ${if (spectral) "Frequency" else selected?.label ?: scaleLabel}", maxLines = 1) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, Modifier.size(18.dp)) },
            modifier = Modifier.padding(end = 4.dp).semantics { contentDescription = "X axis" },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(scaleLabel) }, onClick = { onSelect(null); open = false })
            onSpectrum?.let { DropdownMenuItem(text = { Text("Frequency (spectrum)") }, onClick = { it(); open = false }) }
            HorizontalDivider()
            vectors.forEach { v ->
                DropdownMenuItem(text = { Text(v.label) }, onClick = { onSelect(v); open = false })
            }
        }
    }
}

private class SpectrumLine(val label: String, val color: Color, val listed: Boolean, val kept: Boolean, val vector: Vector, val spectrum: Spectrum?, val distortion: Distortion?) {
    /** For the CSV file. */
    fun toPlot(): Plot? = spectrum?.let {
        Plot(label, "Spectrum", PlotKind.OTHER, Vector("frequency", Quantity.FREQUENCY, it.frequency), listOf(Vector("$label (dB)", Quantity.OTHER, it.db)))
    }
}

private fun Cursors.span(): Pair<Double, Double> {
    val a = a
    val b = b
    return if (a != null && b != null) minOf(a, b) to maxOf(a, b) else Double.NEGATIVE_INFINITY to Double.POSITIVE_INFINITY
}

/** Rows of figures with a header, a colored dot and a name in front of each; wide ones scroll sideways. */
@Composable
private fun FigureTable(caption: String, headers: List<String>, rows: List<Triple<Color?, String, List<String>>>) {
    val style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val cell = textWidth("-888 mHz", style) + 8.dp
    val name = textWidth("MMMMMMMMMM", style)
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
            Text(caption, style = MaterialTheme.typography.labelMedium, color = muted)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Column {
                    Row {
                        Spacer(Modifier.width(name + 18.dp))
                        headers.forEach { HeaderCell(it, cell, style, muted) }
                    }
                    rows.forEach { (color, label, figures) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).background(color ?: Color.Transparent, CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(label, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(name))
                            figures.forEach { ValueCell(it, cell, style) }
                        }
                    }
                }
            }
        }
    }
}

private fun percent(part: Double): String = when {
    part.isNaN() -> "—"
    part >= 0.1 -> "%.1f %%".format(part * 100)
    part >= 0.0001 -> "%.2f %%".format(part * 100)
    else -> "<0.01 %"
}

/** The fundamental of each plotted waveform and how much its harmonics distort it. */
@Composable
private fun DistortionTable(lines: List<SpectrumLine>, betweenCursors: Boolean) {
    FigureTable(
        if (betweenCursors) "Distortion between the waveform's cursors" else "Distortion of the whole run (set cursors to narrow it)",
        listOf("Freq", "Peak", "THD") + (2..6).map { "H$it" },
        lines.map { line ->
            val d = line.distortion
            Triple(
                line.color, line.label,
                if (d == null) {
                    List(8) { "—" }
                } else {
                    listOf(Si.formatFixed(d.frequency, "Hz"), Si.formatFixed(d.level, line.vector.quantity.unit), percent(d.thd)) +
                        d.harmonics.take(5).map(::percent)
                },
            )
        },
    )
}

/** Total noise over the swept range, and the parts that make the most of it. */
@Composable
private fun NoiseTable(plots: List<Plot>, before: Plot?) {
    val totals = plots.mapNotNull { plot -> plot.noise?.let { plot.stepLabel to it } }
    if (totals.isEmpty()) return
    val single = totals.singleOrNull()?.second
    if (single != null) {
        FigureTable(
            "Total: ${Si.format(single.output, "V")} rms at the output, ${Si.format(single.input, single.inputUnit)} rms referred to the input" +
                (before?.noise?.let { "\nKept run: ${Si.format(it.output, "V")} and ${Si.format(it.input, it.inputUnit)}" } ?: ""),
            listOf("At output", "Share"),
            // Noise adds up in power.
            single.parts.map { (part, rms) -> Triple(null, part, listOf(Si.formatFixed(rms, "V"), percent(rms * rms / (single.output * single.output)))) },
        )
    } else {
        FigureTable(
            "Total noise, rms",
            listOf("Output", "Input", "Most from"),
            totals.map { (step, t) ->
                Triple(null, step.orEmpty(), listOf(Si.formatFixed(t.output, "V"), Si.formatFixed(t.input, t.inputUnit), t.parts.firstOrNull()?.first ?: "—"))
            },
        )
    }
}

private class ReadoutRow(val label: String, val color: Color, val valueAt: (Double) -> String?) {
    constructor(label: String, color: Color, vector: Vector, x: DoubleArray, ac: Boolean) : this(label, color, { at ->
        if (ac) {
            val mag = interpolate(x, DoubleArray(vector.size) { vector.magnitudeDb(it) }, at)
            val ph = interpolate(x, DoubleArray(vector.size) { vector.phaseDegrees(it) }, at)
            if (mag == null || ph == null) null else "%.2f dB  %.1f°".format(mag, ph)
        } else {
            interpolate(x, vector.real, at)?.let { Si.format(it, vector.quantity.unit, 4) }
        }
    })
}

/** The value as drawn, and how far it spreads over all [runs], the first of which is the nominal one. */
private fun spreadRow(label: String, color: Color, runs: List<Pair<Vector, DoubleArray>>, ac: Boolean): ReadoutRow {
    val unit = if (ac) "dB" else runs.first().first.quantity.unit
    val curves = runs.map { (vector, x) -> x to if (ac) DoubleArray(vector.size) { vector.magnitudeDb(it) } else vector.real }
    fun text(value: Double) = if (ac) "%.2f dB".format(value) else Si.format(value, unit, 4)
    return ReadoutRow(label, color) { at ->
        val values = curves.mapNotNull { (x, y) -> interpolate(x, y, at) }
        if (values.isEmpty()) null else "${text(values.first())} (${text(values.min())} to ${text(values.max())})"
    }
}

@Composable
private fun CursorReadout(rows: List<ReadoutRow>, cursors: Cursors, xUnit: String) {
    val a = cursors.a
    val b = cursors.b
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).heightIn(max = 160.dp)) {
            val header = buildString {
                a?.let { append("A = ${Si.format(it, xUnit)}") }
                b?.let { append("    B = ${Si.format(it, xUnit)}") }
                if (a != null && b != null) {
                    append("    Δ = ${Si.format(b - a, xUnit)}")
                    if (xUnit == "s" && b != a) append("  (1/Δ = ${Si.format(1 / kotlin.math.abs(b - a), "Hz")})")
                }
            }
            Text(header, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            LazyColumn(contentPadding = PaddingValues(top = 4.dp)) {
                items(rows) { row ->
                    fun valueAt(x: Double?): String = if (x == null) "" else row.valueAt(x) ?: "—"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(row.color, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(row.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(valueAt(a), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        if (b != null) {
                            Spacer(Modifier.width(12.dp))
                            Text(valueAt(b), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OperatingPointTable(plots: List<Plot>, before: Plot?, keep: @Composable () -> Unit) {
    val plot = plots.first()
    val sections = remember(plot) {
        val visible = plot.vectors.filterNot { it.isInternal }
        listOf(
            "Node voltages" to visible.filter { it.quantity == Quantity.VOLTAGE },
            "Branch and device currents" to visible.filter { it.quantity == Quantity.CURRENT },
            "Power" to visible.filter { it.quantity == Quantity.POWER },
            "Other" to visible.filter { it.quantity != Quantity.VOLTAGE && it.quantity != Quantity.CURRENT && it.quantity != Quantity.POWER },
        ).filter { it.second.isNotEmpty() }
    }
    SelectionContainer {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            sections.forEachIndexed { i, (title, vectors) ->
                item {
                    if (i == 0) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { keep() }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
                items(vectors, key = { it.name }) { vector ->
                    ListItem(
                        headlineContent = { Text(vector.label, fontFamily = FontFamily.Monospace) },
                        supportingContent = notes(vector, plots, before).takeIf { it.isNotEmpty() }?.let { { Text(it.joinToString("\n")) } },
                        trailingContent = {
                            Text(
                                Si.format(vector.real.firstOrNull() ?: Double.NaN, vector.quantity.unit, 5),
                                style = MaterialTheme.typography.bodyLarge,
                                fontFamily = FontFamily.Monospace,
                            )
                        },
                    )
                }
            }
        }
    }
}

/** What stands under a value of the operating point: how far it spreads, and what it was in the kept run. */
private fun notes(vector: Vector, plots: List<Plot>, before: Plot?): List<String> {
    fun text(value: Double) = Si.format(value, vector.quantity.unit, 5)
    fun of(plot: Plot) = plot.vectors.firstOrNull { it.name == vector.name }?.real?.firstOrNull()
    val all = plots.mapNotNull(::of)
    return listOfNotNull(
        if (plots.size < 2) null else "${text(all.min())} to ${text(all.max())} in ${plots.size} runs",
        before?.let(::of)?.let { was ->
            val now = of(plots.first())
            if (now == null || text(now) == text(was)) "Same as in the kept run" else "Was ${text(was)}, ${if (now > was) "+" else "−"}${text(kotlin.math.abs(now - was))}"
        },
    )
}

/** Keeps the run on show, to lay the next ones over it. */
@Composable
private fun KeepButton(any: Boolean, thisOne: Boolean, onKeep: (Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconToggleButton(checked = any, onCheckedChange = { if (any) open = true else onKeep(true) }) {
            Icon(if (any) Icons.Filled.PushPin else Icons.Outlined.PushPin, contentDescription = if (any) "A run is kept" else "Keep this run to compare")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (!thisOne) DropdownMenuItem(text = { Text("Keep this run instead") }, onClick = { onKeep(true); open = false })
            DropdownMenuItem(text = { Text("Let go of the kept run") }, onClick = { onKeep(false); open = false })
        }
    }
}

@Composable
private fun LogView(result: SimulationResult) {
    val lines = remember(result) { result.log.filter { it.text.isNotBlank() } }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxSize()) {
        SelectionContainer {
            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                item {
                    Text(
                        "Finished in ${result.elapsedMs} ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(lines) { line ->
                    Text(
                        line.text,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = if (line.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** CSV of every vector in [plots] (one block per .step), complex values as magnitude and phase. */
fun plotsToCsv(plots: List<Plot>): String = buildString {
    plots.forEach { plot ->
        plot.stepLabel?.let { appendLine("# step $it") }
        val columns = listOfNotNull(plot.scale) + plot.vectors
        appendLine(columns.joinToString(",") { v -> if (v.isComplex) "${v.name} (dB),${v.name} (deg)" else v.name })
        val rows = columns.maxOfOrNull { it.size } ?: 0
        for (i in 0 until rows) {
            appendLine(
                columns.joinToString(",") { v ->
                    when {
                        i >= v.size -> if (v.isComplex) "," else ""
                        v.isComplex -> "${v.magnitudeDb(i)},${v.phaseDegrees(i)}"
                        else -> v.real[i].toString()
                    }
                },
            )
        }
        appendLine()
    }
}
