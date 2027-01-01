package io.github.l0gic0l.pepperjack.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.l0gic0l.pepperjack.data.LibraryModel
import io.github.l0gic0l.pepperjack.model.AnalysisConfig
import io.github.l0gic0l.pepperjack.model.AnalysisType
import io.github.l0gic0l.pepperjack.model.CustomSymbol
import io.github.l0gic0l.pepperjack.model.ELoadValue
import io.github.l0gic0l.pepperjack.model.LoadMode
import io.github.l0gic0l.pepperjack.model.Part
import io.github.l0gic0l.pepperjack.model.PartCategory
import io.github.l0gic0l.pepperjack.model.PartDef
import io.github.l0gic0l.pepperjack.model.PartKind
import io.github.l0gic0l.pepperjack.model.PartLibrary
import io.github.l0gic0l.pepperjack.model.PotValue
import io.github.l0gic0l.pepperjack.model.ProbeReading
import io.github.l0gic0l.pepperjack.model.ProbeValue
import io.github.l0gic0l.pepperjack.model.Schematic
import io.github.l0gic0l.pepperjack.model.Repeat
import io.github.l0gic0l.pepperjack.model.SWEEP_TEMPERATURE
import io.github.l0gic0l.pepperjack.model.SpiceDialect
import io.github.l0gic0l.pepperjack.model.SwitchValue
import io.github.l0gic0l.pepperjack.model.TransformerValue
import io.github.l0gic0l.pepperjack.model.ValueEditor
import io.github.l0gic0l.pepperjack.model.def
import io.github.l0gic0l.pepperjack.sim.Rating
import io.github.l0gic0l.pepperjack.spice.ModelFamily
import io.github.l0gic0l.pepperjack.spice.SpiceModels
import io.github.l0gic0l.pepperjack.spice.Temperature
import io.github.l0gic0l.pepperjack.spice.Variations
import io.github.l0gic0l.pepperjack.util.Si
import io.github.l0gic0l.pepperjack.ui.expressive.ConnectedChoice
import io.github.l0gic0l.pepperjack.ui.schematic.drawSchematicPreview
import io.github.l0gic0l.pepperjack.ui.theme.LocalCircuitColors
import io.github.l0gic0l.pepperjack.ui.theme.corner
import kotlin.math.roundToInt

/** A part to place: a built-in symbol, or a user-made symbol for a library subcircuit. */
data class PartChoice(val kind: PartKind, val symbol: CustomSymbol? = null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartPickerSheet(symbols: List<CustomSymbol>, onDismiss: () -> Unit, onPick: (PartChoice) -> Unit) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    fun matches(title: String, extra: String = "") = q.isEmpty() || title.lowercase().contains(q) || extra.lowercase().contains(q)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search parts and models") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 96.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PartCategory.entries.forEach { category ->
                val defs = PartLibrary.all.filter { it.category == category }
                    .filter { def -> matches(def.title, def.models.joinToString(" ") { it.name }) }
                val custom = if (category == PartCategory.CUSTOM) symbols.filter { matches(it.title, it.subckt) } else emptyList()
                if (defs.isEmpty() && custom.isEmpty()) return@forEach
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        category.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
                items(defs, key = { it.kind }) { def ->
                    PartTile(def.title, Part(0, def.kind, "", 0, 0, value = def.defaultValue)) { onPick(PartChoice(def.kind)) }
                }
                items(custom, key = { "symbol-" + it.id }) { symbol ->
                    PartTile(symbol.title, Part(0, PartKind.CUSTOM, "", 0, 0, symbol = symbol)) {
                        onPick(PartChoice(PartKind.CUSTOM, symbol))
                    }
                }
            }
            if (q.isEmpty() && symbols.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Make symbols for vendor subcircuits in the Model library; they appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PartTile(title: String, preview: Part, onClick: () -> Unit) {
    val colors = LocalCircuitColors.current
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val sheet = remember(preview) { Schematic(parts = listOf(preview)) }
    Surface(
        onClick = onClick,
        shape = corner(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
            Canvas(Modifier.size(56.dp)) { drawSchematicPreview(sheet, colors, textMeasurer) }
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val suffixes = listOf("p", "n", "u", "m", "k", "Meg")

/** Whether a model from the user's library fits [this] symbol. */
fun PartDef.accepts(model: LibraryModel): Boolean = accepts(model.type, model.pins.size)

/** Whether a model of [type] (a `.model` type, or SUBCKT with [pins] ports) fits [this] symbol. */
fun PartDef.accepts(type: String, pins: Int): Boolean {
    if (type == LibraryModel.SUBCKT) return pins == this.pins.size && editor == ValueEditor.MODEL
    val types = families.flatMap { family ->
        when (family) {
            ModelFamily.DIODE, ModelFamily.SCHOTTKY, ModelFamily.ZENER, ModelFamily.LED -> listOf("D")
            ModelFamily.NPN -> listOf("NPN")
            ModelFamily.PNP -> listOf("PNP")
            ModelFamily.NJF -> listOf("NJF")
            ModelFamily.PJF -> listOf("PJF")
            ModelFamily.NMOS -> listOf("NMOS", "VDMOS")
            ModelFamily.PMOS -> listOf("PMOS", "VDMOS")
            ModelFamily.SWITCH -> listOf("SW")
            else -> emptyList()
        }
    }
    return type in types
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PartEditorSheet(
    part: Part,
    libraryModels: List<LibraryModel>,
    onDismiss: () -> Unit,
    onBrowseOnline: () -> Unit,
    /** The tolerance in percent of all parts of this kind. */
    usualTolerance: String,
    onSave: (ref: String, value: String, tolerance: String, rating: String) -> Unit,
) {
    val def = part.def
    var ref by remember(part.id) { mutableStateOf(part.ref) }
    var value by remember(part.id) { mutableStateOf(part.value.ifBlank { if (def.editor == ValueEditor.MODEL) def.defaultValue else part.value }) }
    var source by remember(part.id) { mutableStateOf(SourceSpec.parse(part.value)) }
    var tolerance by remember(part.id) { mutableStateOf(part.tolerance) }
    var rating by remember(part.id) { mutableStateOf(part.rating) }
    val unit = if (part.kind == PartKind.CURRENT) "A" else "V"

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(def.title, style = MaterialTheme.typography.titleLarge)
            if (part.kind != PartKind.GROUND && part.kind != PartKind.LABEL && part.kind != PartKind.TEXT) {
                OutlinedTextField(
                    value = ref,
                    onValueChange = { ref = it },
                    label = { Text("Reference") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            when (def.editor) {
                ValueEditor.NONE -> Text(
                    when (part.kind) {
                        PartKind.GROUND -> "Ground is SPICE node 0, the reference for every voltage."
                        PartKind.OPAMP -> "Ideal op-amp: open-loop gain of 10⁶, no bandwidth or supply limits."
                        PartKind.AMMETER, PartKind.LCD_AMMETER -> "Measures the current flowing in at the + pin, with zero resistance. " +
                            "The reading shows while live simulating; probe it to plot the current."
                        else -> def.valueHint
                    },
                )
                ValueEditor.SOURCE -> SourceEditor(source, unit) { source = it }
                ValueEditor.MODEL -> ModelPicker(def, value, libraryModels, onBrowseOnline) { value = it }
                ValueEditor.POT -> {
                    val pot = PotValue.parse(value)
                    OutlinedTextField(
                        value = pot.resistance,
                        onValueChange = { value = pot.copy(resistance = it.trim()).format() },
                        label = { Text("Total resistance") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Wiper position: ${(pot.position * 100).roundToInt()}% from pin 1", style = MaterialTheme.typography.bodyMedium)
                    Slider(value = pot.position.toFloat(), onValueChange = { value = pot.copy(position = it.toDouble()).format() })
                }
                ValueEditor.TRANSFORMER -> {
                    val t = TransformerValue.parse(value)
                    NumberField("Primary inductance", t.primary) { value = t.copy(primary = it.trim()).format() }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Primary turns", fmtTurns(t.primaryTurns), Modifier.weight(1f)) { text ->
                            text.toDoubleOrNull()?.takeIf { it > 0 }?.let { value = t.copy(primaryTurns = it).format() }
                        }
                        NumberField("Secondary turns", fmtTurns(t.secondaryTurns), Modifier.weight(1f)) { text ->
                            text.toDoubleOrNull()?.takeIf { it > 0 }?.let { value = t.copy(secondaryTurns = it).format() }
                        }
                    }
                    NumberField("Coupling k (0–1)", t.coupling) { value = t.copy(coupling = it.trim()).format() }
                    Text(
                        "Secondary inductance ${t.secondary()}. Each winding needs a DC path to ground.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ValueEditor.PROBE -> {
                    val readings = ProbeValue.parse(value)
                    Text("Readings", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProbeReading.entries.forEach { r ->
                            FilterChip(
                                selected = r in readings,
                                onClick = { value = ProbeValue.format(if (r in readings) readings - r else readings + r) },
                                label = { Text(r.label) },
                            )
                        }
                    }
                    Text(
                        "While live, the probe shows these beside it: the voltage at its tip, and the current " +
                            "along the wire it sits on (positive to the right or downward, as its arrow shows). Peak to " +
                            "peak, RMS, DC and frequency are over the whole run. Its voltage is also a scope channel " +
                            "and is plotted after a run.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ValueEditor.ELOAD -> ELoadEditor(ELoadValue.parse(value)) { value = it.format() }
                ValueEditor.SPST -> Choice(listOf("open" to "Open", "closed" to "Closed"), if (SwitchValue.isClosed(value)) "closed" else "open") { value = it }
                ValueEditor.SPDT -> Choice(listOf("A" to "COM to A", "B" to "COM to B"), if (SwitchValue.isB(value)) "B" else "A") { value = it }
                ValueEditor.LOGIC -> {
                    NumberField(def.valueLabel, value) { value = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("1.8", "3.3", "5", "12").forEach { v ->
                            FilterChip(selected = value.trim() == v, onClick = { value = v }, label = { Text("$v V") })
                        }
                    }
                    Text(def.valueHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it },
                        label = { Text(def.valueLabel) },
                        supportingText = { Text(def.valueHint) },
                        singleLine = def.editor != ValueEditor.EXPRESSION && def.editor != ValueEditor.NOTE,
                        minLines = if (def.editor == ValueEditor.NOTE) 3 else 1,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = if (def.editor == ValueEditor.EXPRESSION) FontFamily.Monospace else FontFamily.Default,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (part.kind in setOf(PartKind.RESISTOR, PartKind.CAPACITOR, PartKind.INDUCTOR, PartKind.VOLTMETER, PartKind.LCD_VOLTMETER)) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            suffixes.forEach { suffix ->
                                AssistChip(
                                    onClick = { value = value.trimEnd { it.isLetter() } + suffix },
                                    label = { Text(suffix) },
                                )
                            }
                        }
                    }
                }
            }
            val spec = if (def.editor == ValueEditor.SOURCE) source.toSpice() else value
            if (Variations.valueOf(part.copy(value = spec)) != null) ToleranceField(tolerance, usualTolerance) { tolerance = it }
            Rating.of(part.kind)?.let { kind -> RatingField(kind, rating) { rating = it } }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp).navigationBarsPadding(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.size(8.dp))
                Button(onClick = {
                    val newValue = when (def.editor) {
                        ValueEditor.SOURCE -> source.toSpice()
                        ValueEditor.LABEL -> value.trim().ifEmpty { "net" }
                        else -> value
                    }
                    onSave(if (part.kind == PartKind.LABEL) newValue else ref, newValue, tolerance, rating)
                }) { Text("Save") }
            }
        }
    }
}

/** The tolerance of one part, empty for the [usual] one of its kind. */
@Composable
internal fun ToleranceField(value: String, usual: String, onChange: (String) -> Unit) {
    val wrong = value.isNotBlank() && (Variations.percent(value) ?: -1.0) < 0
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text("Tolerance ± %") },
        supportingText = {
            Text(
                if (wrong) "Not a number. ${usual.ifBlank { "0" }} % counts instead."
                else "For runs with tolerances. Leave it empty for ${usual.ifBlank { "0" }} %, as for all parts of this kind.",
            )
        },
        isError = wrong,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** What one part can take, empty when that is not known. */
@Composable
internal fun RatingField(rating: Rating, value: String, onChange: (String) -> Unit) {
    val wrong = value.isNotBlank() && Rating.parse(value) == null
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text("${rating.label} (${rating.unit})") },
        supportingText = {
            Text(
                when {
                    wrong -> "Not a number above zero, such as 0.25 or 1/4. Nothing is checked."
                    rating == Rating.POWER -> "With one, a run warns when the part takes more on average."
                    rating == Rating.VOLTAGE -> "With one, a run warns when the part ever gets more."
                    else -> "With one, a run warns when the part ever carries more."
                },
            )
        },
        isError = wrong,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** An electronic load's settings, as on a bench load's front panel. */
@Composable
private fun ELoadEditor(load: ELoadValue, onChange: (ELoadValue) -> Unit) {
    Choice(LoadMode.entries.map { it.token to it.token }, load.mode.token) { token ->
        onChange(load.copy(mode = LoadMode.entries.first { it.token == token }))
    }
    NumberField("${load.mode.title} (${load.mode.unit})", load.setting) { onChange(load.copy(setting = it.trim())) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("Von (V), blank for none", load.von, Modifier.weight(1f)) { onChange(load.copy(von = it.trim())) }
        NumberField("Input on at (s)", load.on, Modifier.weight(1f)) { onChange(load.copy(on = it.trim())) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Input on", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = load.input, onCheckedChange = { onChange(load.copy(input = it)) })
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Sweep the setting up and back down over the run", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = load.sweep,
            enabled = load.mode != LoadMode.CV,
            onCheckedChange = { onChange(load.copy(sweep = it)) },
        )
    }
    Text(
        "It draws current in at + and out at −. Below 0.5 V it can't hold a current or power setting " +
            "and draws as a resistor, as a real load does. With Von it draws only while its input is above " +
            "Von. \"Input on at\" switches it on partway through a transient, once a supply is up. A sweep " +
            "takes the setting from nothing up to its value at mid-run and back down (for CR, from no load " +
            "down to its resistance): plot the voltage against the current for a supply's V–I curve.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun fmtTurns(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

@Composable
private fun Choice(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    ConnectedChoice(options.map { it.second }, options.indexOfFirst { it.first == selected }) { onSelect(options[it].first) }
}

/** Model name field plus a browsable list of built-in and library models that fit the symbol. */
@Composable
private fun ModelPicker(
    def: PartDef,
    value: String,
    libraryModels: List<LibraryModel>,
    onBrowseOnline: () -> Unit,
    onChange: (String) -> Unit,
) {
    val current = value.trim().substringBefore(' ')
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(def.valueLabel) },
        supportingText = { Text("Pick a model below, or type any model name defined in your directives or library.") },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
        modifier = Modifier.fillMaxWidth(),
    )
    val fitting = libraryModels.filter { def.accepts(it) }
    val fromFile = libraryModels.associateBy { it.name.uppercase() }
    // A downloaded vendor file can hold hundreds of models; list a page of those matching the field.
    val fromLibrary = if (fitting.size <= LIBRARY_PAGE) fitting else fitting.filter { it.name.contains(current, true) }.take(LIBRARY_PAGE)
    def.families.forEach { family ->
        val models = SpiceModels.family(family)
        if (models.isEmpty()) return@forEach
        Text(family.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Surface(shape = corner(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column {
                models.forEach { model ->
                    // A library model of the same name is the one a netlist uses.
                    val replaced = fromFile[model.name.uppercase()]
                    val description = if (replaced != null) "Replaced by the one in ${replaced.file}" else model.description
                    ModelRow(model.name, description, model.name.equals(current, true)) { onChange(model.name) }
                }
            }
        }
    }
    if (fitting.isNotEmpty()) {
        Text("From your model library", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        if (fromLibrary.size < fitting.size) {
            Text(
                "${fitting.size} fit this part. Type part of a name above to find one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (fromLibrary.isNotEmpty()) {
            Surface(shape = corner(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column {
                    fromLibrary.forEach { model ->
                        val detail = if (model.isSubckt) "${model.file} · subcircuit (${model.pins.joinToString(" ")})" else "${model.file} · ${model.type}"
                        ModelRow(model.name, detail, model.name.equals(current, true)) { onChange(model.name) }
                    }
                }
            }
        }
    }
    OutlinedButton(onClick = onBrowseOnline, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Outlined.TravelExplore, null, Modifier.size(18.dp))
        Text("Find more models online", Modifier.padding(start = 8.dp))
    }
}

private const val LIBRARY_PAGE = 30

@Composable
private fun ModelRow(name: String, description: String, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(name, fontFamily = FontFamily.Monospace) },
        supportingContent = { Text(description, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun SourceEditor(spec: SourceSpec, unit: String, onChange: (SourceSpec) -> Unit) {
    ConnectedChoice(SourceType.entries.map { it.label }, spec.type.ordinal) {
        val type = SourceType.entries[it]
        onChange(if (type == SourceType.CUSTOM) spec.copy(type = type, custom = spec.toSpice()) else spec.copy(type = type))
    }
    when (spec.type) {
        SourceType.DC -> NumberField("DC value ($unit)", spec.dc) { onChange(spec.copy(dc = it)) }
        SourceType.AC -> {
            NumberField("DC bias ($unit)", spec.dc) { onChange(spec.copy(dc = it)) }
            NumberField("AC magnitude ($unit)", spec.acMagnitude.ifEmpty { "1" }) { onChange(spec.copy(acMagnitude = it)) }
        }
        SourceType.SINE -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Offset", spec.sinOffset, Modifier.weight(1f)) { onChange(spec.copy(sinOffset = it)) }
                NumberField("Amplitude", spec.sinAmplitude, Modifier.weight(1f)) { onChange(spec.copy(sinAmplitude = it)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Frequency (Hz)", spec.sinFrequency, Modifier.weight(1f)) { onChange(spec.copy(sinFrequency = it)) }
                NumberField("AC magnitude", spec.acMagnitude, Modifier.weight(1f)) { onChange(spec.copy(acMagnitude = it)) }
            }
        }
        SourceType.PULSE -> {
            SourceSpec.pulseLabels.chunked(2).forEachIndexed { row, labels ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    labels.forEachIndexed { column, label ->
                        val index = row * 2 + column
                        NumberField(label, spec.pulse[index], Modifier.weight(1f)) { text ->
                            onChange(spec.copy(pulse = spec.pulse.toMutableList().also { it[index] = text }))
                        }
                    }
                    if (labels.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        SourceType.CUSTOM -> OutlinedTextField(
            value = spec.custom,
            onValueChange = { onChange(spec.copy(custom = it)) },
            label = { Text("SPICE source value") },
            supportingText = { Text("Anything ngspice accepts, e.g. PWL(0 0 1m 5), EXP(...), SFFM(...)") },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Text(
        spec.toSpice(),
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
        modifier = modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisSheet(
    config: AnalysisConfig,
    dialect: SpiceDialect?,
    defaultDialect: SpiceDialect,
    isSchematic: Boolean,
    sourceNames: List<String>,
    /** Reference and value of the parts that a sweep can change. */
    sweepable: List<Pair<String, Double>>,
    /** Reference and tolerance of the parts that have one of their own. */
    ownTolerances: List<Pair<String, String>>,
    /** The probed net to measure noise at, by the name of the noise source. */
    probedNet: (String) -> String?,
    onDismiss: () -> Unit,
    onApply: (AnalysisConfig, SpiceDialect?) -> Unit,
) {
    var draft by remember { mutableStateOf(config) }
    var chosenDialect by remember { mutableStateOf(dialect) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Simulation settings", style = MaterialTheme.typography.titleLarge)
            Text("SPICE dialect", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            DialectPicker(chosenDialect, defaultDialect) { chosenDialect = it }

            if (isSchematic) {
                Text("Analysis", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                val types = listOf(AnalysisType.OP to "OP", AnalysisType.TRAN to "Transient", AnalysisType.AC to "AC", AnalysisType.DC to "DC", AnalysisType.NOISE to "Noise")
                ConnectedChoice(types.map { it.second }, types.indexOfFirst { it.first == draft.type }) {
                    // The sheet's own source, if the one that was chosen is not on it.
                    fun known(name: String) = if (sourceNames.any { s -> s.equals(name, true) }) name else sourceNames.firstOrNull() ?: name
                    draft = draft.copy(type = types[it].first, dcSource = if (draft.dcSource == SWEEP_TEMPERATURE) SWEEP_TEMPERATURE else known(draft.dcSource), noiseSource = known(draft.noiseSource))
                }
                Text(draft.type.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when (draft.type) {
                    AnalysisType.OP -> Text("Solves the DC bias point: every node voltage and branch current.")
                    AnalysisType.TRAN -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberField("Stop time", draft.tranStop, Modifier.weight(1f)) { draft = draft.copy(tranStop = it) }
                            NumberField("Time step", draft.tranStep, Modifier.weight(1f)) { draft = draft.copy(tranStep = it) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberField("Start saving at", draft.tranStart, Modifier.weight(1f)) { draft = draft.copy(tranStart = it) }
                            NumberField("Max step (optional)", draft.tranMaxStep, Modifier.weight(1f)) { draft = draft.copy(tranMaxStep = it) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = draft.tranUic, onCheckedChange = { draft = draft.copy(tranUic = it) })
                            Text("Skip the initial operating point (UIC)")
                        }
                    }
                    AnalysisType.AC -> FrequencySweep(draft) { draft = it }
                    AnalysisType.DC -> {
                        SourcePicker("Sweep", sweepName(draft.dcSource), sourceNames + TEMPERATURE) {
                            val name = if (it == TEMPERATURE) SWEEP_TEMPERATURE else it
                            draft = when {
                                (name == SWEEP_TEMPERATURE) == (draft.dcSource == SWEEP_TEMPERATURE) -> draft.copy(dcSource = name)
                                // Volts make no sense as degrees, nor the other way around.
                                name == SWEEP_TEMPERATURE -> draft.copy(dcSource = name, dcStart = "-40", dcStop = "125", dcStep = "1")
                                else -> AnalysisConfig().let { usual -> draft.copy(dcSource = name, dcStart = usual.dcStart, dcStop = usual.dcStop, dcStep = usual.dcStep) }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberField("Start", draft.dcStart, Modifier.weight(1f)) { draft = draft.copy(dcStart = it) }
                            NumberField("Stop", draft.dcStop, Modifier.weight(1f)) { draft = draft.copy(dcStop = it) }
                            NumberField("Step", draft.dcStep, Modifier.weight(1f)) { draft = draft.copy(dcStep = it) }
                        }
                    }
                    AnalysisType.NOISE -> {
                        Text("Adds up the noise of every part at an output, and shows which part makes the most of it.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            NumberField("Output net (${probedNet(draft.noiseSource) ?: "out"})", draft.noiseOutput, Modifier.weight(1f)) { draft = draft.copy(noiseOutput = it.filterNot(Char::isWhitespace)) }
                            SourcePicker("Input", draft.noiseSource, sourceNames) { draft = draft.copy(noiseSource = it) }
                        }
                        FrequencySweep(draft) { draft = it }
                    }
                }
                Text(
                    draft.toSpice(probedNet(draft.noiseSource) ?: "out"),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "An analysis line in the SPICE directives (.tran, .ac, …) takes precedence over this.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val swept = (draft.type == AnalysisType.DC && draft.dcSource == SWEEP_TEMPERATURE) || (draft.repeat == Repeat.SWEEP && draft.sweepPart == SWEEP_TEMPERATURE)
                if (!swept) TemperatureField(draft.temperature) { draft = draft.copy(temperature = it) }
                RepeatSettings(draft, sweepable, ownTolerances) { draft = it }
                if (draft.type != AnalysisType.AC && draft.type != AnalysisType.NOISE) PowerSetting(draft.power) { draft = draft.copy(power = it) }
            } else {
                Text(
                    "Analyses come from the netlist itself (.tran, .ac, .dc, .op, .noise, .step and .control blocks).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp).navigationBarsPadding(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.size(8.dp))
                Button(onClick = { onApply(draft, chosenDialect) }) { Text("Apply") }
            }
        }
    }
}

@Composable
internal fun PowerSetting(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Power of every part")
            Text(
                "Shows where the power goes, and how much of it gets to the load. Parts with a rating are always measured.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked, onCheckedChange = null)
    }
}

private const val TEMPERATURE = "Temperature"

private fun sweepName(name: String) = if (name == SWEEP_TEMPERATURE) TEMPERATURE else name

@Composable
internal fun TemperatureField(value: String, onChange: (String) -> Unit) {
    val wrong = value.isNotBlank() && Temperature.parse(value) == null
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text("Temperature (°C)") },
        isError = wrong,
        supportingText = { Text(if (wrong) "Not a temperature in °C." else "27 when empty. Diodes and transistors change with it, and a resistor does with a coefficient: 10k tc1=0.004.") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Whether to run once, for several values of a part or the temperature, or with every part within its tolerance. */
@Composable
internal fun RepeatSettings(draft: AnalysisConfig, sweepable: List<Pair<String, Double>>, ownTolerances: List<Pair<String, String>>, onChange: (AnalysisConfig) -> Unit) {
    Text("Runs", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    fun sweepOf(ref: String): AnalysisConfig {
        if (ref == SWEEP_TEMPERATURE) return draft.copy(repeat = Repeat.SWEEP, sweepPart = ref, sweepFrom = "-40", sweepTo = "85")
        val value = sweepable.firstOrNull { it.first == ref }?.second ?: return draft.copy(repeat = Repeat.SWEEP, sweepPart = ref)
        return draft.copy(
            repeat = Repeat.SWEEP, sweepPart = ref,
            sweepFrom = Si.formatSpice(value / 2), sweepTo = if (value == 0.0) "5" else Si.formatSpice(value * 2),
        )
    }
    val choice = when (draft.repeat) {
        Repeat.ONCE -> 0
        Repeat.SWEEP -> 1
        else -> 2
    }
    ConnectedChoice(listOf("Once", "Sweep", "Tolerances"), choice) {
        when (it) {
            0 -> onChange(draft.copy(repeat = Repeat.ONCE))
            1 -> onChange(if (draft.sweepPart == SWEEP_TEMPERATURE || sweepable.any { p -> p.first == draft.sweepPart }) draft.copy(repeat = Repeat.SWEEP) else sweepOf(sweepable.firstOrNull()?.first ?: SWEEP_TEMPERATURE))
            else -> if (choice != 2) onChange(draft.copy(repeat = Repeat.TOLERANCE))
        }
    }
    when (draft.repeat) {
        Repeat.ONCE -> {}
        Repeat.SWEEP -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SourcePicker("Sweep", sweepName(draft.sweepPart), sweepable.map { it.first } + TEMPERATURE) { onChange(sweepOf(if (it == TEMPERATURE) SWEEP_TEMPERATURE else it)) }
                NumberField("Runs", draft.sweepPoints.toString(), Modifier.weight(1f)) { text ->
                    onChange(draft.copy(sweepPoints = text.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, Variations.MAX_RUNS) ?: draft.sweepPoints))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("From", draft.sweepFrom, Modifier.weight(1f)) { onChange(draft.copy(sweepFrom = it)) }
                NumberField("To", draft.sweepTo, Modifier.weight(1f)) { onChange(draft.copy(sweepTo = it)) }
            }
            if (draft.sweepPart != SWEEP_TEMPERATURE) ConnectedChoice(listOf("Even steps", "Even ratios"), if (draft.sweepLog) 1 else 0) { onChange(draft.copy(sweepLog = it == 1)) }
        }
        Repeat.TOLERANCE, Repeat.LIMITS -> {
            ConnectedChoice(listOf("At random", "At the limits"), if (draft.repeat == Repeat.LIMITS) 1 else 0) {
                onChange(draft.copy(repeat = if (it == 1) Repeat.LIMITS else Repeat.TOLERANCE))
            }
            Text(
                if (draft.repeat == Repeat.LIMITS) {
                    "Puts every part at one end of its tolerance or the other, in all combinations for up to six parts and in 64 of them for more."
                } else {
                    "Gives every part a value somewhere within its tolerance, a new one in each run (Monte Carlo)."
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Resistors ± %", draft.toleranceR, Modifier.weight(1f)) { onChange(draft.copy(toleranceR = it)) }
                NumberField("Capacitors ± %", draft.toleranceC, Modifier.weight(1f)) { onChange(draft.copy(toleranceC = it)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Inductors ± %", draft.toleranceL, Modifier.weight(1f)) { onChange(draft.copy(toleranceL = it)) }
                NumberField("Sources ± %", draft.toleranceSource, Modifier.weight(1f)) { onChange(draft.copy(toleranceSource = it)) }
            }
            Text(
                if (ownTolerances.isEmpty()) "A part can have a tolerance of its own: open it on the sheet."
                else "With one of their own: " + ownTolerances.joinToString { (ref, percent) -> "$ref ± ${percent.trim().removeSuffix("%").trim()} %" } + ".",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (draft.repeat == Repeat.TOLERANCE) {
                NumberField("Runs", draft.toleranceRuns.toString()) { text ->
                    onChange(draft.copy(toleranceRuns = text.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, Variations.MAX_RUNS) ?: draft.toleranceRuns))
                }
            }
        }
    }
}

@Composable
private fun FrequencySweep(draft: AnalysisConfig, onChange: (AnalysisConfig) -> Unit) {
    Choice(listOf("dec" to "Decade", "oct" to "Octave", "lin" to "Linear"), draft.acSweep) { onChange(draft.copy(acSweep = it)) }
    NumberField(if (draft.acSweep == "lin") "Total points" else "Points per ${if (draft.acSweep == "dec") "decade" else "octave"}", draft.acPoints.toString()) {
        onChange(draft.copy(acPoints = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, 100_000) ?: draft.acPoints))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("Start (Hz)", draft.acStart, Modifier.weight(1f)) { onChange(draft.copy(acStart = it)) }
        NumberField("Stop (Hz)", draft.acStop, Modifier.weight(1f)) { onChange(draft.copy(acStop = it)) }
    }
}

@Composable
private fun SourcePicker(label: String, selected: String, names: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text("$label $selected")
            Icon(Icons.Outlined.ArrowDropDown, null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            names.ifEmpty { listOf(selected) }.forEach { name ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    onSelect(name)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun DialectPicker(selected: SpiceDialect?, defaultDialect: SpiceDialect, onSelect: (SpiceDialect?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(
                selected?.label ?: "App default (${defaultDialect.label})",
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.Outlined.ArrowDropDown, null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("App default (${defaultDialect.label})") },
                onClick = { onSelect(null); expanded = false },
            )
            SpiceDialect.entries.forEach { dialect ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(dialect.label)
                            Text(
                                dialect.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = { onSelect(dialect); expanded = false },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectivesSheet(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("SPICE directives", style = MaterialTheme.typography.titleLarge)
            Text(
                "Lines added to the generated netlist, like LTspice's SPICE directive: .param, .model, " +
                    ".include, .options, .meas, .step, .ic, or an analysis such as .tran 1u 10m.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                placeholder = { Text(".param R=1k\n.include TL072.lib", fontFamily = FontFamily.Monospace) },
                minLines = 6,
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp).navigationBarsPadding(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.size(8.dp))
                Button(onClick = { onSave(text) }) { Text("Save") }
            }
        }
    }
}
