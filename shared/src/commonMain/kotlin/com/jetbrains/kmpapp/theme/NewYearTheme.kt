package com.jetbrains.kmpapp.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** Активны ли новогодние декорации (снег и тематические детали). */
val LocalNewYearEnabled = compositionLocalOf { false }

// Новогодняя тема: морозное небо, лёд и тёплое золото праздничных огней.
// Светлая палитра — воздушная и снежная, тёмная — глубокая ночная, но обе
// остаются спокойными: акценты не спорят с расписанием и не утомляют глаз.
val NewYearLightColors = lightColorScheme(
    primary = Color(0xFF2F6F9F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5ECFF),
    onPrimaryContainer = Color(0xFF06263C),
    secondary = Color(0xFF3B7C7A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3F1EE),
    onSecondaryContainer = Color(0xFF0C3735),
    tertiary = Color(0xFF9A5F0B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFEBC2),
    onTertiaryContainer = Color(0xFF3D2A00),
    background = Color(0xFFF5FAFF),
    onBackground = Color(0xFF172638),
    surface = Color(0xFFF5FAFF),
    onSurface = Color(0xFF172638),
    surfaceVariant = Color(0xFFDDEBF7),
    onSurfaceVariant = Color(0xFF4C6275),
    surfaceContainer = Color(0xFFEDF5FC),
    surfaceContainerHigh = Color(0xFFE4EFF9),
    outline = Color(0xFF7E9AB2),
    outlineVariant = Color(0xFFC4D8E8),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val NewYearDarkColors = darkColorScheme(
    primary = Color(0xFF9FD7FF),
    onPrimary = Color(0xFF003350),
    primaryContainer = Color(0xFF1C4E6E),
    onPrimaryContainer = Color(0xFFD3EEFF),
    secondary = Color(0xFF9CDDD6),
    onSecondary = Color(0xFF003733),
    secondaryContainer = Color(0xFF1D514C),
    onSecondaryContainer = Color(0xFFC4F5EF),
    tertiary = Color(0xFFFFD28A),
    onTertiary = Color(0xFF422C00),
    tertiaryContainer = Color(0xFF5C4104),
    onTertiaryContainer = Color(0xFFFFE8BE),
    background = Color(0xFF0A1624),
    onBackground = Color(0xFFE6F1FC),
    surface = Color(0xFF0A1624),
    onSurface = Color(0xFFE6F1FC),
    surfaceVariant = Color(0xFF1B2B3D),
    onSurfaceVariant = Color(0xFFB5C8DA),
    surfaceContainer = Color(0xFF111F2E),
    surfaceContainerHigh = Color(0xFF182839),
    outline = Color(0xFF718BA2),
    outlineVariant = Color(0xFF33495D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)
