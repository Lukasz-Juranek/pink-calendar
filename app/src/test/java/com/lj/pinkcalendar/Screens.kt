package com.lj.pinkcalendar

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/** Shared by the screen tests: sample data like in the reference pictures, and saving what is on screen. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
abstract class Screens {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    protected val today: LocalDate = LocalDate.parse("2026-12-27")
    protected val ui = Ui()

    @Before fun reset() {
        Store.today = today
        Store.update { sample() }
    }

    protected fun sample(): Data {
        var data = Data(settings = Settings(ready = true))
        for ((start, days) in listOf("2026-07-07" to 6, "2026-08-04" to 7, "2026-09-03" to 6, "2026-10-01" to 8, "2026-10-31" to 7, "2026-11-29" to 10))
            data = LocalDate.parse(start).let { data.startPeriod(it).endPeriod(it.plusDays(days - 1L)) }
        fun log(day: String, l: DayLog) { data = data.withLog(LocalDate.parse(day), l) }
        for (day in listOf("2026-12-11", "2026-12-12", "2026-12-14")) log(day, DayLog(love = Love.UNPROTECTED))
        log("2026-12-08", DayLog(flow = Flow.LIGHT))
        log("2026-11-30", DayLog(flow = Flow.HEAVY, symptoms = setOf(Symptom.CRAMPS, Symptom.BACKACHE)))
        log("2026-10-29", DayLog(symptoms = setOf(Symptom.CRAMPS, Symptom.ACNE)))
        log("2026-11-27", DayLog(symptoms = setOf(Symptom.CRAMPS), note = "kino z Anią"))
        for (i in 0..24L) if (i % 7 != 4L && i != 16L) today.minusDays(24 - i).let { d ->
            data = data.withLog(d, data.log(d).copy(temperature = (if (i < 13) 36.4 else 36.75) + listOf(0.0, .08, -.05, .03)[(i % 4).toInt()]))
        }
        return data
    }

    protected fun show(content: @Composable () -> Unit) {
        rule.setContent { CalendarTheme(Store.data.settings.palette) { content() } }
        rule.waitForIdle()
    }

    /** Sheet contents are drawn on their own, because a sheet is a separate window. */
    protected fun sheet(content: @Composable () -> Unit) = show {
        Column(Modifier.fillMaxSize().background(Color.White).padding(16.dp)) { content() }
    }

    protected fun save(name: String) {
        rule.waitForIdle()
        rule.runOnUiThread {
            val v = rule.activity.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b))
            File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
