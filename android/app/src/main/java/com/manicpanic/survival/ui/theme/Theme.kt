package com.manicpanic.survival.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ---------- Dark tactical colour scheme (matches Survival reference UI) ----------
private val TacticalDark = darkColorScheme(
    primary = Color(0xFF98B027),          // tactical olive-lime accent
    onPrimary = Color(0xFF111508),
    primaryContainer = Color(0xFF252D18),
    onPrimaryContainer = Color(0xFFC5DC58),
    secondary = Color(0xFF2B74A8),        // steel blue accent
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF1E3244),
    onSecondaryContainer = Color(0xFF90CAF9),
    tertiary = Color(0xFFD49A2A),         // amber-gold accent
    onTertiary = Color(0xFF1A1200),
    tertiaryContainer = Color(0xFF332611),
    onTertiaryContainer = Color(0xFFFFD54F),
    error = Color(0xFFC9252C),            // crimson SOS red
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFC9252C),
    onErrorContainer = Color(0xFFFFFFFF),
    background = Color(0xFF121518),       // deep obsidian charcoal
    onBackground = Color(0xFFF3F5F7),
    surface = Color(0xFF121518),
    onSurface = Color(0xFFF3F5F7),
    surfaceVariant = Color(0xFF1D2227),   // elevated dark card surface
    onSurfaceVariant = Color(0xFF9AA3AD),
    outline = Color(0xFF2B3138)           // subtle card & divider border
)

@Composable
fun SurvivalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TacticalDark,
        typography = SurvivalTypography,
        shapes = SurvivalShapes,
        content = content
    )
}

/**
 * High-contrast error text colour for the dark tactical surfaces.
 * [ColorScheme.error] stays crimson for fills/badges; use this for text.
 */
val ColorScheme.errorText: Color
    get() = Color(0xFFFFB4AB)
