package io.github.l0gic0l.pepperjack.ui.editor

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.LabelOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.l0gic0l.pepperjack.AppContainer
import io.github.l0gic0l.pepperjack.data.Settings
import io.github.l0gic0l.pepperjack.data.TagDetail
import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.Circuit
import io.github.l0gic0l.pepperjack.model.CircuitKind
import io.github.l0gic0l.pepperjack.model.CustomSymbol
import io.github.l0gic0l.pepperjack.model.GridPoint
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.PartLibrary
import io.github.l0gic0l.pepperjack.model.Probe
import io.github.l0gic0l.pepperjack.model.ProbeType
import io.github.l0gic0l.pepperjack.model.isLcd
import io.github.l0gic0l.pepperjack.model.isMeter
import io.github.l0gic0l.pepperjack.sim.Plot
import io.github.l0gic0l.pepperjack.sim.PlotKind
import io.github.l0gic0l.pepperjack.sim.Power
import io.github.l0gic0l.pepperjack.spice.LtspiceWriter
import io.github.l0gic0l.pepperjack.spice.NetlistResult
import io.github.l0gic0l.pepperjack.spice.Netlister
import io.github.l0gic0l.pepperjack.spice.Variations
import io.github.l0gic0l.pepperjack.ui.common.fileName
import io.github.l0gic0l.pepperjack.ui.common.shareIntent
import io.github.l0gic0l.pepperjack.ui.common.sharedFile
import io.github.l0gic0l.pepperjack.ui.common.writeText
import io.github.l0gic0l.pepperjack.ui.expressive.TabPages
import io.github.l0gic0l.pepperjack.ui.live.LiveAnimator
import io.github.l0gic0l.pepperjack.ui.live.LiveControls
import io.github.l0gic0l.pepperjack.ui.live.LiveKnob
import io.github.l0gic0l.pepperjack.ui.live.LiveOverlay
import io.github.l0gic0l.pepperjack.ui.live.LivePanel
import io.github.l0gic0l.pepperjack.ui.live.LivePanelState
import io.github.l0gic0l.pepperjack.ui.live.MeterModeControl
import io.github.l0gic0l.pepperjack.ui.live.PotControl
import io.github.l0gic0l.pepperjack.ui.live.ProbeResultTags
import io.github.l0gic0l.pepperjack.ui.live.ScopeHistory
import io.github.l0gic0l.pepperjack.ui.live.ValueKnob
import io.github.l0gic0l.pepperjack.ui.live.controlParts
import io.github.l0gic0l.pepperjack.ui.motion.dropping
import io.github.l0gic0l.pepperjack.ui.results.ResultsPane
import io.github.l0gic0l.pepperjack.ui.results.plotsToCsv
import io.github.l0gic0l.pepperjack.ui.results.traceColor
import io.github.l0gic0l.pepperjack.ui.schematic.SchematicCanvas
import io.github.l0gic0l.pepperjack.ui.schematic.SchematicViewport
import io.github.l0gic0l.pepperjack.ui.schematic.schematicPicture
import io.github.l0gic0l.pepperjack.ui.theme.LocalCircuitColors
import io.github.l0gic0l.pepperjack.ui.theme.corner
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

private enum class EditorSheet { PARTS, ANALYSIS, DIRECTIVES, RENAME }
private enum class Pane(val label: String) { SCHEMATIC("Schematic"), NETLIST("Netlist"), RESULTS("Results"), LIVE("Live") }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditorScreen(
    container: AppContainer,
    settings: Settings,
    circuitId: String,
    onBack: () -> Unit,
    onBrowseModels: (partKind: String) -> Unit,
) {
    val viewModel: EditorViewModel = viewModel(key = circuitId) { EditorViewModel(container, circuitId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val circuit = state.circuit

    if (!state.loaded || circuit == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (!state.loaded) LoadingIndicator(Modifier.size(64.dp)) else TextButton(onClick = onBack) { Text("Circuit not found — go back") }
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val viewport = remember { SchematicViewport() }
    var sheet by remember { mutableStateOf<EditorSheet?>(null) }
    val isSchematic = circuit.kind == CircuitKind.SCHEMATIC
    var compactPane by rememberSaveable { mutableStateOf(if (isSchematic) Pane.SCHEMATIC else Pane.NETLIST) }
    var editorPane by rememberSaveable { mutableStateOf(if (isSchematic) Pane.SCHEMATIC else Pane.NETLIST) }
    val layout = currentPaneLayout()
    // With two panes, the second is the live panel's while live; Results is a tab away.
    var sidePane by rememberSaveable { mutableStateOf(Pane.LIVE) }
    val showLive = state.live && isSchematic
    // The playback and the scope's history are shared by the sheet's overlay and the live panel.
    val liveView = state.liveView.takeIf { state.live }
    var lastAnimator by remember { mutableStateOf<LiveAnimator?>(null) }
    val animator = remember(liveView) { liveView?.let { LiveAnimator(it, lastAnimator) } }
    LaunchedEffect(animator) { if (animator != null) lastAnimator = animator }
    val history = remember { ScopeHistory() }
    val livePanel = rememberSaveable(saver = LivePanelState.Saver) { LivePanelState() }
    val controls = remember(circuit.schematic.parts) { controlParts(circuit.schematic) }
    val libraryFiles by container.library.files.collectAsStateWithLifecycle()
    val symbols by container.symbols.symbols.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        container.library.refresh()
        container.symbols.load()
    }
    val libraryIndex = remember(libraryFiles) { container.library.index() }
    val netlist: NetlistResult? = remember(circuit, libraryIndex) { if (isSchematic) Netlister.netlist(circuit, libraryIndex) else null }
    val run = { viewModel.run(settings.dialect) }

    // Only runs started with the Run button jump to the results; live updates stay on the schematic.
    LaunchedEffect(state.runCount, state.resultsRequests) {
        if (state.runCount > 0 || state.resultsRequests > 0) {
            if (layout == PaneLayout.COMPACT) compactPane = Pane.RESULTS else sidePane = Pane.RESULTS
        }
    }
    // Turning live on brings its panel up; a screen rebuilt while live keeps the pane it showed.
    var wasLive by rememberSaveable { mutableStateOf(state.live) }
    LaunchedEffect(state.live) {
        if (state.live && !wasLive) sidePane = Pane.LIVE
        wasLive = state.live
    }
    BackHandler(
        enabled = state.placing != null || state.wireStart != null || state.selectedPartId != null || state.selectedWireId != null ||
            state.hasGroup,
    ) {
        when {
            state.placing != null -> viewModel.stopPlacing()
            state.wireStart != null -> viewModel.cancelWire()
            state.hasGroup -> viewModel.clearGroup()
            else -> viewModel.setTool(state.tool)
        }
    }

    var pendingCsv by remember { mutableStateOf<List<Plot>?>(null) }
    val netlistExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            val text = netlist?.text ?: circuit.netlist
            runCatching { writeText(context, uri, text) }
                .onSuccess { snackbar.showSnackbar("Netlist exported") }
                .onFailure { snackbar.showSnackbar(it.message ?: "Export failed") }
        }
    }
    val csvExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val plots = pendingCsv
        pendingCsv = null
        if (uri != null && plots != null) scope.launch {
            runCatching { writeText(context, uri, plotsToCsv(plots)) }
                .onSuccess { snackbar.showSnackbar("Data exported") }
                .onFailure { snackbar.showSnackbar(it.message ?: "Export failed") }
        }
    }

    val fonts = LocalFontFamilyResolver.current
    fun share(extension: String, type: String, write: (OutputStream) -> Unit) = scope.launch {
        runCatching {
            val uri = sharedFile(context, fileName(circuit.name, extension), write)
            context.startActivity(shareIntent(uri, type, circuit.name))
        }.onFailure { snackbar.showSnackbar(it.message ?: "Could not share the circuit") }
    }
    fun sharePicture() = share("png", "image/png") { out ->
        schematicPicture(circuit.schematic, fonts).asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    fun shareAsc() = scope.launch {
        runCatching { withContext(Dispatchers.Default) { LtspiceWriter.write(circuit, libraryIndex) } }
            .onSuccess { written ->
                if (written.warnings.isNotEmpty()) Toast.makeText(context, written.warnings.joinToString(" "), Toast.LENGTH_LONG).show()
                share("asc", "application/octet-stream") { it.write(written.bytes) }
            }
            .onFailure { snackbar.showSnackbar(it.message ?: "Could not share the circuit") }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.flush()
                        onBack()
                    }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                },
                title = {
                    Column(Modifier.clickable(onClickLabel = "Rename") { sheet = EditorSheet.RENAME }) {
                        if (layout == PaneLayout.COMPACT) {
                            // Beside four buttons a phone has room for a dozen letters a line: two
                            // smaller lines read a long name whole. The dialect is in the simulation settings.
                            Text(circuit.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        } else {
                            Text(circuit.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                (circuit.dialect ?: settings.dialect).label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    IconToggleButton(
                        checked = state.live,
                        onCheckedChange = { viewModel.setLive(it, settings.dialect) },
                        colors = IconButtonDefaults.iconToggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                    ) {
                        Icon(Icons.Outlined.Bolt, contentDescription = if (state.live) "Stop live simulation" else "Live simulation")
                    }
                    IconButton(onClick = { sheet = EditorSheet.ANALYSIS }) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Simulation settings")
                    }
                    AnimatedContent(state.running, transitionSpec = { scaleIn(initialScale = 0.6f) + fadeIn() togetherWith scaleOut(targetScale = 0.6f) + fadeOut() }, label = "run") { running ->
                        if (running) {
                            FilledTonalIconButton(onClick = viewModel::stop, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Outlined.Stop, contentDescription = "Stop simulation") }
                        } else {
                            FilledIconButton(onClick = run, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Outlined.PlayArrow, contentDescription = "Run simulation") }
                        }
                    }
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "More options") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (isSchematic) {
                                DropdownMenuItem(
                                    text = { Text("SPICE directives") },
                                    leadingIcon = { Icon(Icons.Outlined.DataObject, null) },
                                    onClick = { menu = false; sheet = EditorSheet.DIRECTIVES },
                                )
                                DropdownMenuItem(
                                    text = { Text("Fit to screen") },
                                    leadingIcon = { Icon(Icons.Outlined.CenterFocusStrong, null) },
                                    onClick = { menu = false; viewport.requestFit() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share as a picture") },
                                    leadingIcon = { Icon(Icons.Outlined.Image, null) },
                                    enabled = circuit.schematic.parts.isNotEmpty(),
                                    onClick = { menu = false; sharePicture() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share for LTspice") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                    enabled = circuit.schematic.parts.isNotEmpty(),
                                    onClick = { menu = false; shareAsc() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Export netlist") },
                                leadingIcon = { Icon(Icons.Outlined.IosShare, null) },
                                onClick = { menu = false; netlistExport.launch("${circuit.name}.cir") },
                            )
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                onClick = { menu = false; sheet = EditorSheet.RENAME },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        val probeColors = rememberProbeColors(circuit, netlist, state)
        // Docked under the sheet up to the height given, or filling a pane of its own (null).
        val live: @Composable (Dp?) -> Unit = { dockLimit ->
            LivePanel(
                panel = livePanel,
                animator = animator,
                history = history,
                colors = probeColors,
                onRemove = viewModel::removeProbe,
                running = state.liveRunning,
                error = state.liveError,
                mode = state.liveColorMode,
                onMode = viewModel::setLiveColorMode,
                dockLimit = dockLimit,
                controls = if (controls.isEmpty()) {
                    null
                } else {
                    { modifier ->
                        LiveControls(
                            circuit.schematic, controls, animator,
                            onPot = viewModel::setPotPosition,
                            onSwitch = viewModel::toggleSwitch,
                            modifier = modifier,
                            onValue = viewModel::tweakValue,
                        )
                    }
                },
            )
        }
        // The panel's Controls tab is in view, so a selected knob needs no slider of its own.
        val controlsInView = showLive && controls.isNotEmpty() && livePanel.controlsTab &&
            if (layout == PaneLayout.COMPACT) livePanel.open else sidePane == Pane.LIVE
        val editorContent: @Composable (Pane) -> Unit = { pane ->
            when {
                pane == Pane.NETLIST && isSchematic -> NetlistViewer(netlist?.text ?: "", Modifier.fillMaxSize())
                pane == Pane.NETLIST -> NetlistEditor(circuit.netlist, viewModel::setNetlist, Modifier.fillMaxSize())
                else -> SchematicPane(
                    circuit = circuit,
                    state = state,
                    viewport = viewport,
                    showGrid = settings.showGrid,
                    probeColors = probeColors,
                    viewModel = viewModel,
                    symbols = symbols,
                    onSearchParts = { sheet = EditorSheet.PARTS },
                    netlist = netlist,
                    onPlotWire = { viewModel.plotSelectedWire(settings.dialect) },
                    animator = animator,
                    dock = live.takeIf { showLive && layout == PaneLayout.COMPACT },
                    controlsInView = controlsInView,
                    liveHint = settings.liveHint,
                    onHideLiveHint = { scope.launch { container.settings.setLiveHint(false) } },
                    tagDetail = settings.tagDetail,
                    onTagDetail = { scope.launch { container.settings.setTagDetail(it) } },
                )
            }
        }
        val results: @Composable () -> Unit = {
            ResultsPane(
                result = state.result,
                kept = state.kept,
                onKeep = viewModel::keepResult,
                running = state.running,
                progress = progress,
                traces = state.traces,
                onToggleTrace = viewModel::toggleTrace,
                measures = { if (it == PlotKind.AC) circuit.bodeMeasures else circuit.measures },
                onMeasures = viewModel::setMeasures,
                onRun = run,
                onExport = { plots ->
                    pendingCsv = plots
                    csvExport.launch("${circuit.name}-${plots.first().name}.csv")
                },
            )
        }
        AdaptivePanes(
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            editor = {
                if (isSchematic) {
                    Column {
                        PaneTabs(listOf(Pane.SCHEMATIC, Pane.NETLIST), editorPane) { editorPane = it }
                        PanePages(listOf(Pane.SCHEMATIC, Pane.NETLIST), editorPane, Modifier.weight(1f)) { editorContent(it) }
                    }
                } else {
                    editorContent(Pane.NETLIST)
                }
            },
            results = {
                if (showLive) {
                    Column {
                        PaneTabs(listOf(Pane.LIVE, Pane.RESULTS), sidePane) { sidePane = it }
                        PanePages(listOf(Pane.LIVE, Pane.RESULTS), sidePane, Modifier.weight(1f)) { if (it == Pane.LIVE) live(null) else results() }
                    }
                } else {
                    results()
                }
            },
            compact = {
                val panes = if (isSchematic) listOf(Pane.SCHEMATIC, Pane.NETLIST, Pane.RESULTS) else listOf(Pane.NETLIST, Pane.RESULTS)
                Column {
                    PaneTabs(panes, compactPane) { compactPane = it }
                    PanePages(panes, compactPane, Modifier.weight(1f)) { if (it == Pane.RESULTS) results() else editorContent(it) }
                }
            },
        )
    }

    when (sheet) {
        EditorSheet.PARTS -> PartPickerSheet(symbols, onDismiss = { sheet = null }) { choice ->
            sheet = null
            if (layout == PaneLayout.COMPACT) compactPane = Pane.SCHEMATIC else editorPane = Pane.SCHEMATIC
            viewModel.startPlacing(choice)
        }
        EditorSheet.ANALYSIS -> AnalysisSheet(
            config = circuit.analysis,
            dialect = circuit.dialect,
            defaultDialect = settings.dialect,
            isSchematic = isSchematic,
            sourceNames = circuit.schematic.parts
                .filter { it.kind == PartKind.VOLTAGE || it.kind == PartKind.CURRENT }
                .map { Netlister.spiceName(it) },
            sweepable = remember(circuit.schematic) { Variations.sweepable(circuit.schematic.parts).map { it.ref to Variations.valueOf(it)!! } },
            ownTolerances = remember(circuit.schematic) { Variations.sweepable(circuit.schematic.parts).filter { it.tolerance.isNotBlank() }.map { it.ref to it.tolerance } },
            probedNet = remember(circuit.schematic) {
                val netlist = Netlister.netlist(circuit.copy(analysis = AnalysisConfig()))
                val lookup = { source: String -> Netlister.probedNet(circuit.schematic, netlist.probeVectors, netlist.pinNets, source) }
                lookup
            },
            onDismiss = { sheet = null },
            onApply = { config, dialect ->
                sheet = null
                viewModel.setAnalysis(config)
                viewModel.setDialect(dialect)
            },
        )
        EditorSheet.DIRECTIVES -> DirectivesSheet(circuit.schematic.directives, onDismiss = { sheet = null }) {
            sheet = null
            viewModel.setDirectives(it)
        }
        EditorSheet.RENAME -> io.github.l0gic0l.pepperjack.ui.home.RenameDialog(
            initial = circuit.name,
            onDismiss = { sheet = null },
            onConfirm = {
                sheet = null
                viewModel.rename(it)
            },
        )
        null -> Unit
    }

    state.editingPartId?.let { id ->
        circuit.schematic.parts.firstOrNull { it.id == id }?.let { part ->
            PartEditorSheet(
                part,
                libraryFiles.flatMap { it.models },
                onDismiss = { viewModel.openEditor(null) },
                onBrowseOnline = { onBrowseModels(part.kind.name) },
                usualTolerance = Variations.usualTolerance(circuit.analysis, part),
            ) { ref, value, tolerance, rating ->
                viewModel.updatePart(part.id, ref, value, tolerance, rating)
                viewModel.openEditor(null)
            }
        }
    }
}

@Composable
private fun PaneTabs(panes: List<Pane>, selected: Pane, onSelect: (Pane) -> Unit) {
    PrimaryTabRow(selectedTabIndex = panes.indexOf(selected).coerceAtLeast(0)) {
        panes.forEach { pane ->
            Tab(selected = pane == selected, onClick = { onSelect(pane) }, text = { Text(pane.label) })
        }
    }
}

/** The chosen one of [panes]; another comes in from the side its tab is on. */
@Composable
private fun PanePages(panes: List<Pane>, selected: Pane, modifier: Modifier, content: @Composable (Pane) -> Unit) =
    TabPages(panes.indexOf(selected).coerceAtLeast(0), modifier.clipToBounds()) { content(panes[it]) }

@Composable
private fun SchematicPane(
    circuit: Circuit,
    state: EditorState,
    viewport: SchematicViewport,
    showGrid: Boolean,
    probeColors: Map<Probe, Color>,
    viewModel: EditorViewModel,
    symbols: List<CustomSymbol>,
    onSearchParts: () -> Unit,
    netlist: NetlistResult?,
    onPlotWire: () -> Unit,
    animator: LiveAnimator?,
    /** The live panel, docked under the sheet with its content up to the height given; null when it is elsewhere or not live. */
    dock: (@Composable (Dp?) -> Unit)?,
    controlsInView: Boolean,
    liveHint: Boolean,
    onHideLiveHint: () -> Unit,
    tagDetail: TagDetail,
    onTagDetail: (TagDetail) -> Unit,
) {
    // Relays pulled in at the playback time; the sheet redraws only when one changes.
    val energized by remember(animator) {
        derivedStateOf { animator?.let { it.frame; it.view.energizedAt(it.position) } ?: emptySet() }
    }
    var trayOpen by rememberSaveable { mutableStateOf(false) }
    var draggingPart by remember { mutableStateOf(false) }
    var canvasCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var trayCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var dragIn by remember { mutableStateOf<Pair<PartChoice, Offset>?>(null) }
    // A part dragged in from the tray sits a little above the finger, so it stays in sight.
    val lift = with(LocalDensity.current) { 40.dp.toPx() }

    fun gridAt(window: Offset): GridPoint? {
        val canvas = canvasCoordinates?.takeIf { it.isAttached } ?: return null
        if (trayCoordinates?.takeIf { it.isAttached }?.boundsInWindow()?.contains(window) == true) return null
        val local = canvas.windowToLocal(window) - Offset(0f, lift)
        if (local.x < 0 || local.y < 0 || local.x > canvas.size.width || local.y > canvas.size.height) return null
        val g = viewport.transform.toGrid(local)
        return GridPoint(g.x.roundToInt(), g.y.roundToInt())
    }
    val dragHandler = remember {
        object : PartDragHandler {
            override fun start(choice: PartChoice, window: Offset) {
                viewModel.stopPlacing()
                dragIn = choice to window
            }

            override fun move(window: Offset) {
                dragIn = dragIn?.copy(second = window)
            }

            override fun drop(window: Offset) {
                val choice = dragIn?.first
                dragIn = null
                val point = gridAt(window)
                if (choice != null && point != null) viewModel.dropPart(choice, point)
            }

            override fun cancel() {
                dragIn = null
            }
        }
    }
    BackHandler(enabled = trayOpen && state.placing == null && state.selectedPartId == null && state.selectedWireId == null) {
        trayOpen = false
    }
    val dropGhost = dragIn?.let { (choice, window) ->
        gridAt(window)?.let { p ->
            Part(-1, choice.kind, "", p.x, p.y, value = choice.symbol?.params ?: PartLibrary[choice.kind].defaultValue, symbol = choice.symbol)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val paneHeight = maxHeight
        val paneWidth = maxWidth
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SchematicCanvas(
                    schematic = circuit.schematic,
                    state = state,
                    viewport = viewport,
                    showGrid = showGrid,
                    probeColors = probeColors,
                    onTap = viewModel::tap,
                    onDoubleTap = { viewModel.openEditor(it.id) },
                    onDragPart = { viewModel.select(it.id) },
                    onMovePart = viewModel::movePart,
                    onDrawWire = viewModel::addWire,
                    modifier = Modifier.fillMaxSize().onGloballyPositioned { canvasCoordinates = it },
                    dropGhost = dropGhost,
                    onPartDragging = { draggingPart = it },
                    onSelectArea = viewModel::selectArea,
                    onMoveGroup = viewModel::moveGroup,
                    fitClearBottom = 72.dp,
                    energized = energized,
                    overloaded = remember(state.result) { Power.worst(state.result?.plots.orEmpty()).mapTo(HashSet()) { it.first.partId } },
                )
                if (animator != null) {
                    LiveOverlay(
                        animator, circuit.schematic, viewport, state.liveColorMode, state.inspectWireId, Modifier.fillMaxSize(), probeColors,
                        tagDetail, state.selectedPartId,
                    )
                } else {
                    ProbeResultTags(circuit.schematic, state.result, netlist, viewport, probeColors, Modifier.fillMaxSize(), tagDetail, state.selectedPartId)
                }
                val selected = state.selectedPart
                if (selected != null && state.placing == null && !draggingPart && dragIn == null) {
                    key(selected.id) {
                        FloatingPartToolbar(
                            part = selected,
                            viewport = viewport,
                            probed = circuit.schematic.probes.any { it.type == ProbeType.CURRENT && it.partId == selected.id },
                            canProbe = Netlister.canProbeCurrent(selected),
                            onEdit = { viewModel.openEditor(selected.id) },
                            onRotate = viewModel::rotateSelected,
                            onMirror = viewModel::mirrorSelected,
                            onDuplicate = viewModel::duplicateSelected,
                            onProbe = { viewModel.toggleCurrentProbe(selected.id) },
                            onDelete = viewModel::deleteSelected,
                            modifier = Modifier.dropping(-(12.dp)),
                        )
                    }
                }
                val place = Modifier.align(Alignment.TopCenter).padding(top = 12.dp, start = 12.dp, end = 12.dp)
                // Every bar drops into place as it takes over from the last one.
                val bar = listOf(state.placing != null, state.hasGroup, state.selectedWireId != null, state.tool)
                val topBar = key(bar) { place.dropping() }
                when {
                    state.placing != null -> PlacingBar(
                        state.placingSymbol?.title ?: PartLibrary[state.placing].title,
                        onRotate = viewModel::rotatePlacing,
                        onMirror = viewModel::mirrorPlacing,
                        onDone = viewModel::stopPlacing,
                        modifier = topBar,
                    )
                    state.hasGroup -> {
                        val parts = state.group.size
                        val wires = state.groupWires.size
                        SelectionBar(
                            listOfNotNull(
                                "$parts part${if (parts == 1) "" else "s"}".takeIf { parts > 0 },
                                "$wires wire${if (wires == 1) "" else "s"}".takeIf { wires > 0 },
                            ).joinToString(", ") + " · drag to move",
                            listOf(
                                BarAction(Icons.AutoMirrored.Outlined.RotateRight, "Rotate the selection", viewModel::rotateGroup),
                                BarAction(Icons.Outlined.ContentCopy, "Duplicate the selection", viewModel::duplicateGroup),
                                BarAction(Icons.Outlined.Delete, "Delete the selection", viewModel::deleteGroup),
                            ),
                            topBar,
                            onClose = viewModel::clearGroup,
                        )
                    }
                    selected != null || dragIn != null -> Unit
                    state.selectedWireId != null -> SelectionBar(
                        if (state.live) "Wire · tap Plot to scope it" else "Wire · tap Plot for its waveform",
                        listOf(
                            BarAction(Icons.AutoMirrored.Outlined.ShowChart, "Plot", onPlotWire),
                            BarAction(Icons.Outlined.Delete, "Delete", viewModel::deleteSelected),
                        ),
                        topBar,
                    )
                    state.tool == Tool.AREA -> HintBar("Drag a box around parts to select them, or tap parts one by one", topBar)
                    state.tool == Tool.WIRE -> HintBar(
                        if (state.wireStart == null) "Drag to draw a wire, or tap two points" else "Tap the next point",
                        topBar,
                        if (state.wireStart != null) "Finish" else null,
                        viewModel::cancelWire,
                    )
                    state.tool == Tool.PROBE -> HintBar(
                        "Tap a wire to put a probe there, or a part to probe its current; tap a probe to remove it",
                        topBar,
                    )
                    state.tool == Tool.DELETE -> HintBar("Tap a part or wire to delete it", topBar)
                    // It can be hidden, to leave the sheet more room while working it.
                    state.live && circuit.schematic.parts.isNotEmpty() && liveHint -> HintBar(
                        "Live: flip a switch, select a part for its knob or a meter for its mode, tap a wire to read it",
                        topBar,
                        "Got it",
                        onHideLiveHint,
                    )
                    circuit.schematic.parts.isEmpty() -> HintBar("Tap + and drag a part onto the sheet", topBar)
                }
                Column(
                    // Beside a docked panel the sheet is short, so the tools sit closer to its edge.
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (dock != null) 8.dp else 16.dp, start = 8.dp, end = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val wide = Modifier.widthIn(max = 640.dp).fillMaxWidth()
                    if (state.live) {
                        selected?.let { part ->
                            when {
                                // The Controls tab has every knob; the slider here is for when it is out of view.
                                part.kind == PartKind.POT -> if (!controlsInView) PotControl(part, onPosition = { viewModel.setPotPosition(part.id, it) })
                                part.kind.isMeter ->
                                    MeterModeControl(part, onMode = { viewModel.setMeterMode(part.id, it) })
                                LiveKnob.of(part) != null -> ValueKnob(part, onValue = { value, first -> viewModel.tweakValue(part.id, value, first) })
                            }
                        }
                    }
                    // Probe tags: compact, full or hidden, for the whole sheet; a selected probe shows all of its readings.
                    val tagged = circuit.schematic.parts.any { it.kind == PartKind.PROBE || (state.live && it.kind.isMeter && !it.kind.isLcd) }
                    if (!trayOpen && tagged && (state.live || state.result != null)) {
                        Row(wide, horizontalArrangement = Arrangement.End) {
                            TagDetailButton(tagDetail, onClick = { onTagDetail(tagDetail.next) })
                        }
                    }
                    AnimatedVisibility(
                        trayOpen,
                        enter = slideInVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 2 } + fadeIn(),
                        exit = slideOutVertically { it / 2 } + fadeOut(tween(120)),
                    ) {
                        PartsTray(
                            symbols = symbols,
                            onPick = viewModel::startPlacing,
                            drag = dragHandler,
                            onSearch = onSearchParts,
                            onClose = { trayOpen = false },
                            modifier = wide.onGloballyPositioned { trayCoordinates = it },
                        )
                    }
                    EditorToolbar(
                        tool = state.tool,
                        canUndo = state.canUndo,
                        canRedo = state.canRedo,
                        onTool = viewModel::setTool,
                        onParts = { trayOpen = !trayOpen },
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        // All of it in view on a narrow phone, rather than scrolled off the edge.
                        buttonSize = toolbarButtonSize(paneWidth - 16.dp),
                    )
                }
            }
            // The sheet keeps at least 200 dp; the panel's bar and tabs take about 100 of the rest.
            dock?.invoke((paneHeight - 300.dp).coerceAtLeast(0.dp))
        }
    }
}

/** Probe markers take the color of their trace in the results, matching LTspice's behaviour. */
@Composable
private fun rememberProbeColors(circuit: Circuit, netlist: NetlistResult?, state: EditorState): Map<Probe, Color> {
    val palette = LocalCircuitColors.current.traces
    val outline = MaterialTheme.colorScheme.outline
    val probes = circuit.schematic.allProbes
    return remember(probes, netlist, state.result, state.traces, palette, state.live) {
        // While live, the scope draws every probe, so each gets its own colour there and on the sheet.
        if (state.live) return@remember probes.mapIndexed { i, p -> p to palette[i % palette.size] }.toMap()
        val probes = netlist?.probeVectors.orEmpty()
        val result = state.result
        val plot = result?.plots?.firstOrNull { it.kind != PlotKind.OP }
        if (plot == null) {
            probes.mapIndexed { i, p -> p.probe to palette[i % palette.size] }.toMap()
        } else {
            val selected = state.traces[plot.kind].orEmpty()
            val ordered = plot.vectors.filter { it.name in selected }
            probes.associate { p ->
                val index = ordered.indexOfFirst { it.name == p.vector }
                p.probe to if (index >= 0) traceColor(palette, index, ordered.size, 0) else outline
            }
        }
    }
}

/** Steps the probe tags on the sheet through compact, full and hidden. */
@Composable
private fun TagDetailButton(detail: TagDetail, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = corner(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shadowElevation = 3.dp,
        modifier = Modifier.semantics { contentDescription = "Probe tags: ${detail.label}. Tap for ${detail.next.label.lowercase()}." },
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (detail == TagDetail.OFF) Icons.Outlined.LabelOff else Icons.AutoMirrored.Outlined.Label,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Tags: ${detail.label}", style = MaterialTheme.typography.labelLarge)
        }
    }
}
