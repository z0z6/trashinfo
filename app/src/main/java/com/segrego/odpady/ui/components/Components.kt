package com.segrego.odpady.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.segrego.odpady.core.WasteType
import com.segrego.odpady.core.emoji
import com.segrego.odpady.ui.theme.Seg
import com.segrego.odpady.ui.theme.color
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val PL: Locale = Locale.forLanguageTag("pl-PL")

object Fmt {
    private val fDayMonth = DateTimeFormatter.ofPattern("d MMMM", PL)
    private val fFull = DateTimeFormatter.ofPattern("EEEE, d MMMM", PL)
    private val fFullYear = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", PL)
    private val fTime = DateTimeFormatter.ofPattern("HH:mm", PL)
    private val fShort = DateTimeFormatter.ofPattern("EEE, d MMM", PL)

    fun dayMonth(d: LocalDate): String = d.format(fDayMonth)
    fun full(d: LocalDate): String = d.format(fFull).cap()
    fun fullYear(d: LocalDate): String = d.format(fFullYear).cap()
    fun short(d: LocalDate): String = d.format(fShort).cap()
    fun time(t: java.time.temporal.TemporalAccessor): String = fTime.format(t)
    fun weekdayShort(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.SHORT, PL).trimEnd('.').cap()
    fun weekdayLetter(d: LocalDate): String = when (d.dayOfWeek.value) {
        1 -> "P"; 2 -> "W"; 3 -> "Ś"; 4 -> "C"; 5 -> "P"; 6 -> "S"; else -> "N"
    }
    fun monthName(month: Int): String =
        java.time.Month.of(month).getDisplayName(TextStyle.FULL_STANDALONE, PL).cap()

    fun String.cap(): String = replaceFirstChar { it.titlecase(PL) }

    fun daysWord(n: Int): String = when {
        n == 1 -> "dzień"
        else -> "dni"
    }
}

val AvatarColors = listOf(
    Color(0xFFFF9F0A), Color(0xFF2F7BF6), Color(0xFF1FA45B), Color(0xFFE5484D),
    Color(0xFF8E4EC6), Color(0xFF12A594), Color(0xFFD6409F), Color(0xFF6E56CF)
)

@Composable
fun SegCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(20.dp),
    color: Color = Seg.x.card,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    val x = Seg.x
    Column(
        modifier
            .shadow(if (x.dark) 0.dp else 10.dp, shape, ambientColor = Color(0x14000000), spotColor = Color(0x14000000))
            .clip(shape)
            .background(color)
            .then(if (x.dark) Modifier.border(BorderStroke(1.dp, x.hairline), shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content
    )
}

@Composable
fun WasteTile(type: WasteType, size: Dp = 48.dp, corner: Dp = 14.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(type.color.copy(alpha = if (Seg.x.dark) 0.22f else 0.13f)),
        contentAlignment = Alignment.Center
    ) {
        Text(type.emoji, fontSize = (size.value * 0.48f).sp)
    }
}

@Composable
fun ColorDot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** Pierścień dnia: segmenty w kolorach frakcji (jak pierścienie aktywności). */
@Composable
fun DayRing(types: List<WasteType>, size: Dp = 34.dp, stroke: Dp = 4.dp, emptyColor: Color = Seg.x.hairline) {
    Canvas(Modifier.size(size)) {
        val sw = stroke.toPx()
        val inset = sw / 2
        val arcSize = Size(this.size.width - sw, this.size.height - sw)
        if (types.isEmpty()) {
            drawArc(emptyColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(sw))
        } else {
            val gap = if (types.size > 1) 14f else 0f
            val sweep = 360f / types.size
            types.forEachIndexed { i, t ->
                drawArc(
                    t.color, -90f + i * sweep + gap / 2, sweep - gap, false,
                    Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = true,
    trailing: String? = null,
    enabled: Boolean = true
) {
    val x = Seg.x
    val bg = if (filled) x.ink else x.cardMuted
    val fg = if (filled) (if (x.dark) Color(0xFF111113) else Color.White) else x.ink
    Row(
        modifier
            .then(if (filled && !x.dark) Modifier.shadow(12.dp, RoundedCornerShape(50), spotColor = Color(0x55000000)) else Modifier)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) bg else bg.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(fg.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(12.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).background(fg.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 3.dp)
            ) { Text(trailing, color = fg, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

@Composable
fun Badge(text: String, modifier: Modifier = Modifier, bg: Color = Seg.x.cardMuted, fg: Color = Seg.x.inkSoft) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp)
    ) { Text(text, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
}

@Composable
fun TypeChip(type: WasteType, selected: Boolean, onClick: () -> Unit, compact: Boolean = false) {
    val x = Seg.x
    val bg by animateColorAsState(if (selected) type.color.copy(alpha = if (x.dark) 0.28f else 0.15f) else x.cardMuted, label = "chip")
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, if (selected) type.color.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(type.emoji, fontSize = 14.sp)
        Spacer(Modifier.width(6.dp))
        Text(
            type.shortLabel,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) x.ink else x.inkSoft
        )
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Seg.x.ink, modifier = Modifier.weight(1f, fill = false))
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
fun Avatar(name: String, colorIndex: Int, size: Dp = 40.dp) {
    val c = AvatarColors[Math.floorMod(colorIndex, AvatarColors.size)]
    Box(
        Modifier.size(size).clip(CircleShape).background(c.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase(PL).ifEmpty { "?" },
            color = c, fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.42f).sp
        )
    }
}

@Composable
fun IconCircle(icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val x = Seg.x
    Box(
        modifier.size(size).clip(CircleShape).background(x.card).clickable(onClick = onClick)
            .then(if (x.dark) Modifier.border(1.dp, x.hairline, CircleShape) else Modifier),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = x.ink, modifier = Modifier.size(20.dp)) }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Seg.x.hairline))
}

@Composable
fun KeyValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Seg.x.inkSoft, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, color = Seg.x.ink, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
fun EmptyHint(emoji: String, title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 40.sp)
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft)
    }
}
