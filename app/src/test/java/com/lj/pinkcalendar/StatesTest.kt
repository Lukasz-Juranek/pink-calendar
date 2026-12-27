package com.lj.pinkcalendar

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

class StatesTest : Screens() {
    private val context get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun welcome() {
        Store.update { Data() }
        show { App(ui, Actions()) }
        save("20-welcome")
        rule.onNodeWithText("Pomiń na razie").performScrollTo().performClick()
        assertTrue(Store.data.settings.ready)
        save("21-home-empty")
        for (tab in listOf("Kalendarz", "Przegląd")) rule.onNodeWithText(tab).performClick()
        save("22-overview-empty")
    }

    @Test fun late() {
        Store.today = LocalDate.parse("2027-01-02")
        show { App(ui, Actions()) }
        rule.onNodeWithText("Okres spóźnia się", substring = true).assertIsDisplayed()
        rule.onNodeWithText("35").assertIsDisplayed()
        rule.onNodeWithText("+ Temperatura").assertIsDisplayed()
        save("23-late")
    }

    @Test fun lockHidesEverything() {
        Store.settings { it.copy(lock = true) }
        show { App(ui, Actions(unlock = { ui.unlocked = true })) }
        rule.onNodeWithText("Start").assertDoesNotExist()
        save("24-lock")
        rule.onNodeWithText("Odblokuj").performClick()
        rule.onNodeWithText("Start").assertExists()
    }

    @Test @Config(qualifiers = "en-rUS-w320dp-h640dp-hdpi", fontScale = 1.3f)
    fun smallEnglishPhone() {
        Store.settings { it.copy(palette = 1) }
        show { App(ui, Actions()) }
        save("25-small-home")
        ui.day = today; save("29-small-day"); ui.day = null
        rule.onNodeWithText("Calendar").performClick(); save("26-small-calendar")
        rule.onNodeWithText("Overview").performClick(); save("27-small-overview")
        rule.onNodeWithText("Settings").performClick(); save("28-small-settings")
    }

    @Test fun savesToDiskAndReminds() {
        val file = File(context.filesDir, "calendar.json")
        Store.init(context)
        Store.update { sample() } // the same as before, so nothing to write yet
        Store.settings { it.copy(remindPeriod = true, discreet = false) }
        Store.flush()
        assertEquals(Store.data, Data.fromJson(file.readText()))

        Store.update { d -> d.startPeriod(LocalDate.now().minusDays(d.settings.cycleLength + 1L)).let { it.copy(periods = it.periods.takeLast(1)) } }
        ReminderReceiver().onReceive(context, Intent(Reminders.DAILY))
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        ReminderReceiver().onReceive(context, Intent(Reminders.DAILY))
        val posted = shadowOf(context.getSystemService(android.app.NotificationManager::class.java)).allNotifications
        assertEquals(1, posted.size)
        assertEquals("Okres spóźnia się 1 dzień", posted[0].extras.getString("android.text"))
        assertEquals(1, shadowOf(context.getSystemService(android.app.AlarmManager::class.java)).scheduledAlarms.size)
    }
}
