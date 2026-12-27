package com.lj.pinkcalendar

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors

/** The app's only data, kept in one JSON file in private storage. */
object Store {
    var data by mutableStateOf(Data())
        private set
    var today: LocalDate by mutableStateOf(LocalDate.now())

    private var file: AtomicFile? = null
    private val writer = Executors.newSingleThreadExecutor()
    @Volatile private var pending: Data? = null

    @Synchronized
    fun init(c: Context) {
        if (file != null) return
        val f = File(c.filesDir, "calendar.json")
        val atomic = AtomicFile(f)
        try {
            data = Data.fromJson(atomic.readFully().decodeToString())
        } catch (_: java.io.FileNotFoundException) {
            // First start.
        } catch (_: Exception) {
            // Unreadable: keep it aside instead of overwriting it.
            f.copyTo(File(c.filesDir, "calendar-unreadable-${System.currentTimeMillis()}.json"), overwrite = true)
        }
        file = atomic
    }

    fun update(change: (Data) -> Data) {
        val new = change(data)
        if (new == data) return
        data = new
        pending = new
        writer.execute(::write)
    }

    fun settings(change: (Settings) -> Settings) = update { it.copy(settings = change(it.settings)) }

    /** Called when the app leaves the screen, so nothing is lost if the process is killed. */
    fun flush() = write()

    @Synchronized
    private fun write() {
        val d = pending ?: return
        pending = null
        val f = file ?: return
        val out = try { f.startWrite() } catch (_: java.io.IOException) { pending = pending ?: d; return }
        try {
            out.write(d.toJson().encodeToByteArray())
            f.finishWrite(out)
        } catch (_: java.io.IOException) {
            f.failWrite(out)
            pending = pending ?: d
        }
    }
}
