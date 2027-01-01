package io.github.l0gic0l.pepperjack.ui.home

import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChangeHistory
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ElectricalServices
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.Schema
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SettingsInputComponent
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.l0gic0l.pepperjack.AppContainer
import io.github.l0gic0l.pepperjack.data.ExampleCategory
import io.github.l0gic0l.pepperjack.data.Examples
import io.github.l0gic0l.pepperjack.model.Circuit
import io.github.l0gic0l.pepperjack.model.CircuitKind
import io.github.l0gic0l.pepperjack.sim.Power
import io.github.l0gic0l.pepperjack.spice.Netlister
import io.github.l0gic0l.pepperjack.ui.adaptive.LocalScreenSettled
import io.github.l0gic0l.pepperjack.ui.adaptive.currentFold
import io.github.l0gic0l.pepperjack.ui.adaptive.splitAt
import io.github.l0gic0l.pepperjack.ui.common.importNetlist
import io.github.l0gic0l.pepperjack.ui.common.writeText
import io.github.l0gic0l.pepperjack.ui.components.SearchField
import io.github.l0gic0l.pepperjack.ui.expressive.Badge
import io.github.l0gic0l.pepperjack.ui.expressive.EmptyNotice
import io.github.l0gic0l.pepperjack.ui.expressive.ShapeBadge
import io.github.l0gic0l.pepperjack.ui.expressive.StackRow
import io.github.l0gic0l.pepperjack.ui.expressive.arriving
import io.github.l0gic0l.pepperjack.ui.motion.pressScale
import io.github.l0gic0l.pepperjack.ui.schematic.drawSchematicPreview
import io.github.l0gic0l.pepperjack.ui.theme.LocalCircuitColors
import io.github.l0gic0l.pepperjack.ui.theme.corner
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CircuitsScreen(container: AppContainer, onOpenCircuit: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val circuits by container.circuits.circuits.collectAsStateWithLifecycle()
    var showNewSheet by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Circuit?>(null) }
    var deleting by remember { mutableStateOf<Circuit?>(null) }
    var exporting by remember { mutableStateOf<Circuit?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    LaunchedEffect(Unit) { container.circuits.refresh() }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            importNetlist(context, container, uri)
                .onSuccess(onOpenCircuit)
                .onFailure { Toast.makeText(context, it.message ?: "Import failed", Toast.LENGTH_LONG).show() }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val circuit = exporting
        exporting = null
        if (uri != null && circuit != null) scope.launch {
            runCatching { writeText(context, uri, netlistText(circuit)) }
                .onSuccess { Toast.makeText(context, "Netlist exported", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, it.message ?: "Export failed", Toast.LENGTH_LONG).show() }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("Pepperjack", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = "Import netlist")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNewSheet = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("New circuit") },
            )
        },
    ) { padding ->
        if (circuits.isEmpty()) {
            EmptyCircuits(Modifier.padding(padding), onNew = { showNewSheet = true })
        } else {
            CircuitGrid(PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 96.dp)) {
                itemsIndexed(circuits, key = { _, it -> it.id }) { i, circuit ->
                    CircuitCard(
                        modifier = Modifier.animateItem().arriving(i),
                        circuit = circuit,
                        onOpen = { onOpenCircuit(circuit.id) },
                        onRename = { renaming = circuit },
                        onDuplicate = { scope.launch { container.circuits.duplicate(circuit) } },
                        onExport = {
                            exporting = circuit
                            exportLauncher.launch("${circuit.name}.cir")
                        },
                        onDelete = { deleting = circuit },
                    )
                }
            }
        }
    }

    if (showNewSheet) {
        NewCircuitSheet(
            onDismiss = { showNewSheet = false },
            onBlank = { kind ->
                showNewSheet = false
                scope.launch {
                    val name = if (kind == CircuitKind.SCHEMATIC) "Untitled schematic" else "Untitled netlist"
                    onOpenCircuit(container.circuits.create(name, kind).id)
                }
            },
            onImport = {
                showNewSheet = false
                importLauncher.launch(arrayOf("*/*"))
            },
            onExample = { index ->
                showNewSheet = false
                scope.launch { onOpenCircuit(container.circuits.save(Examples.all[index].build()).id) }
            },
        )
    }

    renaming?.let { circuit ->
        RenameDialog(
            initial = circuit.name,
            onDismiss = { renaming = null },
            onConfirm = { name ->
                renaming = null
                scope.launch { container.circuits.save(circuit.copy(name = name)) }
            },
        )
    }

    deleting?.let { circuit ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text("Delete “${circuit.name}”?") },
            text = { Text("This circuit will be permanently removed.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch { container.circuits.delete(circuit.id) }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

/** As many columns as there is room for; on a foldable half open like a book, one on either side of the hinge. */
@Composable
private fun CircuitGrid(padding: PaddingValues, content: LazyGridScope.() -> Unit) {
    val fold = currentFold()
    val settled = LocalScreenSettled.current
    var origin by remember { mutableStateOf<Offset?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { if (settled) origin = it.positionInWindow() }) {
        val (start, end) = splitAt(fold.hinge, origin, vertical = true, constraints.maxWidth)
        val inset = with(LocalDensity.current) { padding.calculateLeftPadding(LocalLayoutDirection.current).roundToPx() }
        val hinge = with(LocalDensity.current) { (end - start).toDp() }
        LazyVerticalGrid(
            columns = if (fold.book) EitherSide(start - inset) else GridCells.Adaptive(minSize = 260.dp),
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(if (fold.book) hinge else 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
    }
}

/** Two columns, the first [first] pixels wide. */
private data class EitherSide(val first: Int) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int) = listOf(first, availableSize - first - spacing)
}

internal fun netlistText(circuit: Circuit): String =
    if (circuit.kind == CircuitKind.SCHEMATIC) Netlister.netlist(Power.unmeasured(circuit)).text else circuit.netlist

@Composable
private fun EmptyCircuits(modifier: Modifier, onNew: () -> Unit) {
    Box(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 72.dp), contentAlignment = Alignment.Center) {
        EmptyNotice(
            Icons.Outlined.DeveloperBoard, "No circuits yet",
            "Draw a schematic, paste a SPICE netlist, or open one of the examples to see ngspice at work.",
            Modifier.widthIn(max = 460.dp),
        ) {
            Button(onClick = onNew, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Start from an example")
            }
        }
    }
}

@Composable
private fun CircuitCard(
    circuit: Circuit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCircuitColors.current
    val press = remember { MutableInteractionSource() }
    Card(
        onClick = onOpen, modifier = modifier.pressScale(press, 0.97f), shape = corner(28.dp), interactionSource = press,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Surface(
            shape = corner(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp).height(148.dp),
        ) {
            if (circuit.kind == CircuitKind.SCHEMATIC && circuit.schematic.parts.isNotEmpty()) {
                Canvas(Modifier.fillMaxSize().padding(8.dp)) { drawSchematicPreview(circuit.schematic, colors, null) }
            } else if (circuit.kind == CircuitKind.NETLIST) {
                Text(
                    circuit.netlist.lineSequence().take(8).joinToString("\n"),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.padding(12.dp),
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Schema, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
            Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                Text(circuit.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val kind = if (circuit.kind == CircuitKind.SCHEMATIC) {
                    "Schematic · ${circuit.schematic.parts.size} parts"
                } else {
                    "Netlist · ${circuit.netlist.lines().size} lines"
                }
                Text(
                    "$kind · ${DateUtils.getRelativeTimeSpanString(circuit.modifiedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "More options") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        onClick = { menu = false; onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = { menu = false; onDuplicate() },
                    )
                    DropdownMenuItem(
                        text = { Text("Export netlist") },
                        leadingIcon = { Icon(Icons.Outlined.IosShare, null) },
                        onClick = { menu = false; onExport() },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
}

/** Test tag of the new-circuit sheet's list (blank circuits, import, examples). */
const val NEW_CIRCUIT_LIST = "new-circuit-list"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewCircuitSheet(
    onDismiss: () -> Unit,
    onBlank: (CircuitKind) -> Unit,
    onImport: () -> Unit,
    onExample: (Int) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<ExampleCategory?>(null) }
    var liveOnly by rememberSaveable { mutableStateOf(false) }
    val matches = remember(query, category, liveOnly) {
        val words = query.trim().lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        Examples.all.withIndex().filter { (_, e) ->
            (category == null || e.category == category) && (!liveOnly || e.live) &&
                words.all { w -> w in e.title.lowercase() || w in e.summary.lowercase() || w in e.category.title.lowercase() }
        }
    }
    // One step from the sheet's own colour, so that the rows stand out on it.
    val rowColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.testTag(NEW_CIRCUIT_LIST)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    StackRow(
                        0, 3, title = { Text("Blank schematic") }, modifier = Modifier.arriving(0), color = rowColor, subtitle = { Text("Place parts and wires") },
                        leading = { SheetBadge(Icons.Outlined.Schema, strong = true) }, onClick = { onBlank(CircuitKind.SCHEMATIC) },
                    )
                    StackRow(
                        1, 3, title = { Text("Blank netlist") }, modifier = Modifier.arriving(1), color = rowColor, subtitle = { Text("Type or paste SPICE directly") },
                        leading = { SheetBadge(Icons.AutoMirrored.Outlined.Notes, strong = true) }, onClick = { onBlank(CircuitKind.NETLIST) },
                    )
                    StackRow(
                        2, 3, title = { Text("Import a file") }, modifier = Modifier.arriving(2), color = rowColor,
                        subtitle = { Text("LTspice .asc schematics, or .cir, .net, .sp and .spice netlists") },
                        leading = { SheetBadge(Icons.Outlined.UploadFile, strong = true) }, onClick = onImport,
                    )
                }
                Text(
                    "Examples · ${Examples.all.size}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 32.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                )
                SearchField(query, "Search examples, e.g. op-amp, 555", { query = it }, Modifier.padding(horizontal = 16.dp), container = rowColor)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = liveOnly,
                        onClick = { liveOnly = !liveOnly },
                        label = { Text("Live") },
                        leadingIcon = { Icon(Icons.Outlined.Bolt, null, Modifier.size(18.dp)) },
                    )
                    FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") })
                    ExampleCategory.entries.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = if (category == c) null else c },
                            label = { Text(c.title) },
                        )
                    }
                }
            }
            if (matches.isEmpty()) {
                item {
                    Text(
                        "No examples match.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            matches.groupBy { it.value.category }.forEach { (group, examples) ->
                item(key = "header-${group.name}") {
                    Text(
                        group.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 32.dp, top = 14.dp, bottom = 6.dp).animateItem(),
                    )
                }
                itemsIndexed(examples, key = { _, it -> it.index }) { i, (index, example) ->
                    StackRow(
                        i, examples.size, title = { Text(example.title) }, color = rowColor,
                        modifier = Modifier.animateItem().padding(start = 16.dp, end = 16.dp, bottom = 2.dp),
                        subtitle = { Text(example.summary) },
                        leading = { SheetBadge(example.category.icon()) },
                        trailing = if (example.live) ({ LiveMark() }) else null,
                        onClick = { onExample(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetBadge(icon: ImageVector, strong: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    ShapeBadge(
        icon, if (strong) Badge.COOKIE else Badge.PUFFY,
        if (strong) colors.primary else colors.primaryContainer, if (strong) colors.onPrimary else colors.onPrimaryContainer, size = 40.dp,
    )
}

/** Marks an example made for live mode. */
@Composable
private fun LiveMark() {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Bolt, null, Modifier.size(14.dp))
            Text("Live", style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun ExampleCategory.icon(): ImageVector = when (this) {
    ExampleCategory.BASICS -> Icons.Outlined.School
    ExampleCategory.FILTERS -> Icons.Outlined.GraphicEq
    ExampleCategory.DIODES -> Icons.Outlined.ElectricalServices
    ExampleCategory.TRANSISTORS -> Icons.Outlined.SettingsInputComponent
    ExampleCategory.OPAMPS -> Icons.Outlined.ChangeHistory
    ExampleCategory.OSCILLATORS -> Icons.Outlined.Waves
    ExampleCategory.POWER -> Icons.Outlined.Power
    ExampleCategory.DIGITAL -> Icons.Outlined.Memory
    ExampleCategory.INSTRUMENTATION -> Icons.Outlined.Speed
    ExampleCategory.NETLISTS -> Icons.Outlined.Code
}

@Composable
internal fun RenameDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename circuit") },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Name") })
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name.trim()) }) { Text("Rename") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
