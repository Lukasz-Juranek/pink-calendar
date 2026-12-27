package com.lj.pinkcalendar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.ViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

enum class Tab(val label: Int, val icon: ImageVector) {
    HOME(R.string.tab_home, Glyphs.Home), CALENDAR(R.string.tab_calendar, Glyphs.Calendar),
    OVERVIEW(R.string.tab_overview, Glyphs.Chart), ARTICLES(R.string.tab_articles, Glyphs.Article),
    SETTINGS(R.string.tab_settings, Glyphs.Settings)
}

sealed interface Panel {
    data object History : Panel
    data object Notices : Panel
    data object Search : Panel
    data object Legend : Panel
}

/** Where the user is. Survives rotation; holds nothing that needs saving. */
class Ui : ViewModel() {
    var tab by mutableStateOf(Tab.HOME)
    var day by mutableStateOf<LocalDate?>(null) // open day sheet
    var panel by mutableStateOf<Panel?>(null)
    var article by mutableStateOf<Int?>(null)
    var year by mutableStateOf<Int?>(null) // open year view
    var unlocked by mutableStateOf(false)
    var months: LazyListState? = null
}

@Composable
fun locale(): Locale = LocalConfiguration.current.locales[0]

/** Monday, unless the phone's region says otherwise. A language without a region would give Sunday. */
@Composable
fun firstWeekday(): DayOfWeek = locale().let { if (it.country.isEmpty()) DayOfWeek.MONDAY else WeekFields.of(it).firstDayOfWeek }

@Composable
fun LocalDate.format(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern, locale()))

@Composable
fun App(ui: Ui, actions: Actions) {
    val data = Store.data
    val cycles = remember(data, Store.today) { Cycles(data, Store.today) }
    CompositionLocalProvider(LocalContentColor provides Ink) {
        when {
            data.settings.lock && !ui.unlocked -> LockScreen(actions.unlock)
            !data.settings.ready -> Welcome(actions)
            else -> Main(ui, cycles, actions)
        }
    }
}

/** Things only the activity can do. */
class Actions(
    val unlock: () -> Unit = {}, val canLock: () -> Boolean = { true }, val export: () -> Unit = {},
    val import: () -> Unit = {}, val askNotifications: () -> Unit = {},
)

@Composable
private fun Main(ui: Ui, cycles: Cycles, actions: Actions) {
    BackHandler(ui.tab != Tab.HOME) { ui.tab = Tab.HOME }
    BackHandler(ui.year != null && ui.tab == Tab.CALENDAR) { ui.year = null }
    BackHandler(ui.article != null && ui.tab == Tab.ARTICLES) { ui.article = null }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        StatusBand()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (ui.tab) {
                Tab.HOME -> HomePage(ui, cycles)
                Tab.CALENDAR -> CalendarPage(ui, cycles)
                Tab.OVERVIEW -> OverviewPage(ui, cycles)
                Tab.ARTICLES -> ArticlesPage(ui)
                Tab.SETTINGS -> SettingsPage(cycles, actions)
            }
        }
        BottomBar(ui)
    }
    ui.day?.let { DaySheet(it, cycles, { d -> ui.day = d }) { ui.day = null } }
    Panels(ui, cycles)
}

@Composable
fun StatusBand() = Box(Modifier.fillMaxWidth().background(LocalPalette.current.bar).statusBarsPadding())

@Composable
private fun BottomBar(ui: Ui) = FixedText {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().shadow(8.dp).background(p.head).navigationBarsPadding().height(68.dp)) {
        Tab.entries.forEach { t ->
            val on = t == ui.tab
            val color = if (on) p.accent else Ink
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable(role = Role.Tab) {
                    // Tapping the open tab again goes back to its first screen.
                    if (on) { ui.article = null; ui.year = null }
                    ui.tab = t
                },
                Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                Glyph(t.icon, null, Modifier.size(26.dp), color)
                Spacer(Modifier.height(5.dp))
                Text(stringResource(t.label), color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

/** The light bar on top of each page. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, below: @Composable () -> Unit = {}, icons: @Composable RowScope.() -> Unit = {}) {
    // Above the page, so its shadow shows.
    Column(Modifier.zIndex(1f).fillMaxWidth().shadow(4.dp).background(LocalPalette.current.head)) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val back = stringResource(R.string.back)
            Row(
                Modifier.weight(1f).then(if (onBack != null) Modifier.clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = back, onClick = onBack) else Modifier.padding(start = 14.dp)).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) Glyph(Glyphs.Back, back, Modifier.padding(horizontal = 8.dp).size(28.dp))
                Text(title, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            icons()
        }
        below()
    }
}

@Composable
fun BarIcon(icon: ImageVector, label: Int, onClick: () -> Unit) =
    IconButton(onClick) { Glyph(icon, stringResource(label), Modifier.size(28.dp)) }

@Composable
fun BellIcon(ui: Ui, cycles: Cycles) {
    val unread = notices(cycles).count { it.key !in Store.data.seen }
    val label = stringResource(R.string.notices)
    Box(Modifier.semantics(mergeDescendants = true) { contentDescription = label }) {
        BarIcon(Glyphs.Bell, R.string.notices) { ui.panel = Panel.Notices }
        if (unread > 0) Box(
            Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 3.dp).size(17.dp).background(Color(0xFFB3261E), CircleShape),
            Alignment.Center,
        ) { Text("$unread", color = Color.White, fontSize = 10.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun LockScreen(unlock: () -> Unit) = Column(
    Modifier.fillMaxSize().floral(LocalPalette.current).systemBarsPadding().padding(32.dp),
    Arrangement.Center, Alignment.CenterHorizontally,
) {
    Glyph(Glyphs.Lock, null, Modifier.size(64.dp))
    Text(stringResource(R.string.locked), Modifier.padding(vertical = 20.dp), fontSize = 20.sp, textAlign = TextAlign.Center)
    Button(unlock) { Text(stringResource(R.string.unlock)) }
}
