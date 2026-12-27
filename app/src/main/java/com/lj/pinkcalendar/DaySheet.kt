package com.lj.pinkcalendar

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.util.Locale

fun Double.show(decimals: Int): String =
    java.text.NumberFormat.getInstance(Locale.getDefault()).apply { maximumFractionDigits = decimals; isGroupingUsed = false }.format(this)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySheet(d: LocalDate, c: Cycles, onDay: (LocalDate) -> Unit, onClose: () -> Unit) = ModalBottomSheet(
    onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White,
) { DayEditor(d, c, onDay, onClose) }

/** Everything about one day. Each tap is saved at once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayEditor(d: LocalDate, c: Cycles, onDay: (LocalDate) -> Unit, onClose: () -> Unit) {
    val info = c.info(d)
    val log = Store.data.log(d)
    val change = { f: (DayLog) -> DayLog -> Store.update { it.withLog(d, f(it.log(d))) } }

    Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ onDay(d.minusDays(1)) }) { Glyph(Glyphs.Back, stringResource(R.string.previous), Modifier.size(24.dp)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(d.format("EEEE d MMMM"), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                if (info.cycleDay != null) Text(stringResource(R.string.cycle_day) + " ${info.cycleDay}", color = InkSoft, fontSize = 14.sp)
            }
            IconButton({ onDay(d.plusDays(1)) }) { Glyph(Glyphs.Forward, stringResource(R.string.next), Modifier.size(24.dp)) }
        }
        if (info.kind != Kind.NONE) Row(
            Modifier.padding(vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LocalPalette.current.head).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Marker(info.kind, Modifier.size(28.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(stringResource(kindLabel(info.kind) ?: R.string.kind_low), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.chance, stringResource(info.chance.label)), color = InkSoft, fontSize = 14.sp)
            }
        }

        if (d > c.today) {
            Text(stringResource(R.string.future_day), Modifier.padding(vertical = 12.dp), color = InkSoft, fontSize = 15.sp)
            return@Column
        }

        Section(R.string.kind_period)
        PeriodButtons(d, c)

        Section(R.string.flow)
        Chips { Flow.entries.forEach { f -> Chip(stringResource(f.label), log.flow == f, cellColor(f)) { change { it.copy(flow = f.takeIf { _ -> it.flow != f }) } } } }

        Section(R.string.love)
        Chips { Love.entries.forEach { v -> Chip("💗 " + stringResource(v.label), log.love == v) { change { it.copy(love = v.takeIf { _ -> it.love != v }) } } } }

        Section(R.string.mood)
        Chips { Mood.entries.forEach { m -> Chip("${m.emoji} ${stringResource(m.label)}", m in log.moods) { change { it.copy(moods = it.moods.toggle(m)) } } } }

        Section(R.string.symptoms)
        Chips { Symptom.entries.forEach { s -> Chip("${s.emoji} ${stringResource(s.label)}", s in log.symptoms) { change { it.copy(symptoms = it.symptoms.toggle(s)) } } } }

        Section(R.string.measurements)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(d, R.string.temperature, "°C", log.temperature, 2, 34.0..43.0, Modifier.weight(1f)) { v -> change { it.copy(temperature = v) } }
            NumberField(d, R.string.weight, "kg", log.weight, 1, 20.0..400.0, Modifier.weight(1f)) { v -> change { it.copy(weight = v) } }
        }

        Section(R.string.note)
        OutlinedTextField(log.note, { t -> change { it.copy(note = t) } }, Modifier.fillMaxWidth(), minLines = 2,
            shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
        Spacer(Modifier.height(16.dp))
        Button(onClose, Modifier.fillMaxWidth().height(48.dp)) { Text(stringResource(R.string.done), fontSize = 16.sp) }
    }
}

private fun <T> Set<T>.toggle(v: T) = if (v in this) this - v else this + v

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodButtons(d: LocalDate, c: Cycles) {
    val p = c.periodAt(d)
    val endable = Store.data.endable(d)
    Chips {
        if (p?.start == d) Chip(stringResource(R.string.period_start), true) { Store.update { it.removePeriod(p) } }
        else if (p == null) Chip(stringResource(R.string.period_start), false) { Store.update { it.startPeriod(d) } }
        if (endable != null) {
            val ended = endable.end == d
            Chip(stringResource(R.string.period_end), ended) {
                Store.update { data ->
                    if (ended) data.copy(periods = data.periods.map { if (it == endable) it.copy(end = null) else it }) else data.endPeriod(d)
                }
            }
        }
        if (p != null && p.start != d) Chip(stringResource(R.string.period_remove), false) { Store.update { it.removePeriod(p) } }
    }
}

@Composable
fun Section(title: Int) = Text(stringResource(title), Modifier.padding(top = 16.dp, bottom = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(content: @Composable FlowRowScope.() -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
fun Chip(text: String, on: Boolean, color: Color = LocalPalette.current.bar, onClick: () -> Unit) = Box(
    Modifier.clip(CircleShape).background(if (on) color else LocalPalette.current.head)
        .border(1.5.dp, if (on) LocalPalette.current.accent else Color.Transparent, CircleShape)
        .clickable(role = Role.Checkbox, onClick = onClick).semantics { selected = on }
        .heightIn(min = 40.dp).padding(horizontal = 14.dp), Alignment.Center,
) { Text(text, fontSize = 14.sp, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal) }

/** Saves only sensible values; anything else is shown as an error and not saved. */
@Composable
private fun NumberField(d: LocalDate, label: Int, unit: String, value: Double?, decimals: Int, range: ClosedFloatingPointRange<Double>, modifier: Modifier, onChange: (Double?) -> Unit) {
    var text by remember(d) { mutableStateOf(value?.show(decimals) ?: "") }
    val number = text.replace(',', '.').toDoubleOrNull()
    val bad = text.isNotBlank() && (number == null || number !in range)
    OutlinedTextField(text, {
        text = it.take(6)
        val n = text.replace(',', '.').toDoubleOrNull()
        if (text.isBlank()) onChange(null) else if (n != null && n in range) onChange(n)
    }, modifier, label = { Text(stringResource(label), maxLines = 1) }, suffix = { Text(unit) }, isError = bad, singleLine = true,
        supportingText = if (bad) ({ Text("${range.start.toInt()}–${range.endInclusive.toInt()}") }) else null,
        shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}
