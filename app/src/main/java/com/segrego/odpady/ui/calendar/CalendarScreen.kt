package com.segrego.odpady.ui.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.segrego.odpady.core.Pickup
import com.segrego.odpady.core.ReminderPlanner
import com.segrego.odpady.core.WasteType
import com.segrego.odpady.ui.AppViewModel
import com.segrego.odpady.ui.components.Badge
import com.segrego.odpady.ui.components.ColorDot
import com.segrego.odpady.ui.components.EmptyHint
import com.segrego.odpady.ui.components.Fmt
import com.segrego.odpady.ui.components.IconCircle
import com.segrego.odpady.ui.components.SegCard
import com.segrego.odpady.ui.components.TypeChip
import com.segrego.odpady.ui.components.WasteTile
import com.segrego.odpady.ui.theme.Seg
import com.segrego.odpady.ui.theme.color
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

@Composable
fun CalendarScreen(vm: AppViewModel) {
    val pickups by vm.pickups.collectAsStateWithLifecycle()
    val profile by vm.active.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }

    var hidden by remember { mutableStateOf(setOf<WasteType>()) }
    var listMode by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf(vm.calendarFocus ?: today) }

    val visible = remember(pickups, hidden) { pickups.filter { it.type !in hidden } }
    val byDate = remember(visible) { visible.groupBy { it.date } }
    val presentTypes = remember(pickups) { pickups.map { it.type }.distinct().sortedBy { it.ordinal } }

    // zakres miesięcy: od stycznia roku najstarszych danych do grudnia ostatniego roku z danymi
    val first = YearMonth.of(minOf(pickups.minOfOrNull { it.date.year } ?: today.year, today.year), 1)
    val last = YearMonth.of(maxOf(pickups.maxOfOrNull { it.date.year } ?: today.year, today.year), 12)
    val monthCount = (ChronoUnit.MONTHS.between(first, last) + 1).toInt()
    val startIndex = ChronoUnit.MONTHS.between(first, YearMonth.from(selected)).toInt().coerceIn(0, monthCount - 1)
    val pager = rememberPagerState(initialPage = startIndex) { monthCount }
    val scope = rememberCoroutineScope()

    LaunchedEffect(vm.calendarFocus) {
        val f = vm.calendarFocus ?: return@LaunchedEffect
        selected = f
        listMode = false
        val idx = ChronoUnit.MONTHS.between(first, YearMonth.from(f)).toInt().coerceIn(0, monthCount - 1)
        pager.scrollToPage(idx)
        vm.calendarFocus = null
    }

    val month = first.plusMonths(pager.currentPage.toLong())

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars))
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Kalendarz", style = MaterialTheme.typography.displaySmall, color = Seg.x.ink)
                    Text(
                        profile?.let { "${it.name} · ${it.building.shortLabel}" } ?: "",
                        style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft
                    )
                }
                ModeSwitch(listMode) { listMode = it }
            }
            Spacer(Modifier.height(14.dp))
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(presentTypes) { t ->
                TypeChip(t, t !in hidden, onClick = { hidden = if (t in hidden) hidden - t else hidden + t }, compact = true)
            }
        }
        Spacer(Modifier.height(14.dp))

        AnimatedContent(listMode, label = "mode") { asList ->
            if (asList) {
                AgendaList(visible, today)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        SegCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 14.dp, vertical = 16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(start = 6.dp)) {
                                    Text(Fmt.monthName(month.monthValue), style = MaterialTheme.typography.headlineSmall, color = Seg.x.ink)
                                    Text("${month.year}", style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
                                }
                                if (YearMonth.from(today) != month) {
                                    Badge("Dziś", Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                        selected = today
                                        scope.launch {
                                            pager.animateScrollToPage(ChronoUnit.MONTHS.between(first, YearMonth.from(today)).toInt())
                                        }
                                    }, bg = Seg.x.ink, fg = if (Seg.x.dark) Color(0xFF111113) else Color.White)
                                    Spacer(Modifier.width(8.dp))
                                }
                                IconCircle(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, {
                                    scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) }
                                }, size = 38.dp)
                                Spacer(Modifier.width(6.dp))
                                IconCircle(Icons.AutoMirrored.Rounded.KeyboardArrowRight, {
                                    scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(monthCount - 1)) }
                                }, size = 38.dp)
                            }
                            Spacer(Modifier.height(14.dp))
                            WeekHeader()
                            Spacer(Modifier.height(6.dp))
                            HorizontalPager(state = pager, beyondViewportPageCount = 1) { page ->
                                MonthGrid(first.plusMonths(page.toLong()), byDate, today, selected) { selected = it }
                            }
                        }
                    }
                    item { DayDetails(selected, byDate[selected].orEmpty(), visible, today) { selected = it } }
                    item { Legend(presentTypes) }
                }
            }
        }
    }
}

@Composable
private fun ModeSwitch(listMode: Boolean, onChange: (Boolean) -> Unit) {
    val x = Seg.x
    Row(Modifier.clip(RoundedCornerShape(50)).background(x.card).padding(4.dp)) {
        listOf(false to "Miesiąc", true to "Lista").forEach { (value, label) ->
            val sel = value == listMode
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (sel) (if (x.dark) Color(0xFF111113) else Color.White) else x.inkSoft,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) x.ink else Color.Transparent)
                    .clickable { onChange(value) }.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun WeekHeader() {
    Row(Modifier.fillMaxWidth()) {
        listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd").forEachIndexed { i, d ->
            Text(
                d, Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = if (i >= 5) Seg.x.inkFaint else Seg.x.inkSoft
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    byDate: Map<LocalDate, List<Pickup>>,
    today: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit
) {
    val firstDay = month.atDay(1)
    val offset = firstDay.dayOfWeek.value - 1
    Column(Modifier.fillMaxWidth()) {
        for (week in 0 until 6) {
            Row(Modifier.fillMaxWidth()) {
                for (dow in 0 until 7) {
                    val idx = week * 7 + dow
                    val dayNum = idx - offset + 1
                    Box(Modifier.weight(1f).aspectRatio(0.86f), contentAlignment = Alignment.Center) {
                        if (dayNum in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayNum)
                            DayCell(date, byDate[date].orEmpty(), date == today, date == selected, date.isBefore(today)) {
                                onSelect(date)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    pickups: List<Pickup>,
    isToday: Boolean,
    isSelected: Boolean,
    past: Boolean,
    onClick: () -> Unit
) {
    val x = Seg.x
    val types = pickups.map { it.type }.distinct()
    val has = types.isNotEmpty()
    Column(
        Modifier
            .padding(2.dp)
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    isSelected -> x.ink
                    has && !past -> types.first().color.copy(alpha = if (x.dark) 0.20f else 0.10f)
                    else -> Color.Transparent
                }
            )
            .then(if (isToday && !isSelected) Modifier.border(1.5.dp, x.ink, RoundedCornerShape(14.dp)) else Modifier)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "${date.dayOfMonth}",
            fontSize = 15.sp,
            fontWeight = if (isToday || has) FontWeight.Bold else FontWeight.Medium,
            color = when {
                isSelected -> if (x.dark) Color(0xFF111113) else Color.White
                past -> x.inkFaint
                else -> x.ink
            }
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.height(6.dp)) {
            types.take(4).forEach { t ->
                Box(
                    Modifier.size(6.dp).clip(CircleShape)
                        .background(if (past && !isSelected) t.color.copy(alpha = 0.35f) else t.color)
                        .then(if (isSelected) Modifier.border(0.5.dp, Color.White.copy(alpha = 0.6f), CircleShape) else Modifier)
                )
            }
        }
    }
}

@Composable
private fun DayDetails(
    date: LocalDate,
    list: List<Pickup>,
    all: List<Pickup>,
    today: LocalDate,
    onJump: (LocalDate) -> Unit
) {
    SegCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Fmt.full(date), style = MaterialTheme.typography.titleLarge, color = Seg.x.ink)
                Text(
                    ReminderPlanner.relativeLabel(date, today),
                    style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft
                )
            }
            if (list.isNotEmpty()) Badge("${list.size} ${if (list.size == 1) "frakcja" else "frakcje"}")
        }
        Spacer(Modifier.height(12.dp))
        if (list.isEmpty()) {
            Text("Brak odbiorów tego dnia.", style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft)
            val next = all.map { it.date }.filter { it.isAfter(date) }.minOrNull()
            if (next != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Następny odbiór: ${Fmt.full(next)} →",
                    style = MaterialTheme.typography.labelLarge, color = Seg.x.ink,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onJump(next) }.padding(vertical = 6.dp)
                )
            }
        } else {
            list.distinctBy { it.type }.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    WasteTile(p.type, 46.dp, 14.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.type.label, style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
                        Text(p.type.container, style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
                    }
                    ColorDot(p.type.color, 10.dp)
                }
            }
        }
    }
}

@Composable
private fun Legend(types: List<WasteType>) {
    SegCard(Modifier.fillMaxWidth(), color = Seg.x.cardMuted, padding = PaddingValues(16.dp)) {
        Text("Legenda", style = MaterialTheme.typography.titleSmall, color = Seg.x.ink)
        Spacer(Modifier.height(8.dp))
        types.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                row.forEach { t ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        ColorDot(t.color, 10.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(t.shortLabel, style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AgendaList(pickups: List<Pickup>, today: LocalDate) {
    val grouped = remember(pickups) {
        pickups.filter { !it.date.isBefore(today) }
            .groupBy { YearMonth.from(it.date) }
            .toSortedMap()
            .mapValues { (_, v) -> v.groupBy { it.date }.toSortedMap() }
    }
    val state = rememberLazyListState()
    if (grouped.isEmpty()) {
        Box(Modifier.padding(20.dp)) {
            SegCard(Modifier.fillMaxWidth()) { EmptyHint("🗓️", "Brak terminów", "Nie ma nadchodzących odbiorów dla wybranych frakcji.") }
        }
        return
    }
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        grouped.forEach { (ym, days) ->
            item(key = "h$ym") {
                Row(Modifier.padding(top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${Fmt.monthName(ym.monthValue)} ${ym.year}",
                        style = MaterialTheme.typography.headlineSmall, color = Seg.x.ink
                    )
                    Spacer(Modifier.width(10.dp))
                    Badge("${days.size} dni")
                }
            }
            days.forEach { (date, list) ->
                item(key = date.toString()) {
                    SegCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(Fmt.weekdayShort(date), style = MaterialTheme.typography.labelSmall, color = Seg.x.inkSoft)
                                Text("${date.dayOfMonth}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Seg.x.ink)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                list.distinctBy { it.type }.forEach { p ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        WasteTile(p.type, 28.dp, 9.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(p.type.label, style = MaterialTheme.typography.titleSmall, color = Seg.x.ink)
                                    }
                                }
                            }
                            Badge(ReminderPlanner.relativeLabel(date, today))
                        }
                    }
                }
            }
        }
    }
}
