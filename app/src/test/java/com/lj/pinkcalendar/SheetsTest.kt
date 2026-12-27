package com.lj.pinkcalendar

import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config

class SheetsTest : Screens() {
    @Test fun dayEditorSavesTaps() {
        sheet { DayEditor(today, Cycles(Store.data, today), {}, {}) }
        save("10-day")
        // The everyday things are on the first screen, without scrolling.
        for (text in listOf("Temperatura", "Początek okresu", "Obfite", "Bez zabezpieczenia", "Objawy")) rule.onNodeWithText(text).assertIsDisplayed()
        rule.onNodeWithText("Skurcze", substring = true).performScrollTo().performClick()
        rule.onNodeWithContentDescription("Radość").performScrollTo().performClick()
        val log = Store.data.log(today)
        assertEquals(setOf(Symptom.CRAMPS), log.symptoms)
        assertEquals(setOf(Mood.HAPPY), log.moods)
        rule.onNodeWithText("Waga").performScrollTo().performTextInput("61,5")
        assertEquals(61.5, Store.data.log(today).weight!!, 0.0)
        rule.onNodeWithText("Skurcze", substring = true).performScrollTo().performClick()
        assertTrue(Store.data.log(today).symptoms.isEmpty())
        save("11-day-end")
    }

    @Test fun temperatureStepsFromTheLastValue() {
        Store.update { it.withLog(today, DayLog()) }
        val last = Store.data.log(today.minusDays(1)).temperature!!
        sheet { DayEditor(today, Cycles(Store.data, today), {}, {}) }
        rule.onNodeWithContentDescription("Więcej").performClick()
        assertEquals(last, Store.data.log(today).temperature!!, 1e-9)
        rule.onNodeWithContentDescription("Więcej").performClick()
        assertEquals(last + .05, Store.data.log(today).temperature!!, 1e-9)
        rule.onNodeWithText((last + .05).show(2)).assertIsDisplayed()
        rule.onNodeWithText("Temperatura").performTextReplacement("36,6")
        assertEquals(36.6, Store.data.log(today).temperature!!, 0.0)
    }

    @Test fun futureDayIsReadOnly() {
        sheet { DayEditor(today.plusDays(1), Cycles(Store.data, today), {}, {}) }
        rule.onNodeWithText("Objawy").assertDoesNotExist()
        save("12-future")
    }

    @Test fun history() { sheet { History(Cycles(Store.data, today)) {} }; save("13-history") }
    @Test fun legend() { sheet { Legend() }; save("14-legend") }

    @Test fun search() {
        sheet { Search {} }
        rule.onNode(hasSetTextAction()).performTextInput("anią")
        rule.onNodeWithText("27 listopada 2026").assertExists()
        save("15-search")
    }

    @Test fun noticesAreMarkedRead() {
        assertEquals(1, notices(Cycles(Store.data, today)).size)
        sheet { NoticeList(Cycles(Store.data, today)) }
        assertEquals(notices(Cycles(Store.data, today)).map { it.key }, Store.data.seen)
        save("16-notices")
    }
}
