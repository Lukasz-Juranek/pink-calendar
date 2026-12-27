package com.lj.pinkcalendar

import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Test

class DayTest : Screens() {
    private fun day(offset: Long = 0) = show { DayPage(today.plusDays(offset), Cycles(Store.data, today), {}, {}) }
    private fun tap(text: String) { rule.onNodeWithText(text, substring = true).performClick(); rule.waitForIdle() }

    @Test fun tilesOpenAndSave() {
        day()
        // The whole page fits on one screen, without scrolling.
        for (text in listOf("Temperatura", "Początek okresu", "Objawy", "Krwawienie", "Nastrój", "Współżycie", "Waga", "Notatka")) rule.onNodeWithText(text).assertIsDisplayed()
        tap("Objawy"); tap("Skurcze"); tap("Wzdęcia"); tap("Gotowe")
        assertEquals(setOf(Symptom.CRAMPS, Symptom.BLOATING), Store.data.log(today).symptoms)
        rule.onNodeWithText("Skurcze +1").assertIsDisplayed()
        tap("Krwawienie"); tap("Obfite") // closes by itself
        rule.onNodeWithText("Lekkie").assertDoesNotExist()
        assertEquals(Flow.HEAVY, Store.data.log(today).flow)
        tap("Nastrój"); tap("Radość"); tap("Gotowe")
        assertEquals(setOf(Mood.HAPPY), Store.data.log(today).moods)
        save("11-day-filled")
    }

    @Test fun periodTiles() {
        day()
        tap("Początek okresu")
        assertEquals(Period(today), Store.data.periods.last())
        tap("Koniec okresu")
        assertEquals(Period(today, today), Store.data.periods.last())
        tap("Początek okresu")
        assertTrue(Store.data.periods.none { it.start == today })
    }

    @Test fun clearingADayAsksFirst() {
        day()
        rule.onNodeWithContentDescription("Usuń").performClick()
        assertFalse(Store.data.log(today).isEmpty)
        rule.onNodeWithText("Usuń").performClick()
        assertTrue(Store.data.log(today).isEmpty)
    }

    @Test fun temperatureStepsFromTheLastValue() {
        Store.update { it.withLog(today, DayLog()) }
        val last = Store.data.log(today.minusDays(1)).temperature!!
        val now = { Store.data.log(today).temperature }
        day()
        save("10-day")
        rule.onNodeWithText("+0,1").performClick() // one tap from nothing
        assertEquals(last + .1, now()!!, 1e-9)
        rule.onNodeWithText("+0,5").performClick()
        rule.onNodeWithText("−1").performClick()
        assertEquals(last - .4, now()!!, 1e-9)
        rule.onNodeWithText((last - .4).show(2)).assertIsDisplayed()
        rule.onNodeWithContentDescription("Wyczyść").performClick()
        assertNull(now())
        rule.onNodeWithText("Zapisz ${last.show(2)}").performClick()
        assertEquals(last, now()!!, 1e-9)
        rule.onNodeWithText("Temperatura").performTextReplacement("36,6")
        assertEquals(36.6, now()!!, 0.0)
    }

    @Test fun weight() {
        sheet { TileEditor(Tile.WEIGHT, today) {} }
        rule.onNode(hasSetTextAction()).performTextInput("61,5")
        rule.onNodeWithText("+0,5").performClick()
        assertEquals(62.0, Store.data.log(today).weight!!, 1e-9)
        save("17-weight")
    }

    @Test fun futureDayIsReadOnly() {
        day(1)
        rule.onNodeWithText("Objawy").assertDoesNotExist()
        save("12-future")
    }
}
