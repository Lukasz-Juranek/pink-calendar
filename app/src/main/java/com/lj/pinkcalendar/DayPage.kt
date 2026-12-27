package com.lj.pinkcalendar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

fun Double.show(decimals: Int): String =
    java.text.NumberFormat.getInstance(Locale.getDefault()).apply { maximumFractionDigits = decimals; isGroupingUsed = false }.format(this)

private val PageGrey = Color(0xFFF1EFF0)
private val TileRed = Color(0xFFDB736C)
private val TileGreen = Color(0xFF6FA583)

enum class Tile(val label: Int, val icon: ImageVector, val color: Color) {
    SYMPTOMS(R.string.symptoms, Glyphs.Body, Color(0xFFF2904A)), FLOW(R.string.flow, Glyphs.Drop, TileRed),
    MOOD(R.string.mood, Glyphs.Smile, Color(0xFFEDAE4E)), LOVE(R.string.love, Glyphs.Heart, Color(0xFFD66E95)),
    WEIGHT(R.string.weight, Glyphs.Scale, Color(0xFF669AC1)), NOTE(R.string.note, Glyphs.Pencil, Color(0xFF9A80BC)),
}

private fun edit(d: LocalDate, f: (DayLog) -> DayLog) = Store.update { it.withLog(d, f(it.log(d))) }

/** Everything about one day: temperature first, the rest as tiles. Each tap is saved at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPage(d: LocalDate, c: Cycles, onDay: (LocalDate) -> Unit, onClose: () -> Unit) {
    val log = Store.data.log(d)
    var open by remember(d) { mutableStateOf<Tile?>(null) }
    var clearing by remember(d) { mutableStateOf(false) }
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize().background(PageGrey)) {
        StatusBand()
        Row(Modifier.fillMaxWidth().background(LocalPalette.current.head).height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BarIcon(Glyphs.Back, R.string.back, onClose)
            Text(d.format("d MMM yyyy"), Modifier.weight(1f).padding(start = 8.dp), fontSize = 19.sp, maxLines = 1)
            if (d != c.today) TextButton({ onDay(c.today) }) { Text(stringResource(R.string.go_today), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            if (!log.isEmpty) BarIcon(Glyphs.Trash, R.string.delete) { clearing = true }
        }
        Week(d, c.today, onDay)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(10.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Summary(d, c)
            if (d > c.today) Text(stringResource(R.string.future_day), Modifier.padding(8.dp), color = InkSoft, fontSize = 15.sp)
            else {
                TemperatureCard(d, log.temperature)
                PeriodTiles(d, c)
                Tile.entries.chunked(3).forEach { row ->
                    TileRow { row.forEach { t -> BigTile(stringResource(t.label), t.icon, t.color, t.value(log)) { open = t } } }
                }
            }
        }
    }

    open?.let { t ->
        ModalBottomSheet({ open = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
            TileEditor(t, d) { open = null }
        }
    }
    if (clearing) AlertDialog({ clearing = false },
        { TextButton({ edit(d) { DayLog() }; clearing = false }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton({ clearing = false }) { Text(stringResource(R.string.cancel)) } },
        text = { Text(stringResource(R.string.clear_day_question), fontSize = 16.sp) })
}

/** The seven days around [d]. The arrows move by a week, a dot marks a measured temperature. */
@Composable
private fun Week(d: LocalDate, today: LocalDate, onDay: (LocalDate) -> Unit) = FixedText {
    val first = d.with(TemporalAdjusters.previousOrSame(firstWeekday()))
    val accent = LocalPalette.current.accent
    @Composable fun arrow(icon: ImageVector, label: Int, by: Long) = Box(
        Modifier.width(32.dp).fillMaxHeight().clickable(role = Role.Button) { onDay(d.plusDays(by)) }, Alignment.Center,
    ) { Glyph(icon, stringResource(label), Modifier.size(20.dp), InkSoft) }

    Row(Modifier.fillMaxWidth().background(Color.White).height(70.dp), verticalAlignment = Alignment.CenterVertically) {
        arrow(Glyphs.Back, R.string.previous, -7)
        for (i in 0L..6L) {
            val day = first.plusDays(i)
            val name = day.format("d MMMM")
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable(role = Role.Tab) { onDay(day) }
                    .semantics(mergeDescendants = true) { selected = day == d; contentDescription = name },
                Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                Text(day.format("EEE").trimEnd('.').replaceFirstChar { it.uppercase() }, color = InkSoft, fontSize = 12.sp, maxLines = 1)
                Box(Modifier.padding(top = 2.dp).size(34.dp).background(if (day == d) accent else Color.Transparent, CircleShape), Alignment.Center) {
                    Text("${day.dayOfMonth}", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        color = if (day == d) Color.White else if (day == today) accent else if (day > today) InkSoft.copy(alpha = .6f) else Ink)
                }
                Box(Modifier.padding(top = 2.dp).size(5.dp).background(if (Store.data.log(day).temperature != null) TileGreen else Color.Transparent, CircleShape))
            }
        }
        arrow(Glyphs.Forward, R.string.next, 7)
    }
}

@Composable
private fun Summary(d: LocalDate, c: Cycles) {
    val info = c.info(d)
    if (info.kind == Kind.NONE && info.cycleDay == null) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (info.kind != Kind.NONE) Marker(info.kind, Modifier.size(28.dp))
        Column(Modifier.padding(start = 10.dp)) {
            val day = info.cycleDay?.let { stringResource(R.string.cycle_day) + " $it" }
            val kind = kindLabel(info.kind)?.let { stringResource(it) } ?: if (info.kind == Kind.LOW) stringResource(R.string.kind_low) else null
            Text(listOfNotNull(kind, day).joinToString(" · "), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (info.kind != Kind.NONE) Text(stringResource(R.string.chance, stringResource(info.chance.label)), color = InkSoft, fontSize = 13.sp)
        }
    }
}

/** A tile that has something in it is filled with its own colour. */
@Composable
private fun Modifier.tile(on: Boolean, color: Color): Modifier = clip(RoundedCornerShape(14.dp))
    .background(if (on) color.copy(alpha = .3f).compositeOver(Color.White) else Color.White)
    .border(1.5.dp, if (on) color else Color.Transparent, RoundedCornerShape(14.dp))

@Composable
private fun Disc(icon: ImageVector, color: Color) = Box(Modifier.size(42.dp).background(color, CircleShape), Alignment.Center) {
    Glyph(icon, null, Modifier.size(26.dp), Color.White)
}

/** Tiles in one row are equally tall, also when a label needs two lines. */
@Composable
private fun TileRow(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun RowScope.BigTile(label: String, icon: ImageVector, color: Color, value: String?, on: Boolean = value != null, enabled: Boolean = true, onClick: () -> Unit) = Column(
    Modifier.weight(1f).fillMaxHeight().alpha(if (enabled) 1f else .45f).tile(on, color).clickable(enabled, role = Role.Button, onClick = onClick)
        .semantics { selected = on }.padding(horizontal = 3.dp, vertical = 13.dp),
    Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
) {
    Disc(icon, color)
    FixedText(1.15f) { // more would split words in a third of a narrow phone
        Text(label, fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (value != null) Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** What is written down, short enough for a tile. */
@Composable
private fun Tile.value(log: DayLog): String? = when (this) {
    Tile.SYMPTOMS -> log.symptoms.minOrNull()?.let { stringResource(it.label) + if (log.symptoms.size > 1) " +${log.symptoms.size - 1}" else "" }
    Tile.FLOW -> log.flow?.let { stringResource(it.label) }
    Tile.MOOD -> log.moods.sorted().joinToString("") { it.emoji }.ifEmpty { null }
    Tile.LOVE -> log.love?.let { stringResource(it.label) }
    Tile.WEIGHT -> log.weight?.let { "${it.show(1)} kg" }
    Tile.NOTE -> log.note.trim().ifEmpty { null }
}

@Composable
private fun PeriodTiles(d: LocalDate, c: Cycles) {
    val p = c.periodAt(d)
    val endable = Store.data.endable(d)
    TileRow {
        if (p != null && p.start != d) BigTile(stringResource(R.string.period_remove), Glyphs.Trash, TileRed, null) { Store.update { it.removePeriod(p) } }
        else BigTile(stringResource(R.string.period_start), Glyphs.PeriodStart, TileRed, null, p != null) {
            Store.update { if (p != null) it.removePeriod(p) else it.startPeriod(d) }
        }
        val ended = endable?.end == d
        BigTile(stringResource(R.string.period_end), Glyphs.PeriodEnd, TileRed, null, ended, endable != null) {
            Store.update { data ->
                if (ended) data.copy(periods = data.periods.map { if (it == endable) it.copy(end = null) else it }) else data.endPeriod(d)
            }
        }
    }
}

@Composable
private fun TemperatureCard(d: LocalDate, value: Double?) = Column(Modifier.fillMaxWidth().tile(value != null, TileGreen).padding(10.dp)) {
    Stepper(d, R.string.temperature, "°C", value, 2, 34.0..43.0, listOf(.05, .1, .5, 1.0), { it.temperature }, 36.6,
        { Disc(Glyphs.Thermometer, TileGreen) }) { v -> edit(d) { it.copy(temperature = v) } }
}

/**
 * A number to type, or to reach with the step buttons. They start from the last value before this day, which is
 * usually close; one more button saves that value as it is.
 */
@Composable
private fun Stepper(
    d: LocalDate, label: Int, unit: String, value: Double?, decimals: Int, range: ClosedFloatingPointRange<Double>, steps: List<Double>,
    of: (DayLog) -> Double?, usual: Double, icon: @Composable () -> Unit, onChange: (Double?) -> Unit,
) {
    val start = remember(d, Store.data.logs) {
        Store.data.logs.entries.filter { it.key < d && of(it.value) != null }.maxByOrNull { it.key }?.let { of(it.value) } ?: usual
    }
    var taps by remember(d) { mutableIntStateOf(0) } // a tap replaces the typed text
    val set = { v: Double? -> onChange(v?.let { (Math.round(it * 100) / 100.0).coerceIn(range) }); taps++ }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        icon()
        key(taps) { NumberField(d, label, unit, value, decimals, range, Modifier.weight(1f), start.show(decimals), onChange) }
        if (value == null) Button({ set(start) }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 14.dp)) {
            Text(stringResource(R.string.save_value, start.show(decimals)), fontSize = 14.sp)
        } else IconButton({ set(null) }) { Glyph(Glyphs.Close, stringResource(R.string.clear_value), Modifier.size(22.dp)) }
    }
    for (sign in listOf(-1, 1)) Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
        steps.forEach { s ->
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(LocalPalette.current.head)
                    .clickable(role = Role.Button) { set((value ?: start) + sign * s) }, Alignment.Center,
            ) { Text((if (sign < 0) "−" else "+") + s.show(2), color = LocalPalette.current.accent, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        }
    }
}

/** What opens when a tile is tapped. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TileEditor(t: Tile, d: LocalDate, onDone: () -> Unit) {
    val log = Store.data.log(d)
    Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp).padding(bottom = 20.dp), Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Disc(t.icon, t.color)
            Text(stringResource(t.label), Modifier.padding(start = 12.dp), fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        when (t) {
            Tile.SYMPTOMS -> Chips { Symptom.entries.forEach { s -> Chip("${s.emoji} ${stringResource(s.label)}", s in log.symptoms) { edit(d) { it.copy(symptoms = it.symptoms.toggle(s)) } } } }
            Tile.MOOD -> Chips { Mood.entries.forEach { m -> Chip("${m.emoji} ${stringResource(m.label)}", m in log.moods) { edit(d) { it.copy(moods = it.moods.toggle(m)) } } } }
            // Only one of these can be chosen, so choosing it is all there is to do.
            Tile.FLOW -> Chips { Flow.entries.forEach { f -> Chip(stringResource(f.label), log.flow == f, cellColor(f)) { edit(d) { it.copy(flow = f.takeIf { _ -> it.flow != f }) }; onDone() } } }
            Tile.LOVE -> Chips { Love.entries.forEach { v -> Chip(stringResource(v.label), log.love == v) { edit(d) { it.copy(love = v.takeIf { _ -> it.love != v }) }; onDone() } } }
            Tile.WEIGHT -> Column { Stepper(d, R.string.weight, "kg", log.weight, 1, 20.0..400.0, listOf(.1, .5, 1.0, 5.0), { it.weight }, 60.0, {}) { v -> edit(d) { it.copy(weight = v) } } }
            Tile.NOTE -> OutlinedTextField(log.note, { text -> edit(d) { it.copy(note = text) } }, Modifier.fillMaxWidth(), minLines = 3,
                label = { Text(stringResource(R.string.note)) }, shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
        }
        if (t != Tile.FLOW && t != Tile.LOVE) Button(onDone, Modifier.fillMaxWidth().height(48.dp)) { Text(stringResource(R.string.done), fontSize = 16.sp) }
    }
}

private fun <T> Set<T>.toggle(v: T) = if (v in this) this - v else this + v

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(content: @Composable FlowRowScope.() -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun Chip(text: String, on: Boolean, color: Color = LocalPalette.current.bar, onClick: () -> Unit) = Box(
    Modifier.clip(CircleShape).background(if (on) color else LocalPalette.current.head)
        .border(1.5.dp, if (on) LocalPalette.current.accent else Color.Transparent, CircleShape)
        .clickable(role = Role.Checkbox, onClick = onClick).semantics { selected = on }
        .heightIn(min = 46.dp).padding(horizontal = 16.dp), Alignment.Center,
) { Text(text, fontSize = 15.sp, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal) }

/** Saves only sensible values; anything else is shown as an error and not saved. */
@Composable
private fun NumberField(d: LocalDate, label: Int, unit: String, value: Double?, decimals: Int, range: ClosedFloatingPointRange<Double>, modifier: Modifier, hint: String, onChange: (Double?) -> Unit) {
    var text by remember(d) { mutableStateOf(value?.show(decimals) ?: "") }
    val number = text.replace(',', '.').toDoubleOrNull()
    val bad = text.isNotBlank() && (number == null || number !in range)
    OutlinedTextField(text, {
        text = it.take(6)
        val n = text.replace(',', '.').toDoubleOrNull()
        if (text.isBlank()) onChange(null) else if (n != null && n in range) onChange(n)
    }, modifier, label = { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) }, suffix = { Text(unit) },
        textStyle = LocalTextStyle.current.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
        placeholder = { Text(hint, color = InkSoft.copy(alpha = .6f), fontSize = 20.sp) }, isError = bad, singleLine = true,
        supportingText = if (bad) ({ Text("${range.start.toInt()}–${range.endInclusive.toInt()}") }) else null,
        shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}
