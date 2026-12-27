package com.lj.pinkcalendar

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class) // for org.json
class CyclesTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val base = Data(settings = Settings(ready = true, cycleLength = 29, periodLength = 10, smart = false))

    /** The cycle from the reference screenshots: 29 days from 29 November, period 10 days. */
    @Test fun screenshotCycle() {
        val c = Cycles(base.startPeriod(d("2026-11-29")), d("2026-12-27"))
        assertEquals(DayInfo(Kind.LOW, 29, Chance.LOW), c.info(d("2026-12-27")))
        assertEquals(Kind.PERIOD, c.info(d("2026-12-08")).kind)
        assertEquals(DayInfo(Kind.FERTILE, 11, Chance.MEDIUM), c.info(d("2026-12-09"))) // five days before ovulation
        assertEquals(DayInfo(Kind.OVULATION, 16, Chance.HIGH), c.info(d("2026-12-14")))
        assertEquals(DayInfo(Kind.PREDICTED, 1, Chance.LOW), c.info(d("2026-12-28")))
        assertEquals(DayInfo(Kind.PREDICTED, 1, Chance.LOW), c.info(d("2027-01-26")))
        assertEquals(1, c.daysLeft)
        assertEquals(0, c.lateBy)
        assertNull(c.info(d("2026-11-28")).cycleDay)
        assertEquals(33, ringDays(c).size)
    }

    @Test fun latePeriodMovesTheEstimateButNotOvulation() {
        val c = Cycles(base.startPeriod(d("2026-11-29")), d("2026-12-31"))
        assertEquals(3, c.lateBy)
        assertEquals(d("2026-12-31"), c.next)
        assertEquals(DayInfo(Kind.LOW, 30, Chance.LOW), c.info(d("2026-12-28")))
        assertEquals(DayInfo(Kind.PREDICTED, 33, Chance.LOW), c.info(d("2026-12-31")))
        assertEquals(Kind.OVULATION, c.info(d("2026-12-14")).kind)
        assertEquals(listOf(NoticeKind.LATE), notices(c).map { it.kind })
    }

    @Test fun learnsFromHistory() {
        val smart = base.copy(settings = base.settings.copy(smart = true))
            .startPeriod(d("2026-10-01")).endPeriod(d("2026-10-04"))
            .startPeriod(d("2026-10-31")).endPeriod(d("2026-11-05"))
            .startPeriod(d("2026-12-01"))
        val c = Cycles(smart, d("2026-12-03"))
        assertEquals(31, c.cycleLength) // 30 and 31
        assertEquals(5, c.periodLength) // 4 and 6
        assertEquals(listOf(4, 6), c.finished.map { it.bleeding })
        assertEquals(d("2027-01-01"), c.next)
        assertNotNull(c.open)
        assertEquals(Kind.PREDICTED, c.info(d("2026-12-05")).kind) // not over yet, but still ahead
        assertEquals(Kind.LOW, c.info(d("2026-12-06")).kind)
    }

    @Test fun startingAndEnding() {
        var data = base.startPeriod(d("2026-12-10"))
        data = data.startPeriod(d("2026-12-08")) // same period, noticed late
        assertEquals(listOf(Period(d("2026-12-08"))), data.periods)
        data = data.endPeriod(d("2026-12-12"))
        assertEquals(d("2026-12-12"), data.periods.single().end)
        assertEquals(data, data.endPeriod(d("2026-12-30"))) // too far away
        assertEquals(data, data.endPeriod(d("2026-12-01"))) // before it
        assertTrue(data.removePeriod(data.periods.single()).periods.isEmpty())
    }

    @Test fun periodsNeverOverlap() {
        val data = base.startPeriod(d("2026-12-01")).startPeriod(d("2026-12-06"))
        val c = Cycles(data, d("2026-12-20"))
        assertEquals(d("2026-12-05"), c.periodEnd(c.periodAt(d("2026-12-03"))!!))
        assertTrue(c.finished.isEmpty()) // five days is not a cycle
    }

    @Test fun findsRepeatingSymptoms() {
        var data = base.startPeriod(d("2026-10-01")).startPeriod(d("2026-10-29")).startPeriod(d("2026-11-26"))
        data = data.withLog(d("2026-10-25"), DayLog(symptoms = setOf(Symptom.ACNE, Symptom.NAUSEA)))
            .withLog(d("2026-10-26"), DayLog(symptoms = setOf(Symptom.ACNE)))
            .withLog(d("2026-11-21"), DayLog(symptoms = setOf(Symptom.ACNE)))
        val c = Cycles(data, d("2026-12-20"))
        assertEquals(listOf(Symptom.ACNE), c.likely(25))
        assertTrue(c.likely(10).isEmpty())
    }

    @Test fun jsonRoundTrip() {
        val data = base.startPeriod(d("2026-11-29")).endPeriod(d("2026-12-05")).startPeriod(d("2026-12-26"))
            .withLog(d("2026-12-01"), DayLog(Flow.HEAVY, Love.PROTECTED, setOf(Mood.CALM), setOf(Symptom.CRAMPS), 36.65, 61.5, "żółć \"x\"\n"))
            .copy(seen = listOf("a"), settings = Settings(ready = true, palette = 2, lock = true, pillAt = 61))
        assertEquals(data, Data.fromJson(data.toJson()))
        assertThrows(Exception::class.java) { Data.fromJson("{\"hello\":1}") }
    }

    @Test fun nothingRecorded() {
        val c = Cycles(base, d("2026-12-27"))
        assertNull(c.daysLeft)
        assertEquals(DayInfo(Kind.NONE, null, Chance.LOW), c.info(d("2026-12-27")))
        assertTrue(notices(c).isEmpty())
        assertTrue(ringDays(c).isEmpty())
    }

    @Test fun nextAlarm() {
        val now = LocalDateTime.parse("2026-12-31T09:00:00")
        assertEquals(LocalDateTime.parse("2026-12-31T09:01"), Reminders.nextAt(now, 541))
        assertEquals(LocalDateTime.parse("2027-01-01T09:00"), Reminders.nextAt(now, 540))
    }
}
