package com.lj.pinkcalendar

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Panels(ui: Ui, c: Cycles) {
    val panel = ui.panel ?: return
    val close = { ui.panel = null }
    val open = { d: LocalDate -> ui.panel = null; ui.day = d }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            when (panel) {
                Panel.History -> History(c, open)
                Panel.Notices -> NoticeList(c)
                Panel.Search -> Search(open)
                Panel.Legend -> Legend()
            }
        }
    }
}

@Composable
private fun Title(text: Int) = Text(stringResource(text), Modifier.padding(bottom = 12.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Line(onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) = Row(
    Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LocalPalette.current.head)
        .clickable(onClick != null) { onClick?.invoke() }.heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically, content = content)

@Composable
fun History(c: Cycles, onDay: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Title(R.string.history)
    if (Store.data.periods.isEmpty()) Text(stringResource(R.string.no_period_yet), color = InkSoft)
    val lengths = c.finished.associate { it.start to it.length }
    Store.data.periods.asReversed().forEach { p ->
        val end = c.periodEnd(p)
        val days = Cycles.days(p.start, end) + 1
        Line({ onDay(p.start) }) {
            Marker(Kind.PERIOD, Modifier.size(16.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(p.start.format("d MMM yyyy") + " – " + if (p == c.open) "…" else end.format("d MMM"), fontSize = 16.sp)
                Text(pluralStringResource(R.plurals.days, days, days), color = InkSoft, fontSize = 13.sp)
            }
            lengths[p.start]?.let { Text(stringResource(R.string.cycle_of, pluralStringResource(R.plurals.days, it, it)), color = InkSoft, fontSize = 14.sp) }
        }
    }
    Spacer(Modifier.height(12.dp))
    Button({ picking = true }, Modifier.fillMaxWidth().height(48.dp)) { Text(stringResource(R.string.add_period)) }
    if (picking) PickDate(c.today, { picking = false }) { d -> Store.update { it.startPeriod(d) } }
}

/** Date picker limited to today and earlier. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickDate(today: LocalDate, onClose: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(selectableDates = remember(today) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis < today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            override fun isSelectableYear(year: Int) = year <= today.year
        }
    })
    DatePickerDialog(onClose, {
        TextButton({
            state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            onClose()
        }, enabled = state.selectedDateMillis != null) { Text(stringResource(R.string.ok)) }
    }, dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } }) { DatePicker(state) }
}

@Composable
fun NoticeList(c: Cycles) {
    val list = remember { notices(c) }
    val r = LocalContext.current.resources
    LaunchedEffect(Unit) { Store.update { d -> d.copy(seen = (d.seen + list.map { it.key }).distinct().takeLast(20)) } }
    Title(R.string.notices)
    if (list.isEmpty()) Text(stringResource(R.string.no_notices), color = InkSoft)
    list.forEach {
        Line {
            Marker(when (it.kind) {
                NoticeKind.FERTILE -> Kind.FERTILE
                NoticeKind.OVULATION -> Kind.OVULATION
                else -> Kind.PREDICTED
            }, Modifier.size(24.dp))
            Text(it.text(r), Modifier.padding(start = 12.dp), fontSize = 16.sp)
        }
    }
}

@Composable
fun Search(onDay: (LocalDate) -> Unit) {
    var query by remember { mutableStateOf("") }
    val r = LocalContext.current.resources
    val texts = remember(Store.data.logs) {
        Store.data.logs.entries.sortedByDescending { it.key }.map { (d, l) ->
            Triple(d, l, (l.symptoms.map { r.getString(it.label) } + l.moods.map { r.getString(it.label) } + l.note).joinToString(" "))
        }
    }
    val found = if (query.isBlank()) emptyList() else texts.filter { it.third.contains(query.trim(), ignoreCase = true) }
    Title(R.string.search)
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Glyph(Glyphs.Search, null, Modifier.size(22.dp)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
    Spacer(Modifier.height(8.dp))
    if (query.isNotBlank() && found.isEmpty()) Text(stringResource(R.string.nothing_found), Modifier.padding(8.dp), color = InkSoft)
    found.take(100).forEach { (d, log) ->
        Line({ onDay(d) }) {
            Column {
                Text(d.format("d MMMM yyyy"), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(summary(log), color = InkSoft, fontSize = 14.sp, maxLines = 3)
            }
        }
    }
}

@Composable
fun Legend() {
    Title(R.string.legend)
    listOf(Kind.PERIOD to R.string.kind_period, Kind.PREDICTED to R.string.kind_predicted, Kind.FERTILE to R.string.kind_fertile,
        Kind.OVULATION to R.string.kind_ovulation, Kind.LOW to R.string.kind_low).forEach { (kind, label) ->
        LegendLine(label) { Marker(kind, Modifier.size(24.dp)) }
    }
    LegendLine(R.string.love) { Canvas(Modifier.size(24.dp)) { heart(center, size.width * .8f) } }
    LegendLine(R.string.legend_temperature) { FixedText { Text(36.6.show(1), Modifier.width(24.dp).background(TemperatureYellow, RoundedCornerShape(5.dp)), textAlign = TextAlign.Center, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) } }
    LegendLine(R.string.legend_note) { Canvas(Modifier.size(24.dp)) { drawCircle(Color(0xFF3F7FBF), size.width * .16f) } }
    LegendLine(R.string.legend_number) { Text("12", Modifier.width(24.dp), color = CycleDayInk, fontSize = 13.sp, textAlign = TextAlign.Center) }
    Text(stringResource(R.string.disclaimer), Modifier.padding(top = 14.dp), color = InkSoft, fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
private fun LegendLine(label: Int, mark: @Composable () -> Unit) = Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
    mark()
    Text(stringResource(label), Modifier.padding(start = 14.dp), fontSize = 16.sp)
}
