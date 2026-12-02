package com.segrego.odpady.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.segrego.odpady.core.ReminderPlanner
import com.segrego.odpady.core.ReminderRule
import com.segrego.odpady.data.AppSettings
import com.segrego.odpady.data.Repo
import com.segrego.odpady.work.SyncWorker
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Ustawia jeden alarm na najbliższe przypomnienie; po jego wywołaniu planuje kolejny. */
object ReminderScheduler {
    private const val TAG = "ReminderScheduler"
    private const val REQUEST_CODE = 4242
    const val ACTION_FIRE = "com.segrego.odpady.REMINDER"

    fun rule(s: AppSettings) = ReminderRule(
        daysBefore = s.daysBefore,
        time = LocalTime.of(s.hour, s.minute),
        morningOf = s.morningOfPickup,
        morningTime = LocalTime.of(s.morningHour, s.morningMinute)
    )

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE)
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun canExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(AlarmManager::class.java)
        return am.canScheduleExactAlarms()
    }

    /** Najbliższe zaplanowane przypomnienie (do wyświetlenia w UI). */
    fun nextReminder(): LocalDateTime? {
        val s = Repo.settings.value
        if (!s.remindersEnabled) return null
        val dates = Repo.profiles.value.filter { it.notify }.flatMap { p -> Repo.pickupsFor(p).map { it.date } }.toSet()
        return ReminderPlanner.next(dates, rule(s), LocalDateTime.now())
    }

    fun reschedule(context: Context) {
        Repo.init(context)
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(context)
        am.cancel(pi)
        if (Repo.lastReminderFiredAt == 0L) Repo.lastReminderFiredAt = System.currentTimeMillis()
        val next = nextReminder() ?: return
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        try {
            if (canExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "exact alarm denied, falling back", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
        Log.i(TAG, "Następne przypomnienie: $next")
    }

    /** Wysyła przypomnienia przypadające od ostatniego wywołania do teraz. */
    fun fireDue(context: Context) {
        Repo.init(context)
        val s = Repo.settings.value
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        val last = LocalDateTime.ofInstant(Instant.ofEpochMilli(Repo.lastReminderFiredAt), zone)
        val cutoff = now.minusHours(2)
        val from: LocalDateTime = if (last.isAfter(cutoff)) last else cutoff
        if (s.remindersEnabled) {
            for (profile in Repo.profiles.value.filter { it.notify }) {
                val byDate = Repo.pickupsFor(profile).groupBy { it.date }
                val due = ReminderPlanner.due(byDate.keys, rule(s), from, now.plusMinutes(1))
                for (d in due.distinctBy { it.pickupDate }) {
                    Notifier.showPickupReminder(context, profile, d.pickupDate, byDate[d.pickupDate].orEmpty())
                }
            }
        }
        Repo.lastReminderFiredAt = System.currentTimeMillis()
        reschedule(context)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.fireDue(context)
    }
}

/** Po restarcie telefonu, aktualizacji aplikacji lub zmianie czasu alarmy trzeba ustawić od nowa. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.reschedule(context)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            SyncWorker.schedulePeriodic(context)
        }
    }
}
