package com.lj.pinkcalendar

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

@Composable
fun OverviewPage(ui: Ui, c: Cycles) = Column {
    TopBar(stringResource(R.string.tab_overview)) {
        BarIcon(Glyphs.History, R.string.history) { ui.panel = Panel.History }
        BellIcon(ui, c)
    }
    Column(Modifier.fillMaxSize().floral(LocalPalette.current).verticalScroll(rememberScrollState()).padding(10.dp), Arrangement.spacedBy(10.dp)) {
        val done = c.finished
        val logs = Store.data.logs
        val since = c.today.minusDays(90)
        fun series(value: (DayLog) -> Double?) = logs.filterKeys { it > since && it <= c.today }.toSortedMap().mapNotNull { (d, l) -> value(l)?.let { d to it } }
        Card(R.string.temperature_90) { Trend(series { it.temperature }, "°C", 2, .5) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(R.string.avg_cycle, "${c.cycleLength}", Modifier.weight(1f))
            Tile(R.string.avg_period, "${c.periodLength}", Modifier.weight(1f))
        }
        if (done.size >= 2) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(R.string.shortest, "${done.minOf { it.length }}", Modifier.weight(1f))
            Tile(R.string.longest, "${done.maxOf { it.length }}", Modifier.weight(1f))
        }
        Card(R.string.cycles) { if (done.isEmpty()) Empty(R.string.cycles_empty) else CycleBars(done.takeLast(12).asReversed()) }

        val symptoms = logs.filterKeys { it > since }.values.flatMap { it.symptoms }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(6)
        Card(R.string.symptoms_90) { if (symptoms.isEmpty()) Empty(R.string.symptoms_empty) else SymptomBars(symptoms.map { it.key to it.value }) }

        Card(R.string.weight_90) { Trend(series { it.weight }, "kg", 1, 2.0) }
    }
}

@Composable
private fun Tile(label: Int, value: String, modifier: Modifier) = Column(
    modifier.shadow(2.dp, RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp),
) {
    Text(stringResource(label), color = InkSoft, fontSize = 13.sp)
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold)
        Text(pluralStringResource(R.plurals.unit_days, value.toInt()), Modifier.padding(start = 6.dp, bottom = 6.dp), color = InkSoft, fontSize = 14.sp)
    }
}

@Composable
private fun Card(title: Int, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp),
) {
    Text(stringResource(title), Modifier.padding(bottom = 10.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold)
    content()
}

@Composable
private fun Empty(text: Int) = Text(stringResource(text), color = InkSoft, fontSize = 14.sp, lineHeight = 20.sp)

/** One bar per cycle: its period, then the rest, with the estimated ovulation marked. Newest first. */
@Composable
private fun CycleBars(cycles: List<CycleStat>) {
    val longest = cycles.maxOf { it.length }
    cycles.forEach { s ->
        val days = pluralStringResource(R.plurals.days, s.length, s.length)
        val label = "${s.start.format("d MMMM yyyy")}: $days, ${stringResource(R.string.kind_period)} ${s.bleeding}"
        Row(Modifier.fillMaxWidth().heightIn(min = 26.dp).semantics(mergeDescendants = true) { contentDescription = label }, verticalAlignment = Alignment.CenterVertically) {
            Text(s.start.format("d MMM"), Modifier.width(58.dp), color = InkSoft, fontSize = 13.sp, maxLines = 1)
            Canvas(Modifier.weight(1f).height(14.dp)) {
                val day = size.width / longest
                val r = CornerRadius(4.dp.toPx())
                val split = s.bleeding * day
                drawPath(Path().apply {
                    addRoundRect(RoundRect(split, 0f, s.length * day, size.height, topRightCornerRadius = r, bottomRightCornerRadius = r))
                }, Track)
                drawRect(ChartRed, size = Size(split - 2.dp.toPx(), size.height))
                val at = Offset((s.length - Cycles.LUTEAL + .5f) * day, size.height / 2)
                drawCircle(Color.White, 6.dp.toPx(), at)
                drawCircle(ChartViolet, 4.dp.toPx(), at)
            }
            Text("${s.length}", Modifier.width(34.dp), fontSize = 14.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
        }
    }
    Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(16.dp)) {
        Key(ChartRed, R.string.kind_period)
        Key(ChartViolet, R.string.kind_ovulation)
    }
}

@Composable
private fun Key(color: Color, label: Int) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(10.dp).background(color, RoundedCornerShape(5.dp)))
    Text(stringResource(label), Modifier.padding(start = 6.dp), color = InkSoft, fontSize = 13.sp)
}

@Composable
private fun SymptomBars(items: List<Pair<Symptom, Int>>) {
    val most = items.maxOf { it.second }
    items.forEach { (s, n) ->
        Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${s.emoji} ${stringResource(s.label)}", Modifier.width(140.dp), fontSize = 14.sp, maxLines = 1)
            Box(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth(n / most.toFloat()).height(12.dp).background(ChartViolet, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)))
            }
            Text("$n", Modifier.width(34.dp), fontSize = 14.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
        }
    }
}

/** A line of measurements. Shows the latest value; tap the plot to read any other. */
@Composable
private fun Trend(points: List<Pair<LocalDate, Double>>, unit: String, decimals: Int, minSpan: Double) {
    if (points.size < 2) return Empty(R.string.trend_empty)
    var picked by remember(points) { mutableIntStateOf(points.lastIndex) }
    val (date, value) = points[picked]
    // Whole or half steps, and never so tight that noise looks like a trend.
    val low = floor(points.minOf { it.second } / minSpan) * minSpan
    val high = ceil(points.maxOf { it.second } / minSpan) * minSpan
    val top = if (high - low < minSpan) low + minSpan else high
    val first = points.first().first
    val span = Cycles.days(first, points.last().first).coerceAtLeast(1)

    Row(verticalAlignment = Alignment.Bottom) {
        Text("${value.show(decimals)} $unit", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Text(date.format("d MMMM"), Modifier.padding(start = 8.dp, bottom = 2.dp), color = InkSoft, fontSize = 14.sp)
    }
    Row(Modifier.padding(top = 10.dp).height(130.dp)) {
        Column(Modifier.fillMaxHeight().padding(end = 6.dp), Arrangement.SpaceBetween, Alignment.End) {
            listOf(top, (top + low) / 2, low).forEach { Text(it.show(decimals), color = InkSoft, fontSize = 11.sp, lineHeight = 12.sp) }
        }
        fun x(d: LocalDate, width: Float, pad: Float) = pad + (width - 2 * pad) * Cycles.days(first, d) / span
        Canvas(Modifier.weight(1f).fillMaxHeight().pointerInput(points) {
            detectTapGestures { p -> picked = points.indices.minBy { abs(x(points[it].first, size.width.toFloat(), 6.dp.toPx()) - p.x) } }
        }) {
            val pad = 6.dp.toPx()
            fun y(v: Double) = pad + (size.height - 2 * pad) * ((top - v) / (top - low)).toFloat()
            listOf(top, (top + low) / 2, low).forEach { drawLine(Hairline, Offset(0f, y(it)), Offset(size.width, y(it)), 1.dp.toPx()) }
            val line = Path()
            points.forEachIndexed { i, (d, v) -> if (i == 0) line.moveTo(x(d, size.width, pad), y(v)) else line.lineTo(x(d, size.width, pad), y(v)) }
            val at = Offset(x(date, size.width, pad), y(value))
            drawLine(Color(0xFFB9AFB6), Offset(at.x, 0f), Offset(at.x, size.height), 1.dp.toPx())
            drawPath(line, ChartRed, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            // A dot on every measured day; the line alone would hide the gaps.
            points.forEach { (d, v) -> drawCircle(ChartRed, 2.5.dp.toPx(), Offset(x(d, size.width, pad), y(v))) }
            drawCircle(Color.White, 6.dp.toPx(), at)
            drawCircle(ChartRed, 4.dp.toPx(), at)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.SpaceBetween) {
        Spacer(Modifier.width(30.dp))
        Text(first.format("d MMM"), color = InkSoft, fontSize = 11.sp)
        Spacer(Modifier.weight(1f))
        Text(points.last().first.format("d MMM"), color = InkSoft, fontSize = 11.sp)
    }
}
