package com.lj.pinkcalendar

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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

/** Last, current and next month; older days are in the period history and search. */
private fun months(today: LocalDate) = YearMonth.from(today).let { listOf(it.minusMonths(1), it, it.plusMonths(1)) }

private const val CURRENT = 1

@Composable
private fun weekdays(): List<DayOfWeek> {
    val first = firstWeekday()
    return (0L..6L).map { first.plus(it) }
}

@Composable
fun CalendarPage(ui: Ui, c: Cycles) {
    val months = months(c.today)
    val state = ui.months ?: LazyListState(CURRENT).also { ui.months = it }
    val scope = rememberCoroutineScope()
    Column {
        TopBar(stringResource(R.string.tab_calendar), below = {
            FixedText { Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                weekdays().forEach { d ->
                    Text(d.getDisplayName(TextStyle.SHORT, locale()).trimEnd('.').replaceFirstChar { it.titlecase(locale()) },
                        Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 15.sp, maxLines = 1)
                }
            } }
        }) {
            val accent = LocalPalette.current.accent
            Box(
                Modifier.height(40.dp).clip(CircleShape).background(accent)
                    .clickable(role = Role.Button) { scope.launch { state.animateScrollToItem(CURRENT) } }.padding(horizontal = 18.dp), Alignment.Center,
            ) { FixedText { Text(stringResource(R.string.go_today), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) } }
            BarIcon(Glyphs.History, R.string.history) { ui.panel = Panel.History }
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
    val label = d.format("d MMMM") + kindLabel(info.kind)?.let { ", " + stringResource(it) }.orEmpty() +
        log.temperature?.let { ", ${it.show(2)} °C" }.orEmpty()
    Box(
        modifier.padding(1.5.dp).aspectRatio(.77f).clip(Leaf)
            .dayBackground(info.kind, log.flow)
            .border(if (today) 3.dp else 2.dp, if (today) Color(0xFF2E2A2E) else Color.White, Leaf)
            .clickable(onClick = onClick).semantics { contentDescription = label },
    ) {
        Row(Modifier.padding(start = 6.dp, top = 5.dp)) {
            Text("${d.dayOfMonth}", fontSize = 18.sp, lineHeight = 20.sp, fontWeight = if (today) FontWeight.Bold else FontWeight.Normal)
            if (info.cycleDay != null && info.cycleDay < 100) Text("${info.cycleDay}", Modifier.padding(start = 2.dp), color = CycleDayInk, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false)
        }
        // The value itself, so days without a measurement stand out by their empty spot.
        log.temperature?.let {
            Text(it.show(2), Modifier.align(Alignment.TopEnd).padding(top = 26.dp, end = 4.dp).background(TemperatureYellow, RoundedCornerShape(5.dp))
                .padding(horizontal = 3.dp, vertical = 1.dp), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.2).sp, maxLines = 1, softWrap = false)
        }
        Row(Modifier.align(Alignment.BottomStart).padding(start = 5.dp, bottom = 4.dp).height(13.dp), Arrangement.spacedBy(1.dp), Alignment.CenterVertically) {
            if (log.love != null) Canvas(Modifier.size(13.dp)) { heart(center, size.width) }
            // A dot for a mood, symptom, weight or note.
            if (!log.copy(love = null, flow = null, temperature = null).isEmpty) Box(
                Modifier.padding(start = if (log.love == null) 4.dp else 0.dp).size(6.dp).background(Color(0xFF3F7FBF), CircleShape))
        }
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
