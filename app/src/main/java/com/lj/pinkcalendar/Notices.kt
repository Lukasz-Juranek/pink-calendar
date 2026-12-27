package com.lj.pinkcalendar

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class NoticeKind { PERIOD_SOON, PERIOD_TODAY, LATE, FERTILE, OVULATION }

/** Something worth knowing today. Shown under the bell and, if turned on, as a notification. */
data class Notice(val kind: NoticeKind, val date: LocalDate, val days: Int) {
    val key get() = "$kind $date"

    fun text(r: Resources): String = when (kind) {
        NoticeKind.PERIOD_SOON -> r.getQuantityString(R.plurals.notice_soon, days, days)
        NoticeKind.PERIOD_TODAY -> r.getString(R.string.notice_today)
        NoticeKind.LATE -> r.getQuantityString(R.plurals.notice_late, days, days)
        NoticeKind.FERTILE -> r.getString(R.string.notice_fertile)
        NoticeKind.OVULATION -> r.getString(R.string.notice_ovulation)
    }

    /** Late periods are worth a few notifications, not one every day. */
    val notify get() = kind != NoticeKind.LATE || days in setOf(1, 3, 7, 14)
    val fertility get() = kind == NoticeKind.FERTILE || kind == NoticeKind.OVULATION
}

fun notices(c: Cycles): List<Notice> = buildList {
    val left = c.daysLeft ?: return@buildList
    if (c.stale) return@buildList
    when {
        c.lateBy > 0 -> add(Notice(NoticeKind.LATE, c.today, c.lateBy))
        left == 0 -> add(Notice(NoticeKind.PERIOD_TODAY, c.today, 0))
        left <= 3 -> add(Notice(NoticeKind.PERIOD_SOON, c.today, left))
    }
    when (Cycles.days(c.today, c.ovulation ?: return@buildList)) {
        0 -> add(Notice(NoticeKind.OVULATION, c.today, 0))
        in 1..5 -> add(Notice(NoticeKind.FERTILE, c.today, 0))
    }
}

/** Two repeating alarms at most: the daily check and the pill. Each one sets the next when it fires. */
object Reminders {
    const val DAILY = "com.lj.pinkcalendar.DAILY"
    const val PILL = "com.lj.pinkcalendar.PILL"
    private const val CHANNEL = "reminders"

    fun schedule(c: Context) {
        val s = Store.data.settings
        alarm(c, DAILY, s.remindAt, s.remindPeriod || s.remindFertile)
        alarm(c, PILL, s.pillAt, s.remindPill)
    }

    private fun alarm(c: Context, action: String, minutes: Int, on: Boolean) {
        val manager = c.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(c, 0, Intent(c, ReminderReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (!on) return manager.cancel(intent)
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextAt(LocalDateTime.now(), minutes)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intent)
    }

    fun nextAt(now: LocalDateTime, minutes: Int): LocalDateTime {
        val at = now.toLocalDate().atTime(minutes / 60, minutes % 60)
        return if (at > now) at else at.plusDays(1)
    }

    fun daily(c: Context) {
        val s = Store.data.settings
        notices(Cycles(Store.data, LocalDate.now()))
            .filter { it.notify && if (it.fertility) s.remindFertile else s.remindPeriod }
            .forEach { post(c, 10 + it.kind.ordinal, it.text(c.resources)) }
    }

    fun pill(c: Context) = post(c, 1, c.getString(R.string.notice_pill))

    private fun post(c: Context, id: Int, text: String) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, c.getString(R.string.reminders), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(id, NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_flower)
            .setContentTitle(c.getString(R.string.app_name))
            .setContentText(if (Store.data.settings.discreet) c.getString(R.string.notice_discreet) else text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        Store.init(c)
        when (intent.action) {
            Reminders.DAILY -> Reminders.daily(c)
            Reminders.PILL -> Reminders.pill(c)
        }
        Reminders.schedule(c)
    }
}
