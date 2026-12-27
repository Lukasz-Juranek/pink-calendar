package com.lj.pinkcalendar

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.*

@Composable
fun HomePage(ui: Ui, c: Cycles) = Column {
    TopBar(stringResource(R.string.app_name)) {
        BarIcon(Glyphs.History, R.string.history) { ui.panel = Panel.History }
        BellIcon(ui, c)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(c.today.format("EEEE d MMM yyyy"), Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Temperature(Store.data.log(c.today).temperature) { ui.day = c.today }
        }
        CycleRing(c, { ui.day = it }, Modifier.widthIn(max = 420.dp).fillMaxWidth(.86f))
        Text(status(c), Modifier.padding(horizontal = 24.dp, vertical = 8.dp), color = InkSoft, fontSize = 15.sp, textAlign = TextAlign.Center)
        TodayCard(c) { ui.day = c.today }
        Spacer(Modifier.height(16.dp))
    }
}

/** One line on what comes next. */
@Composable
fun status(c: Cycles): String = when {
    c.daysLeft == null -> stringResource(R.string.no_period_yet)
    c.stale -> stringResource(R.string.stale)
    c.open != null -> stringResource(R.string.period_day, Cycles.days(c.open.start, c.today) + 1)
    c.lateBy > 0 -> pluralStringResource(R.plurals.notice_late, c.lateBy, c.lateBy)
    c.daysLeft == 0 -> stringResource(R.string.notice_today)
    else -> pluralStringResource(R.plurals.days_left, c.daysLeft, c.daysLeft) + " · " + c.next!!.format("d MMMM")
}

/** The days on the ring: this cycle and the first days of the next period. */
fun ringDays(c: Cycles): List<LocalDate> {
    val start = c.last?.start?.takeIf { !c.stale } ?: return emptyList()
    val count = Cycles.days(start, c.next!!) + min(4, c.periodLength)
    return (0 until count).map { start.plusDays(it.toLong()) }
}

private const val SWEEP = 339f // leaves a gap before the top, so the start is easy to find

@Composable
private fun CycleRing(c: Cycles, onDay: (LocalDate) -> Unit, modifier: Modifier) {
    val days = remember(c) { ringDays(c) }
    val step = SWEEP / max(1, days.size - 1)
    val hint = stringResource(R.string.ring_hint)
    Box(modifier.aspectRatio(1f), Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = hint }.pointerInput(days) {
                detectTapGestures { p ->
                    val dx = p.x - size.width / 2f
                    val dy = p.y - size.height / 2f
                    if (days.isEmpty() || hypot(dx, dy) < size.width * .36f) return@detectTapGestures
                    val angle = (Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 450f) % 360f
                    // The gap belongs to whichever end is closer.
                    val i = if (angle > SWEEP + (360f - SWEEP) / 2) 0 else (angle / step).roundToInt().coerceAtMost(days.lastIndex)
                    onDay(days[i])
                }
            }
        ) {
            val r = size.minDimension / 2
            val band = r * .197f
            val mid = r - band / 2
            drawArc(Track, -90f, SWEEP, false, Offset(center.x - mid, center.y - mid), Size(mid * 2, mid * 2), style = Stroke(band, cap = StrokeCap.Round))
            val ring = r * .65f
            drawCircle(RingViolet, ring, style = Stroke(r * .058f))

            fun at(angle: Float, radius: Float): Offset {
                val a = Math.toRadians(angle - 90.0)
                return Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
            }
            // Long cycles get smaller marks, so they never overlap.
            val mark = min(r * .143f, mid * Math.toRadians(step.toDouble()).toFloat() * .88f)
            if (days.isEmpty()) for (i in 0 until 28) marker(Kind.LOW, at(i * SWEEP / 27, mid), r * .143f, i * SWEEP / 27 - 180f)
            days.forEachIndexed { i, d ->
                val angle = i * step
                val info = c.info(d)
                if (info.kind == Kind.PERIOD) drawCircle(dotColor(Store.data.log(d).flow), mark / 2, at(angle, mid))
                else marker(info.kind, at(angle, mid), mark, angle - 180f)
            }
            val now = days.indexOf(c.today)
            if (now >= 0) rotate(now * step) {
                val tip = center.y - ring - r * .125f
                val base = center.y - ring
                drawPath(Path().apply {
                    moveTo(center.x, tip); lineTo(center.x + r * .075f, base); lineTo(center.x - r * .075f, base); close()
                }, RingViolet)
            }
        }
        FixedText { Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val day = c.info(c.today).cycleDay?.takeIf { !c.stale }
            Text(stringResource(R.string.cycle_day), fontSize = 20.sp)
            Text(day?.toString() ?: "–", color = RingViolet, fontSize = 52.sp, lineHeight = 54.sp)
            if (c.open != null && c.open.start != c.today) Pill(stringResource(R.string.period_end)) { Store.update { it.endPeriod(c.today) } }
            else if (c.periodAt(c.today) == null) Pill(stringResource(R.string.period_start)) { Store.update { it.startPeriod(c.today) } }
            else Pill(stringResource(R.string.change)) { onDay(c.today) }
        } }
    }
}

fun dotColor(flow: Flow?) = when (flow) {
    Flow.LIGHT -> Color(0xFFF0A0A5)
    Flow.HEAVY -> Color(0xFFC63E50)
    else -> DotRed
}

@Composable
private fun Pill(text: String, onClick: () -> Unit) = Box(
    Modifier.height(33.dp).clip(CircleShape).background(Color.White).border(2.dp, Color(0xFFABA2A9), CircleShape)
        .clickable(onClick = onClick).padding(horizontal = 11.dp), Alignment.Center,
) { Text(text, fontSize = 14.sp) }

/** Today's temperature; until it is measured, a filled button asking for it. Opens the day, where it is the first field. */
@Composable
private fun Temperature(value: Double?, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (value == null) p.accent else p.head)
            .border(1.5.dp, p.accent, CircleShape).clickable(onClick = onClick).padding(horizontal = 14.dp), Alignment.Center,
    ) {
        Text(value?.let { "🌡️ ${it.show(2)} °C" } ?: ("+ " + stringResource(R.string.temperature)),
            color = if (value == null) Color.White else Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun TodayCard(c: Cycles, onEdit: () -> Unit) {
    val p = LocalPalette.current
    val log = Store.data.log(c.today).copy(temperature = null) // shown at the top
    Row(
        Modifier.padding(horizontal = 6.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.head)
            .clickable(onClick = onEdit).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val info = c.info(c.today)
        Marker(if (info.kind == Kind.NONE) Kind.LOW else info.kind, Modifier.size(34.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (log.isEmpty) Text(stringResource(R.string.how_today), fontSize = 15.sp)
            else Text(summary(log), fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (info.cycleDay != null && c.lateBy == 0) Text(
                stringResource(R.string.chance, stringResource(info.chance.label)), color = InkSoft, fontSize = 13.sp)
        }
        Box(Modifier.shadow(4.dp, CircleShape).size(42.dp).background(p.accent, CircleShape), Alignment.Center) {
            Glyph(Glyphs.Pencil, stringResource(R.string.edit_day), Modifier.size(22.dp), Color.White)
        }
    }
}

val Chance.label get() = when (this) {
    Chance.LOW -> R.string.chance_low
    Chance.MEDIUM -> R.string.chance_medium
    Chance.HIGH -> R.string.chance_high
}

/** A day's notes in one line. */
@Composable
fun summary(log: DayLog): String {
    val r = LocalContext.current.resources
    return buildList {
        log.moods.forEach { add("${it.emoji} ${r.getString(it.label)}") }
        log.symptoms.forEach { add("${it.emoji} ${r.getString(it.label)}") }
        log.flow?.let { add("${r.getString(R.string.flow)}: ${r.getString(it.label)}") }
        log.love?.let { add("💗 ${r.getString(it.label)}") }
        log.temperature?.let { add("${it.show(2)} °C") }
        log.weight?.let { add("${it.show(1)} kg") }
        if (log.note.isNotBlank()) add(log.note.trim())
    }.joinToString(" · ")
}
