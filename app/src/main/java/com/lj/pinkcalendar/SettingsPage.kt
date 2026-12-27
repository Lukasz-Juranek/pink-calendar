package com.lj.pinkcalendar

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun SettingsPage(c: Cycles, actions: Actions) = Column {
    val s = Store.data.settings
    val context = LocalContext.current
    var time by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }
    val remind = { f: (Settings) -> Settings -> Store.settings(f); Reminders.schedule(context) }
    val turnOn = { on: Boolean -> if (on) actions.askNotifications() }

    TopBar(stringResource(R.string.tab_settings))
    Column(Modifier.fillMaxSize().floral(LocalPalette.current).verticalScroll(rememberScrollState()).padding(10.dp), Arrangement.spacedBy(10.dp)) {
        Group(R.string.my_cycle) {
            Toggle(R.string.assistant, R.string.assistant_about, s.smart) { v -> Store.settings { it.copy(smart = v) } }
            // With the assistant on and enough history these two are only a starting point.
            Stepper(R.string.cycle_length, s.cycleLength, CYCLE_RANGE) { v -> Store.settings { it.copy(cycleLength = v) } }
            Stepper(R.string.period_length, s.periodLength, PERIOD_RANGE) { v -> Store.settings { it.copy(periodLength = v) } }
            if (s.smart && c.finished.isNotEmpty()) Hint(stringResource(R.string.lengths_learned, c.cycleLength, c.periodLength))
        }
        Group(R.string.reminders) {
            Toggle(R.string.remind_period, R.string.remind_period_about, s.remindPeriod) { v -> remind { it.copy(remindPeriod = v) }; turnOn(v) }
            Toggle(R.string.remind_fertile, null, s.remindFertile) { v -> remind { it.copy(remindFertile = v) }; turnOn(v) }
            if (s.remindPeriod || s.remindFertile) Value(R.string.remind_at, clock(s.remindAt)) { time = Reminders.DAILY }
            Toggle(R.string.remind_pill, null, s.remindPill) { v -> remind { it.copy(remindPill = v) }; turnOn(v) }
            if (s.remindPill) Value(R.string.pill_at, clock(s.pillAt)) { time = Reminders.PILL }
            Toggle(R.string.discreet, R.string.discreet_about, s.discreet) { v -> Store.settings { it.copy(discreet = v) } }
            if (s.remindPeriod || s.remindFertile || s.remindPill) Hint(stringResource(R.string.reminders_late))
        }
        Group(R.string.look) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), Arrangement.SpaceEvenly) {
                Palettes.forEachIndexed { i, p ->
                    val name = stringResource(p.name)
                    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { Store.settings { it.copy(palette = i) } }
                        .semantics(mergeDescendants = true) { selected = i == s.palette }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(44.dp).border(if (i == s.palette) 3.dp else 0.dp, if (i == s.palette) Ink else Color.Transparent, CircleShape)
                            .padding(5.dp).background(p.bar, CircleShape))
                        Text(name, Modifier.padding(top = 4.dp), fontSize = 13.sp)
                    }
                }
            }
        }
        Group(R.string.privacy) {
            Toggle(R.string.lock, R.string.lock_about, s.lock) { v ->
                if (!v || actions.canLock()) Store.settings { it.copy(lock = v) }
                else android.widget.Toast.makeText(context, R.string.lock_none, android.widget.Toast.LENGTH_LONG).show()
            }
            Value(R.string.export, null, actions.export)
            Value(R.string.import_, null) { confirm = "import" }
            Value(R.string.delete_all, null) { confirm = "delete" }
            Hint(stringResource(R.string.privacy_about))
        }
        Text(stringResource(R.string.disclaimer), Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp),
            color = InkSoft, fontSize = 14.sp, lineHeight = 20.sp)
    }

    time?.let { which ->
        PickTime(if (which == Reminders.PILL) s.pillAt else s.remindAt, { time = null }) { v ->
            remind { if (which == Reminders.PILL) it.copy(pillAt = v) else it.copy(remindAt = v) }
        }
    }
    confirm?.let { what ->
        val delete = what == "delete"
        AlertDialog({ confirm = null }, {
            TextButton({
                confirm = null
                if (delete) { Store.update { Data(settings = Settings(palette = s.palette)) }; Reminders.schedule(context) } else actions.import()
            }) { Text(stringResource(if (delete) R.string.delete else R.string.choose_file)) }
        }, dismissButton = { TextButton({ confirm = null }) { Text(stringResource(R.string.cancel)) } },
            text = { Text(stringResource(if (delete) R.string.delete_question else R.string.import_question), fontSize = 16.sp) })
    }
}

@Composable
private fun clock(minutes: Int): String =
    LocalTime.of(minutes / 60, minutes % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale()))

@Composable
private fun Group(title: Int, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp),
) {
    Text(stringResource(title), Modifier.padding(bottom = 4.dp), color = LocalPalette.current.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    content()
}

@Composable
private fun Hint(text: String) = Text(text, Modifier.padding(top = 6.dp), color = InkSoft, fontSize = 13.sp, lineHeight = 18.sp)

@Composable
private fun Toggle(title: Int, about: Int?, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().clickable { onChange(!on) }.heightIn(min = 52.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(stringResource(title), fontSize = 16.sp)
        if (about != null) Text(stringResource(about), color = InkSoft, fontSize = 13.sp, lineHeight = 17.sp)
    }
    Switch(on, onChange)
}

@Composable
private fun Value(title: Int, value: String?, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(stringResource(title), Modifier.weight(1f), fontSize = 16.sp)
    if (value != null) Text(value, color = LocalPalette.current.accent, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    else Glyph(Glyphs.Forward, null, Modifier.size(16.dp), InkSoft)
}

@Composable
private fun Stepper(title: Int, value: Int, range: IntRange, onChange: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(stringResource(title), Modifier.weight(1f), fontSize = 16.sp)
    IconButton({ onChange(value - 1) }, enabled = value > range.first) { Glyph(Glyphs.Minus, stringResource(R.string.less), Modifier.size(20.dp)) }
    Text(pluralStringResource(R.plurals.days, value, value), Modifier.widthIn(min = 56.dp), textAlign = TextAlign.Center, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    IconButton({ onChange(value + 1) }, enabled = value < range.last) { Glyph(Glyphs.Plus, stringResource(R.string.more), Modifier.size(20.dp)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickTime(minutes: Int, onClose: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(minutes / 60, minutes % 60)
    AlertDialog(onClose, { TextButton({ onPick(state.hour * 60 + state.minute); onClose() }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } }, text = { TimePicker(state) })
}

/** First start: the three things the estimates need. */
@Composable
fun Welcome(actions: Actions) {
    val today = Store.today
    var start by remember { mutableStateOf<LocalDate?>(null) }
    var cycle by remember { mutableIntStateOf(28) }
    var period by remember { mutableIntStateOf(5) }
    var picking by remember { mutableStateOf(false) }
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxSize().floral(p).systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.padding(top = 24.dp).size(96.dp)) { drawCircle(Color.White); ovulationFlower(center, size.width * .85f) }
        Text(stringResource(R.string.app_name), Modifier.padding(top = 14.dp), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.welcome), Modifier.padding(top = 8.dp, bottom = 20.dp), fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(18.dp)) {
            Text(stringResource(R.string.last_period_question), fontSize = 16.sp)
            OutlinedButton({ picking = true }, Modifier.padding(vertical = 8.dp).fillMaxWidth().height(48.dp)) {
                Text(start?.format("d MMMM yyyy") ?: stringResource(R.string.pick_date), fontSize = 16.sp)
            }
            Stepper(R.string.cycle_length, cycle, CYCLE_RANGE) { cycle = it }
            Stepper(R.string.period_length, period, PERIOD_RANGE) { period = it }
            Hint(stringResource(R.string.change_later))
        }
        Spacer(Modifier.height(20.dp))
        Button({
            Store.update { d ->
                val set = d.copy(settings = d.settings.copy(ready = true, cycleLength = cycle, periodLength = period))
                start?.let(set::startPeriod) ?: set
            }
        }, Modifier.widthIn(max = 480.dp).fillMaxWidth().height(52.dp)) { Text(stringResource(if (start == null) R.string.skip else R.string.begin), fontSize = 17.sp) }
        TextButton(actions.import) { Text(stringResource(R.string.import_), color = Ink) }
        Text(stringResource(R.string.disclaimer), Modifier.padding(top = 8.dp), fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
    }
    if (picking) PickDate(today, { picking = false }) { start = it }
}
