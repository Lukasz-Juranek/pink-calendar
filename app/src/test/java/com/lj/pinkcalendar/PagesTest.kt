package com.lj.pinkcalendar

import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Test

class PagesTest : Screens() {
    @Test fun tabs() {
        show { App(ui, Actions()) }
        rule.onNodeWithText("29").assertIsDisplayed()
        save("1-home")
        rule.onNodeWithText("36,75 °C", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("Edytuj ten dzień", useUnmergedTree = true).assertIsDisplayed() // the last thing on the page
        rule.onNodeWithText("Kalendarz").performClick(); save("2-calendar")
        rule.onNodeWithContentDescription("25 grudnia, 36,7 °C").assertExists() // measured
        rule.onNodeWithContentDescription("21 grudnia").assertExists() // not measured
        val list = rule.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(0)
        rule.onNodeWithText("LISTOPAD  2026").assertIsDisplayed(); save("3-calendar-last")
        rule.onNodeWithText("Dziś").performClick()
        rule.onNodeWithContentDescription("27 grudnia, 36,75 °C").assertIsDisplayed()
        list.performScrollToIndex(2)
        rule.onNodeWithText("STYCZEŃ  2027").assertIsDisplayed()
        rule.onNodeWithText("LUTY  2027").assertDoesNotExist()
        rule.onNodeWithText("Przegląd").performClick(); save("4-overview")
        rule.onNodeWithText("Artykuły").assertDoesNotExist()
        rule.onNodeWithText("Ustawienia").performClick(); save("7-settings")
        rule.onNodeWithText("Usuń wszystkie dane").performScrollTo(); save("8-settings-end")
    }

    @Test fun pencilOpensTheDay() {
        show { App(ui, Actions()) }
        rule.onNodeWithContentDescription("Edytuj ten dzień", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Krwawienie").assertExists()
        assertEquals(today, ui.day)
        rule.onNodeWithContentDescription("25 grudnia").performClick()
        assertEquals(today.minusDays(2), ui.day)
        rule.onNodeWithContentDescription("Poprzedni").performClick()
        assertEquals(today.minusDays(9), ui.day)
        rule.onNodeWithText("Dziś").performClick()
        assertEquals(today, ui.day)
        rule.onNodeWithContentDescription("Wstecz").performClick()
        rule.onNodeWithText("Kalendarz").assertIsDisplayed()
    }

    @Test fun startButtonRecordsAPeriod() {
        show { App(ui, Actions()) }
        rule.onNodeWithText("Początek okresu").performClick()
        assertEquals(Period(today), Store.data.periods.last())
        rule.onNodeWithText("1").assertIsDisplayed()
        save("9-home-period")
    }
}
