package com.lj.pinkcalendar

import androidx.annotation.StringRes
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class Flow(@StringRes val label: Int) {
    LIGHT(R.string.flow_light), MEDIUM(R.string.flow_medium), HEAVY(R.string.flow_heavy)
}

enum class Love(@StringRes val label: Int) {
    PROTECTED(R.string.love_protected), UNPROTECTED(R.string.love_unprotected)
}

enum class Mood(val emoji: String, @StringRes val label: Int) {
    HAPPY("😊", R.string.mood_happy), CALM("😌", R.string.mood_calm), ENERGETIC("🤩", R.string.mood_energetic),
    SAD("😢", R.string.mood_sad), IRRITABLE("😠", R.string.mood_irritable), ANXIOUS("😟", R.string.mood_anxious),
    TIRED("😴", R.string.mood_tired)
}

enum class Symptom(val emoji: String, @StringRes val label: Int) {
    CRAMPS("⚡", R.string.sym_cramps), HEADACHE("🤕", R.string.sym_headache), BACKACHE("🦴", R.string.sym_backache),
    TENDER_BREASTS("🌸", R.string.sym_breasts), BLOATING("🎈", R.string.sym_bloating), ACNE("🔴", R.string.sym_acne),
    NAUSEA("🤢", R.string.sym_nausea), CRAVINGS("🍫", R.string.sym_cravings), INSOMNIA("🌙", R.string.sym_insomnia),
    DIZZINESS("💫", R.string.sym_dizziness), DISCHARGE("💧", R.string.sym_discharge)
}

/** Everything written down for one day, apart from the period itself. */
data class DayLog(
    val flow: Flow? = null,
    val love: Love? = null,
    val moods: Set<Mood> = emptySet(),
    val symptoms: Set<Symptom> = emptySet(),
    val temperature: Double? = null,
    val weight: Double? = null,
    val note: String = "",
) {
    val isEmpty get() = this == DayLog()
}

/** [end] is null until the user marks the last day; until then the usual length is assumed. */
data class Period(val start: LocalDate, val end: LocalDate? = null)

data class Settings(
    val ready: Boolean = false,
    val cycleLength: Int = 28,
    val periodLength: Int = 5,
    val smart: Boolean = true,
    val palette: Int = 0,
    val lock: Boolean = false,
    val discreet: Boolean = true,
    val remindPeriod: Boolean = false,
    val remindFertile: Boolean = false,
    val remindAt: Int = 9 * 60,
    val remindPill: Boolean = false,
    val pillAt: Int = 20 * 60,
)

data class Data(
    val periods: List<Period> = emptyList(), // sorted by start
    val logs: Map<LocalDate, DayLog> = emptyMap(),
    val settings: Settings = Settings(),
    val seen: List<String> = emptyList(), // notices already read under the bell
) {
    fun log(d: LocalDate) = logs[d] ?: DayLog()

    fun withLog(d: LocalDate, log: DayLog) = copy(logs = if (log.isEmpty) logs - d else logs + (d to log))

    /** Marks [d] as a first day. A period that starts a few days later is the same one, so it is moved back. */
    fun startPeriod(d: LocalDate): Data {
        if (periods.any { it.start == d }) return this
        val same = periods.firstOrNull { it.start > d && ChronoUnit.DAYS.between(d, it.start) <= SAME_PERIOD_DAYS }
        val moved = if (same != null) periods - same + same.copy(start = d) else periods + Period(d)
        return copy(periods = moved.sortedBy { it.start })
    }

    /** Marks [d] as the last day of the period it follows, if there is one close enough. */
    fun endPeriod(d: LocalDate): Data {
        val p = endable(d) ?: return this
        return copy(periods = periods.map { if (it == p) it.copy(end = d) else it })
    }

    /** The period that could have ended on [d]. */
    fun endable(d: LocalDate): Period? = periods.lastOrNull { it.start <= d }
        ?.takeIf { ChronoUnit.DAYS.between(it.start, d) < MAX_PERIOD_DAYS }

    fun removePeriod(p: Period) = copy(periods = periods.filter { it.start != p.start })

    fun toJson(): String = JSONObject().apply {
        put("version", 1)
        put("periods", JSONArray().also { a ->
            periods.forEach { p ->
                a.put(JSONObject().put("start", p.start.toString()).apply { p.end?.let { put("end", it.toString()) } })
            }
        })
        put("days", JSONObject().also { o -> logs.toSortedMap().forEach { (d, l) -> o.put(d.toString(), l.json()) } })
        put("settings", settings.json())
        put("seen", JSONArray(seen))
    }.toString()

    companion object {
        const val SAME_PERIOD_DAYS = 10
        const val MAX_PERIOD_DAYS = 15

        /** Throws if [text] is not one of our files. Unknown names from newer versions are skipped. */
        fun fromJson(text: String): Data {
            val o = JSONObject(text)
            val periods = o.getJSONArray("periods").objects().map { p ->
                val start = LocalDate.parse(p.getString("start"))
                Period(start, p.optString("end").takeIf { it.isNotEmpty() }?.let(LocalDate::parse)?.takeIf { it >= start })
            }.distinctBy { it.start }.sortedBy { it.start }
            val days = o.getJSONObject("days")
            val logs = days.keys().asSequence().associate { LocalDate.parse(it) to dayLog(days.getJSONObject(it)) }
            return Data(periods, logs.filterValues { !it.isEmpty }, settings(o.optJSONObject("settings") ?: JSONObject()),
                o.optJSONArray("seen")?.strings() ?: emptyList())
        }
    }
}

private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
private fun JSONArray.strings() = (0 until length()).map { getString(it) }
private fun JSONObject.number(key: String) = optDouble(key).takeIf { !it.isNaN() }

private fun DayLog.json() = JSONObject().apply {
    flow?.let { put("flow", it.name) }
    love?.let { put("love", it.name) }
    if (moods.isNotEmpty()) put("moods", JSONArray(moods.map { it.name }))
    if (symptoms.isNotEmpty()) put("symptoms", JSONArray(symptoms.map { it.name }))
    temperature?.let { put("temperature", it) }
    weight?.let { put("weight", it) }
    if (note.isNotBlank()) put("note", note)
}

private fun dayLog(o: JSONObject): DayLog {
    val moods = o.optJSONArray("moods")?.strings().orEmpty()
    val symptoms = o.optJSONArray("symptoms")?.strings().orEmpty()
    return DayLog(
        flow = Flow.entries.find { it.name == o.optString("flow") },
        love = Love.entries.find { it.name == o.optString("love") },
        moods = Mood.entries.filter { it.name in moods }.toSet(),
        symptoms = Symptom.entries.filter { it.name in symptoms }.toSet(),
        temperature = o.number("temperature"),
        weight = o.number("weight"),
        note = o.optString("note"),
    )
}

private fun Settings.json() = JSONObject()
    .put("ready", ready).put("cycleLength", cycleLength).put("periodLength", periodLength).put("smart", smart)
    .put("palette", palette).put("lock", lock).put("discreet", discreet).put("remindPeriod", remindPeriod)
    .put("remindFertile", remindFertile).put("remindAt", remindAt).put("remindPill", remindPill).put("pillAt", pillAt)

private fun settings(o: JSONObject) = Settings().run {
    Settings(
        ready = o.optBoolean("ready", ready),
        cycleLength = o.optInt("cycleLength", cycleLength).coerceIn(CYCLE_RANGE),
        periodLength = o.optInt("periodLength", periodLength).coerceIn(PERIOD_RANGE),
        smart = o.optBoolean("smart", smart),
        palette = o.optInt("palette", palette),
        lock = o.optBoolean("lock", lock),
        discreet = o.optBoolean("discreet", discreet),
        remindPeriod = o.optBoolean("remindPeriod", remindPeriod),
        remindFertile = o.optBoolean("remindFertile", remindFertile),
        remindAt = o.optInt("remindAt", remindAt).coerceIn(0, 1439),
        remindPill = o.optBoolean("remindPill", remindPill),
        pillAt = o.optInt("pillAt", pillAt).coerceIn(0, 1439),
    )
}

val CYCLE_RANGE = 18..60
val PERIOD_RANGE = 1..14
