package com.manicpanic.survival.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ForestLight = lightColorScheme(
    primary = Color(0xFF245B45),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD1E8D8),
    onPrimaryContainer = Color(0xFF082016),
    secondary = Color(0xFF52665A),
    secondaryContainer = Color(0xFFD5E6D9),
    onSecondaryContainer = Color(0xFF101F16),
    tertiary = Color(0xFF765A2C),
    tertiaryContainer = Color(0xFFFFDEA6),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    background = Color(0xFFF6F8F4),
    surface = Color(0xFFF6F8F4)
)

private val ForestDark = darkColorScheme(
    primary = Color(0xFFB5DCC2),
    onPrimary = Color(0xFF1B3829),
    primaryContainer = Color(0xFF34513F),
    onPrimaryContainer = Color(0xFFD1E8D8),
    secondary = Color(0xFFB9CCBD),
    secondaryContainer = Color(0xFF3B4D41),
    onSecondaryContainer = Color(0xFFD5E6D9),
    tertiary = Color(0xFFE6C18A),
    tertiaryContainer = Color(0xFF5C4420),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    background = Color(0xFF111A14),
    surface = Color(0xFF111A14)
)

@Composable
fun SurvivalTheme(content: @Composable () -> Unit) {
    val colorScheme = if (androidx.compose.foundation.isSystemInDarkTheme()) ForestDark else ForestLight
    MaterialTheme(
        colorScheme = colorScheme,
        typography = androidx.compose.material3.Typography(),
        content = content
    )
}
