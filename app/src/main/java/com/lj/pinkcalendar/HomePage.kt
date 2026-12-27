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
import androidx.compose.ui.graphics.Brush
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
        Text(c.today.format("EEEE d MMM yyyy"), Modifier.padding(top = 18.dp, bottom = 8.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        CycleRing(c, { ui.day = it }, Modifier.widthIn(max = 420.dp).fillMaxWidth(.78f))
        Text(status(c), Modifier.padding(horizontal = 24.dp, vertical = 10.dp), color = InkSoft, fontSize = 15.sp, textAlign = TextAlign.Center)
        TodayCard(c) { ui.day = c.today }
        Assistant(c)
        Suggested(ui, c)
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

@Composable
private fun TodayCard(c: Cycles, onEdit: () -> Unit) {
    val p = LocalPalette.current
    val log = Store.data.log(c.today)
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

@Composable
private fun Assistant(c: Cycles) {
    val on = Store.data.settings.smart
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.assistant), Modifier.weight(1f), fontSize = 17.sp)
        Switch(on, { v -> Store.settings { it.copy(smart = v) } })
    }
    if (!on) return
    val info = c.info(c.today)
    val lines = buildList {
        if (c.stale || info.cycleDay == null) add(stringResource(R.string.tip_start)) else {
            add(stringResource(tip(info, c)))
            val likely = c.likely(info.cycleDay).map { "${it.emoji} ${stringResource(it.label)}" }
            if (likely.isNotEmpty()) add(stringResource(R.string.tip_likely, likely.joinToString(", ")))
            if (c.finished.isNotEmpty()) add(pluralStringResource(R.plurals.tip_learned, c.finished.size, c.finished.size, c.cycleLength))
        }
    }
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFF1ECF7)).padding(14.dp), Arrangement.spacedBy(8.dp),
    ) { lines.forEach { Text(it, fontSize = 15.sp, lineHeight = 21.sp) } }
}

private fun tip(i: DayInfo, c: Cycles): Int = when {
    i.kind == Kind.PERIOD -> R.string.tip_period
    i.kind == Kind.OVULATION -> R.string.tip_ovulation
    i.kind == Kind.FERTILE -> R.string.tip_fertile
    c.lateBy > 0 -> R.string.tip_late
    c.today < c.ovulation -> R.string.tip_follicular
    c.daysLeft!! <= 5 -> R.string.tip_pms
    else -> R.string.tip_luteal
}

/** Articles that fit the current part of the cycle. */
@Composable
private fun Suggested(ui: Ui, c: Cycles) {
    val articles = articles()
    val info = c.info(c.today)
    val ids = when {
        c.stale || c.lateBy > 0 -> listOf("irregular", "doctor")
        info.kind == Kind.PERIOD -> listOf("cramps", "hygiene", "doctor")
        info.kind == Kind.FERTILE || info.kind == Kind.OVULATION -> listOf("fertile", "temperature")
        info.kind == Kind.LOW && c.today > c.ovulation -> listOf("pms", "phases")
        else -> listOf("phases", "fertile")
    }
    Column(
        Modifier.padding(horizontal = 10.dp, vertical = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFE6F1F4), BannerEnd))).padding(vertical = 10.dp),
    ) {
        Text("📖  " + stringResource(R.string.suggested), Modifier.padding(horizontal = 14.dp, vertical = 4.dp), fontSize = 16.sp, fontWeight = FontWeight.Medium)
        ids.forEach { id ->
            val i = articles.indexOfFirst { it.id == id }
            if (i >= 0) Row(
                Modifier.fillMaxWidth().clickable { ui.article = i; ui.tab = Tab.ARTICLES }.heightIn(min = 48.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(articles[i].emoji, fontSize = 20.sp)
                Text(articles[i].title, Modifier.weight(1f).padding(horizontal = 12.dp), fontSize = 15.sp)
                Glyph(Glyphs.Forward, null, Modifier.size(16.dp))
            }
        }
    }
}
