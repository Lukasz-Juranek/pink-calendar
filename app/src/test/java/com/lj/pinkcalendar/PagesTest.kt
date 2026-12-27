package com.lj.pinkcalendar

import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Test

class PagesTest : Screens() {
    @Test fun tabs() {
        show { App(ui, Actions()) }
        rule.onNodeWithText("29").assertIsDisplayed()
        save("1-home")
        rule.onNodeWithText("Kalendarz").performClick(); save("2-calendar")
        rule.onNodeWithText("2026").performClick(); save("3-year")
        rule.onNodeWithText("Grudzień").performScrollTo().performClick()
        rule.onNodeWithText("GRUDZIEŃ  2026").assertExists()
        rule.onNodeWithText("Przegląd").performClick(); save("4-overview")
        rule.onNodeWithText("Artykuły").performClick(); save("5-articles")
        rule.onNodeWithText("Cztery fazy cyklu").performClick(); save("6-article")
        rule.onNodeWithText("Ustawienia").performClick(); save("7-settings")
        rule.onNodeWithText("Usuń wszystkie dane").performScrollTo(); save("8-settings-end")
    }

    @Test fun pencilOpensTheDay() {
        show { App(ui, Actions()) }
        rule.onNodeWithContentDescription("Edytuj ten dzień", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Krwawienie").assertExists()
        assertEquals(today, ui.day)
    }

    @Test fun startButtonRecordsAPeriod() {
        show { App(ui, Actions()) }
        rule.onNodeWithText("Początek okresu").performClick()
        assertEquals(Period(today), Store.data.periods.last())
        rule.onNodeWithText("1").assertIsDisplayed()
        save("9-home-period")
    }
}
