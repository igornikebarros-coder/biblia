package com.igor.biblia.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.igor.biblia.ThemeMode

private val Light = lightColorScheme(
    primary = Color(0xFF7A4B1E), onPrimary = Color.White,
    primaryContainer = Color(0xFFF3DDBF), onPrimaryContainer = Color(0xFF2C1600),
    secondary = Color(0xFF6E5B48), secondaryContainer = Color(0xFFF2E1CC), onSecondaryContainer = Color(0xFF261A0E),
    tertiary = Color(0xFF52643B), tertiaryContainer = Color(0xFFD5EAB5),
    background = Color(0xFFFBF7F0), onBackground = Color(0xFF1F1B16),
    surface = Color(0xFFFBF7F0), onSurface = Color(0xFF1F1B16),
    surfaceVariant = Color(0xFFEFE4D6), onSurfaceVariant = Color(0xFF51453A),
    surfaceContainer = Color(0xFFF5EDE2), surfaceContainerHigh = Color(0xFFEFE6DA), surfaceContainerLow = Color(0xFFF8F1E8),
    outline = Color(0xFF847568), outlineVariant = Color(0xFFD6C6B5)
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF0BC85), onPrimary = Color(0xFF472A06),
    primaryContainer = Color(0xFF61400F), onPrimaryContainer = Color(0xFFFFDDB8),
    secondary = Color(0xFFDDC2A6), secondaryContainer = Color(0xFF55442F), onSecondaryContainer = Color(0xFFFADEC1),
    tertiary = Color(0xFFB9CE9B), tertiaryContainer = Color(0xFF3B4C26),
    background = Color(0xFF17130F), onBackground = Color(0xFFECE0D5),
    surface = Color(0xFF17130F), onSurface = Color(0xFFECE0D5),
    surfaceVariant = Color(0xFF4F4539), onSurfaceVariant = Color(0xFFD3C4B4),
    surfaceContainer = Color(0xFF231E19), surfaceContainerHigh = Color(0xFF2E2823), surfaceContainerLow = Color(0xFF1F1A16),
    outline = Color(0xFF9C8E80), outlineVariant = Color(0xFF4F4539)
)

private val Amoled = Dark.copy(
    background = Color.Black, surface = Color.Black,
    surfaceContainer = Color(0xFF0E0C0A), surfaceContainerHigh = Color(0xFF16130F), surfaceContainerLow = Color(0xFF080706),
    surfaceVariant = Color(0xFF1E1A16)
)

fun isDark(mode: ThemeMode, system: Boolean) = when (mode) { ThemeMode.SISTEMA -> system; ThemeMode.CLARO -> false; else -> true }

@Composable
fun BibliaTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val sys = isSystemInDarkTheme()
    val scheme = when (mode) {
        ThemeMode.AMOLED -> Amoled
        else -> if (isDark(mode, sys)) Dark else Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

/** Cores de destaque (índice 1..5). */
val HighlightColors = listOf(
    Color(0xFFFFE066), Color(0xFF9BE58F), Color(0xFF8EC9FF), Color(0xFFFFA8C8), Color(0xFFFFC07A)
)
val HighlightNames = listOf("Amarelo", "Verde", "Azul", "Rosa", "Laranja")
fun highlight(color: Int, dark: Boolean): Color =
    if (color in 1..5) HighlightColors[color - 1].copy(alpha = if (dark) 0.30f else 0.55f) else Color.Transparent
