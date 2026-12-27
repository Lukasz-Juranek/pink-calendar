package com.lj.pinkcalendar

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit

/** Months in the scrolling calendar: a year back (or to the first record) up to a year ahead. */
private fun months(today: LocalDate): List<YearMonth> {
    val data = Store.data
    val now = YearMonth.from(today)
    val oldest = listOfNotNull(data.periods.firstOrNull()?.start, data.logs.keys.minOrNull()).minOrNull()
    val first = minOf(now.minusYears(1), oldest?.let(YearMonth::from) ?: now)
    return (0..ChronoUnit.MONTHS.between(first, now.plusYears(1))).map { first.plusMonths(it) }
}

@Composable
private fun weekdays(): List<DayOfWeek> {
    val first = firstWeekday()
    return (0L..6L).map { first.plus(it) }
}

@Composable
fun CalendarPage(ui: Ui, c: Cycles) {
    val months = months(c.today)
    val state = ui.months ?: LazyListState(months.indexOf(YearMonth.from(c.today))).also { ui.months = it }
    val scope = rememberCoroutineScope()
    ui.year?.let { year ->
        return YearPage(ui, c, year, months) { month ->
            ui.year = null
            scope.launch { state.scrollToItem(months.indexOf(month).coerceAtLeast(0)) }
        }
    }
    val visible = months[state.firstVisibleItemIndex.coerceIn(months.indices)]
    Column {
        TopBar("${visible.year}", onBack = { ui.year = visible.year }, below = {
            FixedText { Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                weekdays().forEach { d ->
                    Text(d.getDisplayName(TextStyle.SHORT, locale()).trimEnd('.').replaceFirstChar { it.titlecase(locale()) },
                        Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 15.sp, maxLines = 1)
                }
            } }
        }) {
            BarIcon(Glyphs.History, R.string.history) { ui.panel = Panel.History }
            BarIcon(Glyphs.Today, R.string.go_today) {
                scope.launch { state.animateScrollToItem(months.indexOf(YearMonth.from(c.today))) }
            }
            BarIcon(Glyphs.Search, R.string.search) { ui.panel = Panel.Search }
            BellIcon(ui, c)
        }
        Box(Modifier.weight(1f).floral(LocalPalette.current)) {
            LazyColumn(state = state, contentPadding = PaddingValues(bottom = 76.dp)) {
                items(months, { it.toString() }) { FixedText { Month(it, c) { d -> ui.day = d } } }
            }
            Banner(ui, c, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun Month(month: YearMonth, c: Cycles, onDay: (LocalDate) -> Unit) = Column(Modifier.padding(horizontal = 1.dp)) {
    Text(month.atDay(1).format("LLLL  yyyy").uppercase(locale()), Modifier.padding(start = 4.dp, top = 10.dp, bottom = 8.dp),
        fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = .4.sp)
    val before = weekdays().indexOf(month.atDay(1).dayOfWeek)
    for (week in 0 until (before + month.lengthOfMonth() + 6) / 7) Row {
        for (i in 0..6) {
            val n = week * 7 + i - before + 1
            if (n in 1..month.lengthOfMonth()) month.atDay(n).let { d -> Day(d, c, Modifier.weight(1f)) { onDay(d) } }
            else Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Day(d: LocalDate, c: Cycles, modifier: Modifier, onClick: () -> Unit) {
    val info = c.info(d)
    val log = Store.data.log(d)
    val today = d == c.today
    val label = d.format("d MMMM") + kindLabel(info.kind)?.let { ", " + stringResource(it) }.orEmpty()
    Box(
        modifier.padding(1.5.dp).aspectRatio(.77f).clip(Leaf)
            .dayBackground(info.kind, log.flow)
            .border(2.dp, if (today) Color(0xFF2E2A2E) else Color.White, Leaf)
            .clickable(onClick = onClick).semantics { contentDescription = label },
    ) {
        Row(Modifier.padding(start = 6.dp, top = 5.dp)) {
            Text("${d.dayOfMonth}", fontSize = 18.sp, lineHeight = 20.sp, fontWeight = if (today) FontWeight.Bold else FontWeight.Normal)
            if (info.cycleDay != null && info.cycleDay < 100) Text("${info.cycleDay}", Modifier.padding(start = 2.dp), color = CycleDayInk, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
        }
        if (log.love != null) Canvas(Modifier.padding(start = 5.dp, top = 28.dp).size(13.dp)) { heart(center, size.width) }
        // A dot for anything else written down that day.
        if (!log.copy(love = null, flow = null).isEmpty) Box(
            Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 8.dp).size(6.dp).background(Color(0xFF3F7FBF), RoundedCornerShape(3.dp)))
        when (info.kind) {
            Kind.FERTILE, Kind.LOW, Kind.OVULATION -> Marker(info.kind, Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 3.dp).size(16.dp))
            else -> if (log.flow != null && info.kind != Kind.PERIOD) // Spotting.
                Box(Modifier.align(Alignment.BottomEnd).padding(5.dp).size(8.dp).background(dotColor(log.flow), RoundedCornerShape(4.dp)))
        }
    }
}

fun cellColor(flow: Flow?) = when (flow) {
    Flow.LIGHT -> PeriodLight
    Flow.HEAVY -> PeriodHeavy
    else -> PeriodRed
}

private fun Modifier.dayBackground(kind: Kind, flow: Flow?) = drawBehind {
    when (kind) {
        Kind.PERIOD -> drawRect(cellColor(flow))
        Kind.PREDICTED -> stripes(Path().apply { addOutline(Leaf.createOutline(size, layoutDirection, this@drawBehind)) }, Color(0xFFEBA598), 6)
        else -> drawRect(Color.White)
    }
}

fun kindLabel(k: Kind): Int? = when (k) {
    Kind.NONE, Kind.LOW -> null
    Kind.PERIOD -> R.string.kind_period
    Kind.PREDICTED -> R.string.kind_predicted
    Kind.FERTILE -> R.string.kind_fertile
    Kind.OVULATION -> R.string.kind_ovulation
}

@Composable
private fun Banner(ui: Ui, c: Cycles, modifier: Modifier) = Row(
    modifier.padding(4.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
        .background(Brush.horizontalGradient(listOf(BannerStart, BannerEnd))).heightIn(min = 52.dp).padding(start = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val chance = if (c.daysLeft == null || c.lateBy > 0) "" else ". " + stringResource(R.string.chance, stringResource(c.info(c.today).chance.label)) + "."
    Text(status(c) + chance, Modifier.weight(1f).padding(vertical = 6.dp), color = Color(0xFF1D1B20), fontSize = 15.sp, lineHeight = 20.sp)
    IconButton({ ui.panel = Panel.Legend }) { Glyph(Glyphs.More, stringResource(R.string.legend), Modifier.size(24.dp), Color.White) }
}

/** Twelve small months at once. */
@Composable
private fun YearPage(ui: Ui, c: Cycles, year: Int, months: List<YearMonth>, onMonth: (YearMonth) -> Unit) = Column {
    TopBar("$year", onBack = { ui.year = null }) {
        if (year > months.first().year) BarIcon(Glyphs.Back, R.string.previous) { ui.year = year - 1 }
        if (year < months.last().year) BarIcon(Glyphs.Forward, R.string.next) { ui.year = year + 1 }
    }
    val weekdays = weekdays()
    Column(Modifier.fillMaxSize().floral(LocalPalette.current).verticalScroll(rememberScrollState()).padding(4.dp)) {
        for (row in 0..3) Row {
            for (col in 1..3) {
                val month = YearMonth.of(year, row * 3 + col)
                val known = month in months.first()..months.last()
                Column(
                    Modifier.weight(1f).padding(3.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = if (known) 1f else .5f))
                        .clickable(known) { onMonth(month) }.padding(6.dp),
                ) {
                    Text(month.atDay(1).format("LLLL").replaceFirstChar { it.titlecase(locale()) }, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Canvas(Modifier.padding(top = 4.dp).fillMaxWidth().aspectRatio(7f / 6f)) {
                        val cell = size.width / 7
                        val before = weekdays.indexOf(month.atDay(1).dayOfWeek)
                        for (n in 1..month.lengthOfMonth()) {
                            val d = month.atDay(n)
                            val slot = before + n - 1
                            val at = Offset((slot % 7 + .5f) * cell, (slot / 7 + .5f) * cell)
                            when (val kind = c.info(d).kind) {
                                Kind.PERIOD -> drawCircle(dotColor(Store.data.log(d).flow), cell * .4f, at)
                                Kind.PREDICTED -> drawCircle(DotRed, cell * .32f, at, style = Stroke(cell * .13f))
                                Kind.FERTILE, Kind.OVULATION -> drawCircle(if (kind == Kind.OVULATION) Violet else Color(0xFFBFA3D1), cell * .4f, at)
                                else -> drawCircle(Track, cell * .4f, at)
                            }
                            if (d == c.today) drawCircle(Color(0xFF2E2A2E), cell * .47f, at, style = Stroke(cell * .1f))
                        }
                    }
                }
            }
        }
    }
}
