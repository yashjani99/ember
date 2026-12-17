package ca.yashjani.ember.feature.logs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.yashjani.ember.R
import ca.yashjani.ember.core.designsystem.component.ChartSeries
import ca.yashjani.ember.core.designsystem.component.DateTimePickerDialog
import ca.yashjani.ember.core.designsystem.component.EmptyState
import ca.yashjani.ember.core.designsystem.component.LogEntrySheet
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.component.StatChip
import ca.yashjani.ember.core.designsystem.component.TrendChart
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.core.time.formatDayTime
import ca.yashjani.ember.data.db.GlucoseContext
import ca.yashjani.ember.data.db.LogSource
import ca.yashjani.ember.data.settings.GlucoseUnit
import ca.yashjani.ember.data.settings.WeightUnit
import ca.yashjani.ember.domain.logs.Units
import java.time.Duration
import java.time.Instant
import java.util.Locale

private enum class Range(val label: String, val days: Long) {
    MONTH("30 days", 30),
    QUARTER("90 days", 90),
    YEAR("1 year", 365)
}

@Composable
fun LogsScreen(viewModel: LogsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(LogTab.WEIGHT) }
    var range by rememberSaveable { mutableStateOf(Range.MONTH) }
    var adding by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.sync() }
    if (!state.loaded) return

    val s = state.settings
    val tracking =
        when (tab) {
            LogTab.WEIGHT -> s.trackWeight
            LogTab.GLUCOSE -> s.trackGlucose
            LogTab.BP -> s.trackBp
        }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Text("Logs", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(Spacing.lg))
            PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                LogTab.entries.forEach { t -> Tab(selected = tab == t, onClick = { tab = t }, text = { Text(t.label) }) }
            }
            if (!tracking) {
                EmptyState(
                    illustration = R.drawable.empty_logs,
                    title = "${tab.label} tracking is off",
                    body =
                        "Logs are completely optional and there are no reminders. Turn this on if you'd like to see " +
                            "${tab.label.lowercase()} next to your fasting.",
                    action = { PrimaryButton("Start tracking ${tab.label.lowercase()}", { viewModel.enable(tab) }) }
                )
                return@Column
            }
            val now = state.now
            val from = now.minus(Duration.ofDays(range.days))
            val bands = state.fasts.map { it.startAt to (it.endAt ?: now) }
            LazyColumn(contentPadding = PaddingValues(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                item { Summary(tab, state) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Range.entries.forEach { r -> FilterChip(selected = range == r, onClick = { range = r }, label = { Text(r.label) }) }
                    }
                }
                item {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.padding(Spacing.md)) {
                            ChartFor(tab, state, from, now, bands)
                            Text(
                                "Shaded bands show when you were fasting.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item { Text("Entries", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = Spacing.md)) }
                entries(tab, state, onDelete = viewModel::delete)
                item { Box(Modifier.padding(bottom = Spacing.xxxl * 2)) }
            }
        }
        if (tracking) {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text("Log ${tab.label.lowercase()}") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.lg)
            )
        }
    }

    if (adding) {
        when (tab) {
            LogTab.WEIGHT ->
                WeightSheet(s.weightUnit, viewModel.now(), state, onDismiss = { adding = false }) { at, kg, heightCm ->
                    heightCm?.let(viewModel::setHeight)
                    viewModel.addWeight(at, kg)
                    adding = false
                }

            LogTab.GLUCOSE ->
                GlucoseSheet(s.glucoseUnit, viewModel.now(), state, onDismiss = { adding = false }) { at, mmol, ctx ->
                    viewModel.addGlucose(at, mmol, ctx)
                    adding = false
                }

            LogTab.BP ->
                BpSheet(viewModel.now(), state, onDismiss = { adding = false }) { at, sys, dia, pulse ->
                    viewModel.addBp(at, sys, dia, pulse)
                    adding = false
                }
        }
    }
}

@Composable
private fun Summary(tab: LogTab, state: LogsUiState) {
    val s = state.settings
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        when (tab) {
            LogTab.WEIGHT -> {
                val latest = state.weights.firstOrNull()
                StatChip(latest?.let { Units.formatWeight(it.kg, s.weightUnit) } ?: "—", "latest", accent = true)
                val h = s.heightCm
                if (latest != null && h != null) {
                    StatChip(String.format(Locale.getDefault(), "%.1f", Units.bmi(latest.kg, h)), "BMI")
                }
            }

            LogTab.GLUCOSE -> {
                val latest = state.glucose.firstOrNull()
                StatChip(
                    latest?.let { Units.formatGlucose(it.mmolL, s.glucoseUnit) } ?: "—",
                    latest?.context?.label?.lowercase() ?: "latest",
                    accent = true
                )
            }

            LogTab.BP -> {
                val latest = state.bp.firstOrNull()
                StatChip(latest?.let { "${it.systolic}/${it.diastolic}" } ?: "—", "latest (mmHg)", accent = true)
                latest?.pulse?.let { StatChip("$it", "pulse (bpm)") }
            }
        }
    }
}

@Composable
private fun ChartFor(tab: LogTab, state: LogsUiState, from: Instant, to: Instant, bands: List<Pair<Instant, Instant>>) {
    val colors = EmberTheme.colors
    val s = state.settings
    val (series, formatter, label) =
        when (tab) {
            LogTab.WEIGHT ->
                Triple(
                    listOf(ChartSeries(state.weights.map { it.at to Units.weightFromKg(it.kg, s.weightUnit) }, colors.chartLine)),
                    { v: Double -> String.format(Locale.getDefault(), "%.1f", v) },
                    "Weight in ${if (s.weightUnit == WeightUnit.KG) "kilograms" else "pounds"}"
                )

            LogTab.GLUCOSE ->
                Triple(
                    listOf(ChartSeries(state.glucose.map { it.at to Units.glucoseFromMmol(it.mmolL, s.glucoseUnit) }, colors.chartLine)),
                    { v: Double ->
                        if (s.glucoseUnit ==
                            GlucoseUnit.MMOL_L
                        ) {
                            String.format(Locale.getDefault(), "%.1f", v)
                        } else {
                            "${v.toInt()}"
                        }
                    },
                    "Glucose in ${if (s.glucoseUnit == GlucoseUnit.MMOL_L) "mmol per litre" else "milligrams per decilitre"}"
                )

            LogTab.BP ->
                Triple(
                    listOf(
                        ChartSeries(state.bp.map { it.at to it.systolic.toDouble() }, colors.chartLine),
                        ChartSeries(state.bp.map { it.at to it.diastolic.toDouble() }, colors.chartLineSecondary)
                    ),
                    { v: Double -> "${v.toInt()}" },
                    "Blood pressure, systolic and diastolic, in mmHg"
                )
        }
    val count = series.first().points.count { !it.first.isBefore(from) }
    if (count == 0) {
        EmptyState(
            illustration = R.drawable.empty_logs,
            title = "Nothing in this range yet",
            body = "Your entries will draw a line here, with your fasts shaded behind it."
        )
    } else {
        TrendChart(
            series = series,
            bands = bands,
            from = from,
            to = to,
            zone = state.zone,
            description = "$label chart with $count entries in this range. Shaded areas are fasting periods.",
            formatValue = formatter
        )
        if (tab == LogTab.BP) {
            Text("Upper line: systolic · lower line: diastolic", style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.entries(tab: LogTab, state: LogsUiState, onDelete: (Any) -> Unit) {
    val s = state.settings
    val rows: List<Triple<Any, String, String>> =
        when (tab) {
            LogTab.WEIGHT -> state.weights.map { Triple(it, Units.formatWeight(it.kg, s.weightUnit), entryMeta(it.at, it.source, state)) }

            LogTab.GLUCOSE ->
                state.glucose.map {
                    Triple(it, Units.formatGlucose(it.mmolL, s.glucoseUnit), "${it.context.label} · ${entryMeta(it.at, it.source, state)}")
                }

            LogTab.BP ->
                state.bp.map {
                    Triple(
                        it,
                        "${it.systolic}/${it.diastolic} mmHg" + (
                            it.pulse?.let { p ->
                                " · $p bpm"
                            } ?: ""
                            ),
                        entryMeta(it.at, it.source, state)
                    )
                }
        }
    if (rows.isEmpty()) {
        item { Text("No entries yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    items(rows, key = { "${tab.name}-${it.first.hashCode()}" }) { (entry, value, meta) ->
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(value, style = MaterialTheme.typography.titleMedium)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { onDelete(entry) }) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = "Delete entry $value",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private fun entryMeta(at: Instant, source: LogSource, state: LogsUiState) =
    at.formatDayTime(state.zone) + if (source == LogSource.HEALTH_CONNECT) " · from Health Connect" else ""

@Composable
private fun WhenRow(at: Instant, state: LogsUiState, onChange: (Instant) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Surface(onClick = { picking = true }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(Spacing.md)) {
            Text("When", style = MaterialTheme.typography.labelMedium)
            Text(at.formatDayTime(state.zone), style = MaterialTheme.typography.titleMedium)
        }
    }
    if (picking) {
        DateTimePickerDialog("When was this?", at, state.zone, onDismiss = { picking = false }, onConfirm = {
            onChange(it)
            picking = false
        })
    }
}

private fun String.toNumber(): Double? = replace(',', '.').toDoubleOrNull()

@Composable
private fun WeightSheet(
    unit: WeightUnit,
    now: Instant,
    state: LogsUiState,
    onDismiss: () -> Unit,
    onSave: (Instant, Double, Double?) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("") }
    var at by remember { mutableStateOf(now) }
    val kg = text.toNumber()?.let { Units.weightToKg(it, unit) }
    val needsHeight = state.settings.heightCm == null
    val heightCm = heightText.toNumber()
    val valid = kg != null && kg in 20.0..400.0 && (!needsHeight || heightText.isBlank() || (heightCm != null && heightCm in 50.0..260.0))
    LogEntrySheet("Log weight", onDismiss, { onSave(at, kg!!, if (needsHeight) heightCm else null) }, saveEnabled = valid) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Weight (${if (unit == WeightUnit.KG) "kg" else "lb"})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        if (needsHeight) {
            OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it },
                label = { Text("Height in cm (optional, for BMI)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        WhenRow(at, state) { at = it }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlucoseSheet(
    unit: GlucoseUnit,
    now: Instant,
    state: LogsUiState,
    onDismiss: () -> Unit,
    onSave: (Instant, Double, GlucoseContext) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var context by remember { mutableStateOf(GlucoseContext.FASTING) }
    var at by remember { mutableStateOf(now) }
    val mmol = text.toNumber()?.let { Units.glucoseToMmol(it, unit) }
    LogEntrySheet("Log glucose", onDismiss, { onSave(at, mmol!!, context) }, saveEnabled = mmol != null && mmol in 0.5..40.0) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Glucose (${if (unit == GlucoseUnit.MMOL_L) "mmol/L" else "mg/dL"})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            GlucoseContext.entries.forEach { c ->
                FilterChip(selected = context == c, onClick = { context = c }, label = { Text(c.label) })
            }
        }
        WhenRow(at, state) { at = it }
    }
}

@Composable
private fun BpSheet(now: Instant, state: LogsUiState, onDismiss: () -> Unit, onSave: (Instant, Int, Int, Int?) -> Unit) {
    var sys by remember { mutableStateOf("") }
    var dia by remember { mutableStateOf("") }
    var pulse by remember { mutableStateOf("") }
    var at by remember { mutableStateOf(now) }
    val s = sys.toIntOrNull()
    val d = dia.toIntOrNull()
    val p = pulse.toIntOrNull()
    val valid = s != null && d != null && s in 50..260 && d in 30..180 && d < s && (pulse.isBlank() || p in 25..250)
    LogEntrySheet("Log blood pressure", onDismiss, { onSave(at, s!!, d!!, p) }, saveEnabled = valid) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedTextField(
                sys,
                { sys = it },
                label = { Text("Systolic") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                dia,
                { dia = it },
                label = { Text("Diastolic") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            pulse,
            { pulse = it },
            label = { Text("Pulse (optional)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        WhenRow(at, state) { at = it }
    }
}
