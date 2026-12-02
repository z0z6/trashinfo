package com.segrego.odpady.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.segrego.odpady.core.Pickup
import com.segrego.odpady.core.ReminderPlanner
import com.segrego.odpady.core.WasteType
import com.segrego.odpady.core.emoji
import com.segrego.odpady.data.Profile
import com.segrego.odpady.ui.AppViewModel
import com.segrego.odpady.ui.EditorRequest
import com.segrego.odpady.ui.Tab
import com.segrego.odpady.ui.components.Avatar
import com.segrego.odpady.ui.components.Badge
import com.segrego.odpady.ui.components.DayRing
import com.segrego.odpady.ui.components.EmptyHint
import com.segrego.odpady.ui.components.Fmt
import com.segrego.odpady.ui.components.IconCircle
import com.segrego.odpady.ui.components.SectionTitle
import com.segrego.odpady.ui.components.SegCard
import com.segrego.odpady.ui.components.WasteTile
import com.segrego.odpady.ui.theme.Seg
import com.segrego.odpady.ui.theme.color
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

@Composable
fun HomeScreen(vm: AppViewModel) {
    val profile by vm.active.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val pickups by vm.pickups.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }

    val byDate = remember(pickups) { pickups.groupBy { it.date }.toSortedMap() }
    val upcoming = remember(byDate, today) { byDate.filterKeys { !it.isBefore(today) }.entries.toList() }
    val next = upcoming.firstOrNull()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars))
            Spacer(Modifier.height(8.dp))
            TopRow(
                profile = profile,
                profiles = profiles,
                syncing = sync.running,
                onSelect = { vm.setActive(it) },
                onAdd = { vm.editor = EditorRequest(null) },
                onSync = { vm.syncNow() }
            )
        }
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Text("Odpady", style = MaterialTheme.typography.displaySmall, color = Seg.x.ink)
                Text(Fmt.fullYear(today), style = MaterialTheme.typography.bodyLarge, color = Seg.x.inkSoft)
            }
        }
        item { WeekStrip(today, byDate) { vm.openDay(it) } }
        item {
            if (next != null) {
                HeroCard(next.key, next.value, today) { vm.openDay(next.key) }
            } else {
                SegCard(Modifier.fillMaxWidth()) {
                    EmptyHint(
                        "🗓️", "Brak nadchodzących terminów",
                        "Odśwież dane lub sprawdź wybrane frakcje w ustawieniach adresu."
                    )
                }
            }
        }
        if (upcoming.size > 1) {
            item {
                val in30 = upcoming.count { ChronoUnit.DAYS.between(today, it.key) <= 30 }
                SectionTitle("Nadchodzące", Modifier.padding(top = 8.dp)) {
                    Badge("$in30 terminów · 30 dni")
                }
            }
            items(upcoming.drop(1).take(8), key = { it.key.toString() }) { (date, list) ->
                UpcomingRow(date, list, today) { vm.openDay(date) }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Text(
                        "Pokaż wszystkie w kalendarzu →",
                        style = MaterialTheme.typography.labelLarge,
                        color = Seg.x.inkSoft,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { vm.tab = Tab.CALENDAR }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
        item { YearChart(pickups, today) }
        item { TypesCard(pickups, today) }
        item { InfoCard() }
    }
}

@Composable
private fun TopRow(
    profile: Profile?,
    profiles: List<Profile>,
    syncing: Boolean,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onSync: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Seg.x.card)
                    .clickable { open = true }
                    .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(profile?.name ?: "?", profile?.colorIndex ?: 0, 36.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f, fill = false)) {
                    Text(
                        profile?.name ?: "Dodaj adres", style = MaterialTheme.typography.titleSmall,
                        color = Seg.x.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        profile?.let { "${it.addressLine.ifBlank { it.city }} · ${it.building.shortLabel}" } ?: "",
                        style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Seg.x.inkSoft)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                profiles.forEach { p ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                Text(p.fullAddress, style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
                            }
                        },
                        leadingIcon = { Avatar(p.name, p.colorIndex, 30.dp) },
                        trailingIcon = { if (p.id == profile?.id) Icon(Icons.Rounded.Check, null) },
                        onClick = { onSelect(p.id); open = false }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Dodaj kolejny adres") },
                    leadingIcon = { Icon(Icons.Rounded.Add, null) },
                    onClick = { open = false; onAdd() }
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        val spin = rememberInfiniteTransition(label = "spin")
        val angle by spin.animateFloat(
            0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "angle"
        )
        IconCircle(Icons.Rounded.Refresh, onSync, Modifier.rotate(if (syncing) angle else 0f))
    }
}

@Composable
private fun WeekStrip(today: LocalDate, byDate: Map<LocalDate, List<Pickup>>, onDay: (LocalDate) -> Unit) {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (i in 0 until 7) {
            val d = monday.plusDays(i.toLong())
            val isToday = d == today
            val types = byDate[d].orEmpty().map { it.type }.distinct()
            Column(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isToday) Seg.x.card else Color.Transparent)
                    .clickable { onDay(d) }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(Fmt.weekdayLetter(d), style = MaterialTheme.typography.labelMedium, color = Seg.x.inkSoft)
                Spacer(Modifier.height(8.dp))
                DayRing(types, 34.dp, 4.dp, if (d.isBefore(today)) Seg.x.hairline else Seg.x.ink.copy(alpha = 0.85f))
                Spacer(Modifier.height(8.dp))
                Text(
                    d.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (d.isBefore(today)) Seg.x.inkFaint else Seg.x.ink,
                    fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun HeroCard(date: LocalDate, list: List<Pickup>, today: LocalDate, onClick: () -> Unit) {
    val x = Seg.x
    val days = ChronoUnit.DAYS.between(today, date).toInt()
    val types = list.map { it.type }.distinct()
    SegCard(Modifier.fillMaxWidth(), onClick = onClick, color = x.hero, padding = PaddingValues(22.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("NAJBLIŻSZY ODBIÓR", style = MaterialTheme.typography.labelSmall, color = x.onHero.copy(alpha = 0.6f))
                Spacer(Modifier.height(6.dp))
                Text(
                    ReminderPlanner.relativeLabel(date, today),
                    style = MaterialTheme.typography.displaySmall, color = x.onHero
                )
                Text(Fmt.full(date), style = MaterialTheme.typography.bodyLarge, color = x.onHero.copy(alpha = 0.7f))
            }
            CountdownRing(days, types)
        }
        Spacer(Modifier.height(18.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(types) { t ->
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(x.onHero.copy(alpha = 0.10f))
                        .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(t.color.copy(alpha = 0.9f)),
                        contentAlignment = Alignment.Center
                    ) { Text(t.emoji, fontSize = 17.sp) }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(t.shortLabel, style = MaterialTheme.typography.titleSmall, color = x.onHero)
                        Text(t.container, style = MaterialTheme.typography.labelSmall, color = x.onHero.copy(alpha = 0.6f))
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "⏰  Odbiór od 7:00 – wystaw pojemniki przy posesji",
            style = MaterialTheme.typography.bodySmall, color = x.onHero.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun CountdownRing(days: Int, types: List<WasteType>) {
    val x = Seg.x
    val progress = (1f - (days.coerceIn(0, 14) / 14f)).coerceIn(0.06f, 1f)
    val ringColor = types.firstOrNull()?.color ?: x.accent
    Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 7.dp.toPx()
            val s = Size(size.width - sw, size.height - sw)
            val o = Offset(sw / 2, sw / 2)
            drawArc(x.onHero.copy(alpha = 0.12f), 0f, 360f, false, o, s, style = Stroke(sw))
            drawArc(
                if (ringColor == Color(0xFF2C2C30) && !x.dark) x.accent else ringColor,
                -90f, 360f * progress, false, o, s, style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$days", color = x.onHero, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(Fmt.daysWord(days), color = x.onHero.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun UpcomingRow(date: LocalDate, list: List<Pickup>, today: LocalDate, onClick: () -> Unit) {
    val types = list.map { it.type }.distinct()
    SegCard(Modifier.fillMaxWidth(), onClick = onClick, padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.width(54.dp).clip(RoundedCornerShape(16.dp)).background(Seg.x.cardMuted).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(Fmt.weekdayShort(date), style = MaterialTheme.typography.labelSmall, color = Seg.x.inkSoft)
                Text("${date.dayOfMonth}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Seg.x.ink)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    types.joinToString(" · ") { it.shortLabel },
                    style = MaterialTheme.typography.titleMedium, color = Seg.x.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.take(5).forEach { WasteTile(it, 28.dp, 9.dp) }
                }
            }
            Spacer(Modifier.width(8.dp))
            Badge(ReminderPlanner.relativeLabel(date, today))
        }
    }
}

@Composable
private fun YearChart(pickups: List<Pickup>, today: LocalDate) {
    val year = today.year
    val dates = pickups.filter { it.date.year == year }.map { it.date }.toSet()
    if (dates.isEmpty()) return
    val perMonth = (1..12).map { m -> dates.count { it.monthValue == m } }
    val max = (perMonth.maxOrNull() ?: 1).coerceAtLeast(1)
    val left = dates.count { !it.isBefore(today) }
    SegCard(Modifier.fillMaxWidth()) {
        Text("Dni odbioru w $year", style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${dates.size}", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = Seg.x.ink, letterSpacing = (-1).sp)
            Spacer(Modifier.width(10.dp))
            Text(
                "≈ jeszcze $left w tym roku", style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            perMonth.forEachIndexed { i, count ->
                val current = i + 1 == today.monthValue
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .fillMaxWidth()
                            .weight((count.toFloat() / max).coerceAtLeast(0.08f), fill = true)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (current) Seg.x.ink else Seg.x.cardMuted)
                    )
                    if (count < max) Spacer(Modifier.weight((1f - count.toFloat() / max).coerceAtLeast(0.0001f)))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            "SLMKMCLSWPLG".forEachIndexed { i, c ->
                Text(
                    c.toString(), Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (i + 1 == today.monthValue) Seg.x.ink else Seg.x.inkFaint
                )
            }
        }
    }
}

@Composable
private fun TypesCard(pickups: List<Pickup>, today: LocalDate) {
    val nextByType = pickups.filter { !it.date.isBefore(today) }
        .groupBy { it.type }
        .mapValues { (_, v) -> v.minOf { it.date } }
        .toList()
        .sortedBy { it.second }
    if (nextByType.isEmpty()) return
    SegCard(Modifier.fillMaxWidth()) {
        Text("Następny odbiór każdej frakcji", style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
        Spacer(Modifier.height(10.dp))
        nextByType.forEach { (type, date) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                WasteTile(type, 38.dp, 12.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(type.label, style = MaterialTheme.typography.titleSmall, color = Seg.x.ink)
                    Text(Fmt.short(date), style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
                }
                Box(Modifier.size(8.dp).clip(CircleShape).background(type.color))
                Spacer(Modifier.width(8.dp))
                Text(
                    ReminderPlanner.relativeLabel(date, today),
                    style = MaterialTheme.typography.labelLarge, color = Seg.x.ink
                )
            }
        }
    }
}

@Composable
private fun InfoCard() {
    val context = LocalContext.current
    SegCard(Modifier.fillMaxWidth(), color = Seg.x.cardMuted) {
        Text("Dobrze wiedzieć", style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
        Spacer(Modifier.height(8.dp))
        Text(
            "• Odbiór zaczyna się o 7:00 – pojemniki wystaw wieczorem lub wcześnie rano.\n" +
                "• Popiół (szary worek) odbierany jest po zgłoszeniu w Wydziale Gospodarki Komunalnej i Ochrony Środowiska UM.\n" +
                "• Choinki odbierane są w terminach oznaczonych 🎄.",
            style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft
        )
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(Seg.x.card)
                .clickable { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:296911472"))) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Call, null, tint = Seg.x.ink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("OPK Ostrołęka · 29 69 11 472", style = MaterialTheme.typography.labelLarge, color = Seg.x.ink)
        }
    }
}
