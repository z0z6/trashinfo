package com.segrego.odpady.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.segrego.odpady.BuildConfig
import com.segrego.odpady.data.AppSettings
import com.segrego.odpady.data.Origin
import com.segrego.odpady.data.ThemeMode
import com.segrego.odpady.notify.Notifier
import com.segrego.odpady.notify.ReminderScheduler
import com.segrego.odpady.source.OstrolekaSource
import com.segrego.odpady.ui.AppViewModel
import com.segrego.odpady.ui.components.Badge
import com.segrego.odpady.ui.components.Fmt
import com.segrego.odpady.ui.components.Hairline
import com.segrego.odpady.ui.components.PillButton
import com.segrego.odpady.ui.components.SegCard
import com.segrego.odpady.ui.places.segSwitchColors
import com.segrego.odpady.ui.theme.Seg
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val schedules by vm.schedules.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val canNotify = remember(refresh) { Notifier.canPost(context) }
    val canExact = remember(refresh) { ReminderScheduler.canExact(context) }
    val nextReminder = remember(s, profiles, schedules, refresh) { ReminderScheduler.nextReminder() }

    var pickTime by remember { mutableStateOf<Int?>(null) } // 0 = główne, 1 = rano

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh++
        ReminderScheduler.reschedule(context)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars))
            Spacer(Modifier.height(16.dp))
            Text("Ustawienia", style = MaterialTheme.typography.displaySmall, color = Seg.x.ink)
        }

        // ---------------------------------------------------------------- przypomnienia
        item {
            SegCard(Modifier.fillMaxWidth()) {
                ToggleRow("Przypomnienia", "Powiadomienie na ekranie blokady przed wywozem", s.remindersEnabled) {
                    vm.updateSettings { st -> st.copy(remindersEnabled = it) }
                }
                if (s.remindersEnabled) {
                    Spacer(Modifier.height(12.dp)); Hairline(); Spacer(Modifier.height(14.dp))
                    Text("Ile dni przed odbiorem", style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
                    Spacer(Modifier.height(10.dp))
                    DaysStepper(s.daysBefore) { d -> vm.updateSettings { it.copy(daysBefore = d) } }
                    Spacer(Modifier.height(14.dp))
                    ValueRow("Godzina przypomnienia", "%02d:%02d".format(s.hour, s.minute)) { pickTime = 0 }
                    Spacer(Modifier.height(10.dp)); Hairline(); Spacer(Modifier.height(10.dp))
                    if (s.daysBefore > 0) {
                        ToggleRow("Także rano w dniu odbioru", "Krótko przed 7:00, gdy trzeba wystawić pojemnik", s.morningOfPickup) {
                            vm.updateSettings { st -> st.copy(morningOfPickup = it) }
                        }
                        if (s.morningOfPickup) {
                            Spacer(Modifier.height(8.dp))
                            ValueRow("Godzina porannego przypomnienia", "%02d:%02d".format(s.morningHour, s.morningMinute)) { pickTime = 1 }
                        }
                        Spacer(Modifier.height(10.dp)); Hairline(); Spacer(Modifier.height(10.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Seg.x.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) { Text("⏰", fontSize = 18.sp) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Następne przypomnienie", style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
                            Text(
                                nextReminder?.let { "${Fmt.full(it.toLocalDate())}, ${Fmt.time(it)}" } ?: "brak zaplanowanych",
                                style = MaterialTheme.typography.titleSmall, color = Seg.x.ink
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    PillButton(
                        "Wyślij testowe powiadomienie", { vm.sendTestNotification() },
                        Modifier.fillMaxWidth(), icon = Icons.Rounded.NotificationsActive, filled = false
                    )
                }
            }
        }

        // ---------------------------------------------------------------- uprawnienia
        item {
            SegCard(Modifier.fillMaxWidth()) {
                Text("Uprawnienia", style = MaterialTheme.typography.titleLarge, color = Seg.x.ink)
                Spacer(Modifier.height(10.dp))
                PermissionRow(
                    "Powiadomienia", if (canNotify) "Włączone" else "Wyłączone – przypomnienia nie dotrą", canNotify,
                    if (canNotify) "Kanał" else "Włącz"
                ) {
                    if (!canNotify && Build.VERSION.SDK_INT >= 33) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openChannelSettings(context)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PermissionRow(
                        "Dokładne alarmy",
                        if (canExact) "Przypomnienia o wybranej minucie" else "System może opóźnić przypomnienie",
                        canExact, if (canExact) "OK" else "Zezwól"
                    ) {
                        if (!canExact) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                                )
                            }
                        }
                    }
                }
                PermissionRow("Oszczędzanie baterii", "Wyłącz optymalizację dla aplikacji, jeśli powiadomienia się spóźniają", true, "Otwórz") {
                    runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Na ekranie blokady widać pełną treść, jeśli w ustawieniach systemu włączone jest „Pokazuj całą treść powiadomień”.",
                    style = MaterialTheme.typography.bodySmall, color = Seg.x.inkFaint
                )
            }
        }

        // ---------------------------------------------------------------- dane
        item {
            SegCard(Modifier.fillMaxWidth()) {
                Text("Dane z ostroleka.pl", style = MaterialTheme.typography.titleLarge, color = Seg.x.ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (sync.lastSuccessAt > 0) "Ostatnia aktualizacja: ${formatMillis(sync.lastSuccessAt)}"
                    else "Jeszcze nie pobrano danych online – używam harmonogramu wbudowanego w aplikację.",
                    style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft
                )
                sync.lastError?.let {
                    Spacer(Modifier.height(6.dp))
                    Text("⚠️ $it", style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
                }
                Spacer(Modifier.height(12.dp))
                schedules.values.sortedWith(compareBy({ it.schedule.year }, { it.schedule.building.ordinal })).forEach { st ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${st.schedule.building.shortLabel} ${st.schedule.year}", style = MaterialTheme.typography.titleSmall, color = Seg.x.ink)
                            Text(
                                "${st.schedule.pickups.map { it.date }.toSet().size} dni odbioru" +
                                    if (st.origin == Origin.ONLINE) " · pobrano ${formatMillis(st.fetchedAt)}" else "",
                                style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft
                            )
                        }
                        Badge(
                            if (st.origin == Origin.ONLINE) "online" else "wbudowane",
                            bg = if (st.origin == Origin.ONLINE) Color(0xFF1FA45B).copy(alpha = 0.15f) else Seg.x.cardMuted,
                            fg = Seg.x.ink
                        )
                        st.pdfUrl?.let { url ->
                            Spacer(Modifier.width(6.dp))
                            Badge("PDF", Modifier.clip(RoundedCornerShape(10.dp)).clickable { openUrl(context, url) })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                ToggleRow("Automatyczna aktualizacja", "Sprawdzaj stronę miasta co 12 godzin", s.autoSync) {
                    vm.updateSettings { st -> st.copy(autoSync = it) }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(
                        if (sync.running) "Pobieranie…" else "Synchronizuj", { vm.syncNow() },
                        Modifier.weight(1f), icon = Icons.Rounded.Refresh, enabled = !sync.running
                    )
                    PillButton("Strona miasta", { openUrl(context, OstrolekaSource.LIST_URL) }, filled = false)
                }
            }
        }

        // ---------------------------------------------------------------- wygląd
        item {
            SegCard(Modifier.fillMaxWidth()) {
                Text("Wygląd", style = MaterialTheme.typography.titleLarge, color = Seg.x.ink)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.clip(RoundedCornerShape(50)).background(Seg.x.cardMuted).padding(4.dp)) {
                    ThemeMode.entries.forEach { m ->
                        val sel = m == s.themeMode
                        Text(
                            m.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sel) (if (Seg.x.dark) Color(0xFF111113) else Color.White) else Seg.x.inkSoft,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(50))
                                .background(if (sel) Seg.x.ink else Color.Transparent)
                                .clickable { vm.updateSettings { it.copy(themeMode = m) } }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // ---------------------------------------------------------------- o aplikacji
        item {
            SegCard(Modifier.fillMaxWidth(), color = Seg.x.cardMuted) {
                Text("Segrego ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Nieoficjalna aplikacja. Terminy pochodzą z harmonogramów publikowanych przez Urząd Miasta Ostrołęki " +
                        "(ostroleka.pl). W razie rozbieżności obowiązuje harmonogram miasta. Wyszukiwanie adresów: © OpenStreetMap.",
                    style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft
                )
            }
        }
    }

    pickTime?.let { which ->
        TimeDialog(
            initialHour = if (which == 0) s.hour else s.morningHour,
            initialMinute = if (which == 0) s.minute else s.morningMinute,
            onDismiss = { pickTime = null },
            onConfirm = { h, m ->
                pickTime = null
                vm.updateSettings { st: AppSettings ->
                    if (which == 0) st.copy(hour = h, minute = m) else st.copy(morningHour = h, morningMinute = m)
                }
            }
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onChange, colors = segSwitchColors())
    }
}

@Composable
private fun ValueRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Seg.x.ink, modifier = Modifier.weight(1f))
        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Seg.x.cardMuted).padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Seg.x.ink)
        }
    }
}

@Composable
private fun DaysStepper(value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton(Icons.Rounded.Remove, value > 0) { onChange(value - 1) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = Seg.x.ink)
            Text(
                when (value) {
                    0 -> "w dniu odbioru"
                    1 -> "dzień wcześniej"
                    else -> "dni wcześniej"
                },
                style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft
            )
        }
        StepButton(Icons.Rounded.Add, value < 14) { onChange(value + 1) }
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0, 1, 2, 3, 7).forEach { d ->
            val sel = d == value
            Text(
                if (d == 0) "w dniu" else "$d d",
                style = MaterialTheme.typography.labelLarge,
                color = if (sel) (if (Seg.x.dark) Color(0xFF111113) else Color.White) else Seg.x.inkSoft,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) Seg.x.ink else Seg.x.cardMuted)
                    .clickable { onChange(d) }.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape)
            .background(if (enabled) Seg.x.ink else Seg.x.cardMuted)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = if (enabled) (if (Seg.x.dark) Color(0xFF111113) else Color.White) else Seg.x.inkFaint)
    }
}

@Composable
private fun PermissionRow(title: String, subtitle: String, ok: Boolean, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(10.dp).clip(CircleShape).background(if (ok) Color(0xFF1FA45B) else Color(0xFFE5484D))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Seg.x.ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
        }
        Text(
            action,
            style = MaterialTheme.typography.labelLarge, color = Seg.x.ink,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Seg.x.cardMuted)
                .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initialHour: Int, initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    val state = rememberTimePickerState(initialHour, initialMinute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Seg.x.card,
        title = { Text("Wybierz godzinę") },
        text = {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = Seg.x.cardMuted,
                    selectorColor = Seg.x.ink,
                    timeSelectorSelectedContainerColor = Seg.x.ink,
                    timeSelectorSelectedContentColor = if (Seg.x.dark) Color(0xFF111113) else Color.White,
                    timeSelectorUnselectedContainerColor = Seg.x.cardMuted
                )
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text("OK", color = Seg.x.ink) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj", color = Seg.x.inkSoft) } }
    )
}

private fun formatMillis(ms: Long): String {
    val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault())
    return "${Fmt.short(dt.toLocalDate())}, ${Fmt.time(dt)}"
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private fun openChannelSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, Notifier.CH_REMINDERS)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }
    runCatching { context.startActivity(intent) }
}
