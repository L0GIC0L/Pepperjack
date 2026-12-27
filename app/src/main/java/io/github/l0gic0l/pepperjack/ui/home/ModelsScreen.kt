package io.github.l0gic0l.pepperjack.ui.home

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.l0gic0l.pepperjack.AppContainer
import io.github.l0gic0l.pepperjack.data.LibraryFile
import io.github.l0gic0l.pepperjack.spice.ModelFamily
import io.github.l0gic0l.pepperjack.spice.SpiceModels
import io.github.l0gic0l.pepperjack.ui.common.displayName
import io.github.l0gic0l.pepperjack.ui.common.readBytes
import io.github.l0gic0l.pepperjack.ui.expressive.Badge
import io.github.l0gic0l.pepperjack.ui.expressive.ShapeBadge
import io.github.l0gic0l.pepperjack.ui.expressive.StackRow
import io.github.l0gic0l.pepperjack.ui.expressive.TitledCard
import io.github.l0gic0l.pepperjack.ui.expressive.arriving
import io.github.l0gic0l.pepperjack.ui.symbols.SymbolThumbnail
import io.github.l0gic0l.pepperjack.ui.theme.corner
import io.github.l0gic0l.pepperjack.util.Si
import kotlinx.coroutines.launch

/** Opens the symbol editor for an existing symbol, or for a new one made from [subckt] in [file]. */
fun interface SymbolEditorLauncher {
    fun open(symbolId: String?, file: String?, subckt: String?)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ModelsScreen(container: AppContainer, onEditSymbol: SymbolEditorLauncher, onBrowseOnline: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val files by container.library.files.collectAsStateWithLifecycle()
    val symbols by container.symbols.symbols.collectAsStateWithLifecycle()
    var viewing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var openFile by remember { mutableStateOf<LibraryFile?>(null) }

    LaunchedEffect(Unit) {
        container.library.refresh()
        container.symbols.load()
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch {
            var imported = 0
            for (uri in uris) {
                runCatching { container.library.add(displayName(context, uri), readBytes(context, uri)) }
                    .onSuccess { imported++ }
                    .onFailure { Toast.makeText(context, it.message ?: "Import failed", Toast.LENGTH_LONG).show() }
            }
            if (imported > 0) Toast.makeText(context, "Added $imported file(s)", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Model library", fontWeight = FontWeight.Bold) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { importLauncher.launch(arrayOf("*/*")) },
                icon = { Icon(Icons.Outlined.UploadFile, null) },
                text = { Text("Add model files") },
            )
        },
    ) { padding ->
        // The families of built-in models share the width where there is room; everything else takes all of it.
        val whole = StaggeredGridItemSpan.FullLine
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Adaptive(340.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalItemSpacing = 2.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = whole) { VendorModels(onBrowseOnline) }
            if (symbols.isNotEmpty()) {
                item(span = whole) { SectionHeader("Your symbols") }
                itemsIndexed(symbols, key = { _, it -> "symbol-" + it.id }, span = { _, _ -> whole }) { i, symbol ->
                    StackRow(
                        i, symbols.size, modifier = Modifier.animateItem().arriving(i + 1),
                        leading = { SymbolThumbnail(symbol) },
                        title = { Text(symbol.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        subtitle = {
                            Text(
                                listOf(symbol.subckt, symbol.library).filter { it.isNotEmpty() }.distinct().joinToString(" · ") +
                                    " · ${symbol.pins.size} pins",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailing = {
                            IconButton(onClick = { scope.launch { container.symbols.delete(symbol.id) } }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete the ${symbol.title} symbol")
                            }
                        },
                        onClick = { onEditSymbol.open(symbol.id, null, null) },
                    )
                }
            }
            if (files.isNotEmpty()) {
                item(span = whole) { SectionHeader("Your files") }
            }
            itemsIndexed(files, key = { _, it -> "file-" + it.name }, span = { _, _ -> whole }) { i, file ->
                StackRow(
                    i, files.size, modifier = Modifier.animateItem().arriving(i + 1),
                    leading = {
                        ShapeBadge(
                            Icons.Outlined.Description, Badge.PUFFY, MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer, size = 40.dp,
                        )
                    },
                    title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    subtitle = {
                        val models = if (file.models.isEmpty()) "no models found" else file.modelNames.take(6).joinToString()
                        Text(
                            "${Si.format(file.sizeBytes.toDouble(), "B")} · $models",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailing = {
                        IconButton(onClick = { scope.launch { container.library.delete(file.name) } }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Remove ${file.name}")
                        }
                    },
                    onClick = { openFile = file },
                )
            }
            item(span = whole) {
                Column {
                    SectionHeader("Built in")
                    Text(
                        "Models the schematic parts offer, with datasheet-typical parameters. ICs are behavioural " +
                            "macro-models of the datasheet headline figures. Tap one to see its definition.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    )
                }
            }
            val families = ModelFamily.entries.filter { SpiceModels.family(it).isNotEmpty() }
            itemsIndexed(families, key = { _, it -> "family-" + it.name }) { i, family ->
                TitledCard(Icons.Outlined.Memory, family.title, Modifier.padding(bottom = 8.dp).arriving(i + 2)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpiceModels.family(family).forEach { model ->
                            AssistChip(
                                onClick = { viewing = model.name to "* ${model.description}\n${model.text}" },
                                label = { Text(model.name) },
                                shape = corner(12.dp),
                                colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                                border = null,
                            )
                        }
                    }
                }
            }
        }
    }

    openFile?.let { file ->
        ModalBottomSheet(onDismissRequest = { openFile = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
                Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(file.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 2)
                    OutlinedButton(onClick = {
                        scope.launch { viewing = file.name to container.library.read(file.name) }
                    }) { Text("View source") }
                }
                if (file.models.isEmpty()) {
                    Text(
                        "No .model or .subckt definitions were found in this file.",
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                file.models.forEach { model ->
                    ListItem(
                        headlineContent = { Text(model.name, fontFamily = FontFamily.Monospace) },
                        supportingContent = {
                            Text(
                                if (model.isSubckt) "Subcircuit: ${model.pins.joinToString(" ")}" else "${model.type} model",
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingContent = if (model.isSubckt) {
                            {
                                FilledTonalButton(onClick = {
                                    openFile = null
                                    onEditSymbol.open(null, file.name, model.name)
                                }) { Text("Make symbol") }
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    viewing?.let { (title, text) ->
        AlertDialog(
            onDismissRequest = { viewing = null },
            title = { Text(title) },
            text = {
                SelectionContainer {
                    Column(
                        Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        Text(text.take(200_000), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewing = null }) { Text("Close") } },
        )
    }
}

/** What models are for, and the way to the online ones. */
@Composable
private fun VendorModels(onBrowseOnline: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().arriving(0), shape = corner(28.dp), color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShapeBadge(Icons.AutoMirrored.Outlined.LibraryBooks, Badge.COOKIE, colors.primary, colors.onPrimary, size = 44.dp)
                Text("Use vendor models", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp))
            }
            Text(
                "Browse tens of thousands of manufacturer models online, or add .lib, .mod, .sub or .inc " +
                    "files of your own. Type a model's name as a part's model and it is included " +
                    "automatically. Open a file to make a symbol for any of its subcircuits.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = onBrowseOnline, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Outlined.TravelExplore, null, Modifier.size(18.dp))
                Text("Browse online models", Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}
