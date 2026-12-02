package com.segrego.odpady.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.segrego.odpady.MainActivity
import com.segrego.odpady.R
import com.segrego.odpady.core.Pickup
import com.segrego.odpady.core.ReminderPlanner
import com.segrego.odpady.core.argb
import com.segrego.odpady.core.emoji
import com.segrego.odpady.data.Profile
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Notifier {
    const val CH_REMINDERS = "pickup_reminders"
    const val CH_INFO = "schedule_updates"
    const val EXTRA_DATE = "open_date"

    private val dateFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("pl-PL"))

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        val reminders = NotificationChannel(
            CH_REMINDERS, "Przypomnienia o odbiorze", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Powiadomienia o zbliżającym się wywozie odpadów (widoczne na ekranie blokady)"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            enableLights(true)
            setShowBadge(true)
        }
        val info = NotificationChannel(
            CH_INFO, "Zmiany harmonogramu", NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Informacje o nowym lub zmienionym harmonogramie"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannels(listOf(reminders, info))
    }

    fun canPost(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun openIntent(context: Context, date: LocalDate?, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            date?.let { putExtra(EXTRA_DATE, it.toString()) }
        }
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @SuppressLint("MissingPermission")
    fun showPickupReminder(context: Context, profile: Profile, date: LocalDate, pickups: List<Pickup>) {
        if (!canPost(context) || pickups.isEmpty()) return
        val types = pickups.map { it.type }.distinct()
        val rel = ReminderPlanner.relativeLabel(date)
        val title = "$rel odbiór: " + types.joinToString(", ") { it.shortLabel }
        val dateText = date.format(dateFmt).replaceFirstChar { it.uppercase() }
        val where = if (profile.addressLine.isNotBlank()) "${profile.name} · ${profile.addressLine}" else profile.name
        val short = "$where — wystaw pojemniki do 7:00"
        val big = buildString {
            appendLine("$dateText · $where")
            types.forEach { appendLine("${it.emoji}  ${it.label} — ${it.container}") }
            append("Odbiór od 7:00. Wystaw pojemniki przy posesji.")
        }
        val id = (profile.id + date).hashCode()
        val builder = NotificationCompat.Builder(context, CH_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_bin)
            .setColor(types.first().argb.toInt())
            .setContentTitle(title)
            .setContentText(short)
            .setStyle(NotificationCompat.BigTextStyle().bigText(big))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openIntent(context, date, id))
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
        NotificationManagerCompat.from(context).notify(id, builder.build())
    }

    @SuppressLint("MissingPermission")
    fun showInfo(context: Context, id: Int, title: String, text: String) {
        if (!canPost(context)) return
        val n = NotificationCompat.Builder(context, CH_INFO)
            .setSmallIcon(R.drawable.ic_stat_bin)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openIntent(context, null, id))
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
    }
}
