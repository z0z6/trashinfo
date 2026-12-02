package com.segrego.odpady.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.segrego.odpady.core.WasteType
import com.segrego.odpady.core.argb
import com.segrego.odpady.data.ThemeMode

/** Dodatkowe kolory spoza schematu Material (tło „szkła”, karty, akcent). */
@Immutable
data class Extra(
    val canvas: Color,
    val card: Color,
    val cardMuted: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkFaint: Color,
    val hairline: Color,
    val accent: Color,
    val hero: Color,
    val onHero: Color,
    val dark: Boolean
)

private val LightExtra = Extra(
    canvas = Color(0xFFF2F2F5),
    card = Color(0xFFFFFFFF),
    cardMuted = Color(0xFFF4F4F6),
    ink = Color(0xFF111113),
    inkSoft = Color(0xFF6B6B73),
    inkFaint = Color(0xFFA9A9B2),
    hairline = Color(0xFFE6E6EB),
    accent = Color(0xFFFF9F0A),
    hero = Color(0xFF111113),
    onHero = Color(0xFFFFFFFF),
    dark = false
)

private val DarkExtra = Extra(
    canvas = Color(0xFF0C0C0E),
    card = Color(0xFF18181B),
    cardMuted = Color(0xFF222226),
    ink = Color(0xFFF5F5F7),
    inkSoft = Color(0xFFA1A1AA),
    inkFaint = Color(0xFF63636B),
    hairline = Color(0xFF2A2A2F),
    accent = Color(0xFFFFA826),
    hero = Color(0xFFF5F5F7),
    onHero = Color(0xFF111113),
    dark = true
)

val LocalExtra = staticCompositionLocalOf { LightExtra }

object Seg {
    val x: Extra @Composable get() = LocalExtra.current
}

val WasteType.color: Color get() = Color(argb)

private fun typography(): Typography {
    val base = Typography()
    return base.copy(
        displaySmall = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp, lineHeight = 40.sp),
        headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp, lineHeight = 32.sp),
        headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp, lineHeight = 24.sp),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp),
        titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp),
        bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Normal, lineHeight = 17.sp),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp),
        labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 14.sp, letterSpacing = 0.2.sp)
    )
}

@Composable
fun SegregoTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val extra = if (dark) DarkExtra else LightExtra
    val scheme = if (dark) {
        darkColorScheme(
            primary = extra.ink, onPrimary = Color(0xFF111113),
            secondary = extra.accent, onSecondary = Color.Black,
            background = extra.canvas, onBackground = extra.ink,
            surface = extra.card, onSurface = extra.ink,
            surfaceVariant = extra.cardMuted, onSurfaceVariant = extra.inkSoft,
            surfaceContainerHigh = extra.card, surfaceContainer = extra.card,
            outline = extra.hairline, outlineVariant = extra.hairline
        )
    } else {
        lightColorScheme(
            primary = extra.ink, onPrimary = Color.White,
            secondary = extra.accent, onSecondary = Color.Black,
            background = extra.canvas, onBackground = extra.ink,
            surface = extra.card, onSurface = extra.ink,
            surfaceVariant = extra.cardMuted, onSurfaceVariant = extra.inkSoft,
            surfaceContainerHigh = extra.card, surfaceContainer = extra.card,
            outline = extra.hairline, outlineVariant = extra.hairline
        )
    }
    CompositionLocalProvider(LocalExtra provides extra) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography(),
            shapes = Shapes(
                small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(28.dp)
            ),
            content = content
        )
    }
}
