package com.lj.pinkcalendar

import android.Manifest
import android.app.KeyguardManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val ui: Ui by viewModels()

    // Registered here, not in the settings page: the page is gone while the app is locked.
    private val unlock = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) ui.unlocked = true
    }
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toast(R.string.notifications_denied)
    }
    private val export = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Store.data.toJson().encodeToByteArray()) }
            toast(R.string.exported)
        } catch (_: Exception) { toast(R.string.export_failed) }
    }
    private val import = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            val text = contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            val new = Data.fromJson(text)
            // The lock stays as it is on this phone.
            Store.update { new.copy(settings = new.settings.copy(ready = true, lock = it.settings.lock)) }
            Reminders.schedule(this)
            toast(R.string.imported)
        } catch (_: Exception) { toast(R.string.import_failed) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge(
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val actions = Actions(::askUnlock, { keyguard().isDeviceSecure.also { if (it) ui.unlocked = true } }, { export.launch("pink-calendar-${LocalDate.now()}.json") },
            { import.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }, ::askNotifications)
        setContent {
            val s = Store.data.settings
            // Locked also means hidden in the list of recent apps.
            LaunchedEffect(s.lock) {
                if (s.lock) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            CalendarTheme(s.palette) { App(ui, actions) }
        }
        if (savedInstanceState == null && Store.data.settings.lock) askUnlock()
    }

    override fun onResume() {
        super.onResume()
        Store.today = LocalDate.now()
        Reminders.schedule(this)
    }

    override fun onStop() {
        super.onStop()
        Store.flush()
        if (!isChangingConfigurations) ui.unlocked = false
    }

    private fun keyguard() = getSystemService(KeyguardManager::class.java)

    @Suppress("DEPRECATION") // Its replacement needs another library; this one covers fingerprint, face and PIN too.
    private fun askUnlock() {
        val intent = keyguard().createConfirmDeviceCredentialIntent(getString(R.string.app_name), getString(R.string.locked))
        // No screen lock on the phone any more: there is nothing to ask for.
        if (intent == null) ui.unlocked = true else unlock.launch(intent)
    }

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun toast(text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
}
