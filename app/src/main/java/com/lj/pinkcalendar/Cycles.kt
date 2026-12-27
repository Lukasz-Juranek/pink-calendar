package com.lj.pinkcalendar

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Kind { NONE, PERIOD, PREDICTED, FERTILE, OVULATION, LOW }
enum class Chance { LOW, MEDIUM, HIGH }

/** What the calendar shows for a day. [cycleDay] is null before the first recorded period. */
data class DayInfo(val kind: Kind, val cycleDay: Int?, val chance: Chance)

/** A finished cycle. [bleeding] is its number of period days. */
data class CycleStat(val start: LocalDate, val length: Int, val bleeding: Int)

/**
 * All the arithmetic: turns recorded period starts into cycle days and estimates.
 * Ovulation is taken as 14 days before the next period, which is only an average.
 */
class Cycles(private val data: Data, val today: LocalDate) {
    private val periods = data.periods

    /** Finished cycles. Very short or long gaps are most likely unrecorded periods, so they don't count. */
    val finished: List<CycleStat> = periods.zipWithNext { a, b ->
        CycleStat(a.start, days(a.start, b.start), 0)
    }.filter { it.length in 15..60 }.map { it.copy(bleeding = days(it.start, periodEnd(periods.first { p -> p.start == it.start })) + 1) }

    val cycleLength: Int
        get() = if (data.settings.smart && finished.isNotEmpty())
            finished.takeLast(RECENT).map { it.length }.average().roundToInt() else data.settings.cycleLength

    val periodLength: Int
        get() = recordedLengths.let {
            if (data.settings.smart && it.isNotEmpty()) it.takeLast(RECENT).average().roundToInt() else data.settings.periodLength
        }

    private val recordedLengths get() = periods.mapNotNull { p -> p.end?.let { days(p.start, it) + 1 } }

    val last: Period? = periods.lastOrNull { it.start <= today }

    /** First day of the next period: the estimate, or today if that day has already passed. */
    val next: LocalDate? = last?.let { maxOf(it.start.plusDays(cycleLength.toLong()), today) }

    val daysLeft: Int? = next?.let { days(today, it) }

    val lateBy: Int = last?.let { (days(it.start, today) - cycleLength).coerceAtLeast(0) } ?: 0

    /** Nothing recorded for so long that estimates mean nothing. */
    val stale: Boolean = lateBy > 60

    /** The period going on now, not yet marked as finished. */
    val open: Period? = last?.takeIf { it.end == null && days(it.start, today) < periodLength + 3 }

    /** Last day of [p], recorded or assumed, never reaching the next period. */
    fun periodEnd(p: Period): LocalDate {
        val end = p.end ?: p.start.plusDays(periodLength - 1L)
        val following = periods.firstOrNull { it.start > p.start } ?: return end
        return minOf(end, following.start.minusDays(1))
    }

    fun periodAt(d: LocalDate): Period? = periods.lastOrNull { it.start <= d }?.takeIf { d <= periodEnd(it) }

    /** Estimated ovulation in the current cycle. */
    val ovulation: LocalDate? = last?.start?.plusDays(cycleLength - LUTEAL)

    fun info(d: LocalDate): DayInfo {
        val i = periods.indexOfLast { it.start <= d }
        if (i < 0) return DayInfo(Kind.NONE, null, Chance.LOW)
        val p = periods[i]
        val nextStart = periods.getOrNull(i + 1)?.start ?: maxOf(p.start.plusDays(cycleLength.toLong()), today)

        if (d < nextStart) {
            // The estimate for the current cycle stays put when the period is late.
            val ovulation = if (i < periods.lastIndex) nextStart.minusDays(LUTEAL) else p.start.plusDays(cycleLength - LUTEAL)
            val offset = days(ovulation, d)
            val kind = when {
                d <= periodEnd(p) -> if (d <= today) Kind.PERIOD else Kind.PREDICTED
                else -> kind(offset)
            }
            return DayInfo(kind, days(p.start, d) + 1, chance(offset))
        }
        // Estimated cycles, one after another.
        val day = days(nextStart, d) % cycleLength
        val offset = day - (cycleLength - LUTEAL.toInt())
        // Until a new period is recorded, today still counts as part of the old cycle.
        val number = if (d == today) days(p.start, d) + 1 else day + 1
        return DayInfo(if (day < periodLength) Kind.PREDICTED else kind(offset), number, chance(offset))
    }

    private fun kind(offset: Int) = when (offset) {
        0 -> Kind.OVULATION
        in -5..1 -> Kind.FERTILE
        else -> Kind.LOW
    }

    private fun chance(offset: Int) = when (offset) {
        in -3..0 -> Chance.HIGH
        in -7..3 -> Chance.MEDIUM // the estimate can easily be off by a few days
        else -> Chance.LOW
    }

    /** What was often noted around this cycle day (±2) in at least two earlier cycles. */
    fun likely(cycleDay: Int): List<Symptom> {
        val current = last?.start ?: return emptyList()
        return data.logs.entries.asSequence()
            .filter { it.key < current }
            .mapNotNull { (d, log) ->
                val start = periods.lastOrNull { it.start <= d }?.start ?: return@mapNotNull null
                if (abs(days(start, d) + 1 - cycleDay) <= 2) start to log.symptoms else null
            }
            .flatMap { (start, symptoms) -> symptoms.map { it to start } }
            .distinct().groupBy({ it.first }, { it.second })
            .filterValues { it.size >= 2 }.entries.sortedByDescending { it.value.size }.map { it.key }.take(3)
    }

    companion object {
        const val LUTEAL = 14L
        private const val RECENT = 6
        fun days(a: LocalDate, b: LocalDate) = ChronoUnit.DAYS.between(a, b).toInt()
    }
}
