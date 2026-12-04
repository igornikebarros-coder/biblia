package com.igor.biblia.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.igor.biblia.R
import com.igor.biblia.ThemeMode

/** Cor de destaque. seed = tom no tema claro; light = tom no tema escuro. */
enum class Accent(val label: String, val seed: Color, val light: Color) {
    CLASSICO("Clássico", Color(0xFF7A4B1E), Color(0xFFF0BC85)),
    AZUL("Azul", Color(0xFF1E4FA8), Color(0xFFA9C7FF)),
    DOURADO("Dourado", Color(0xFF8A6A00), Color(0xFFF2C94C)),
    VINHO("Vinho", Color(0xFF8C1D40), Color(0xFFFFB1C3)),
    VERDE("Verde", Color(0xFF2E6B3A), Color(0xFF9DD8A5)),
    ROXO("Roxo", Color(0xFF5E3AA8), Color(0xFFCFBCFF)),
    TEAL("Teal", Color(0xFF00696B), Color(0xFF7FD5D6)),
    ROSA("Rosa", Color(0xFFB0306A), Color(0xFFFFB0CC)),
    DINAMICO("Material You", Color(0xFF6750A4), Color(0xFFD0BCFF));
    companion object { fun byName(n: String?) = entries.firstOrNull { it.name == n } ?: CLASSICO }
}

enum class ReadingFont(val label: String, val family: FontFamily) {
    SERIF("Serifada", FontFamily.Serif),
    SANS("Sem serifa", FontFamily.SansSerif),
    LITERATA("Literata", FontFamily(Font(R.font.literata_regular), Font(R.font.literata_bold, FontWeight.Bold))),
    LORA("Lora", FontFamily(Font(R.font.lora_regular), Font(R.font.lora_bold, FontWeight.Bold))),
    MERRIWEATHER("Merriweather", FontFamily(Font(R.font.merriweather_regular), Font(R.font.merriweather_bold, FontWeight.Bold))),
    LEXEND("Lexend", FontFamily(Font(R.font.lexend_regular), Font(R.font.lexend_bold, FontWeight.Bold))),
    ATKINSON("Atkinson (leitura fácil)", FontFamily(Font(R.font.atkinson_regular), Font(R.font.atkinson_bold, FontWeight.Bold)));
    companion object { fun byName(n: String?) = entries.firstOrNull { it.name == n } ?: SERIF }
}

private fun lightFor(seed: Color) = Light.copy(
    primary = seed, onPrimary = Color.White,
    primaryContainer = lerp(Color.White, seed, 0.20f), onPrimaryContainer = lerp(Color.Black, seed, 0.35f),
    secondary = lerp(Color(0xFF5F5F66), seed, 0.35f),
    secondaryContainer = lerp(Color.White, seed, 0.13f), onSecondaryContainer = lerp(Color.Black, seed, 0.30f),
    background = lerp(Color.White, seed, 0.025f), surface = lerp(Color.White, seed, 0.025f),
    surfaceContainerLow = lerp(Color.White, seed, 0.04f), surfaceContainer = lerp(Color.White, seed, 0.06f),
    surfaceContainerHigh = lerp(Color.White, seed, 0.09f), surfaceVariant = lerp(Color.White, seed, 0.11f),
    onSurfaceVariant = lerp(Color(0xFF45464F), seed, 0.25f), outlineVariant = lerp(Color.White, seed, 0.25f)
)

private fun darkFor(seed: Color, tone: Color) = Dark.copy(
    primary = tone, onPrimary = lerp(Color.Black, seed, 0.45f),
    primaryContainer = lerp(Color(0xFF101010), seed, 0.60f), onPrimaryContainer = lerp(Color.White, tone, 0.35f),
    secondary = lerp(Color(0xFFC6C6CF), tone, 0.35f),
    secondaryContainer = lerp(Color(0xFF1A1A1A), seed, 0.35f), onSecondaryContainer = lerp(Color.White, tone, 0.25f),
    background = lerp(Color(0xFF111214), seed, 0.05f), surface = lerp(Color(0xFF111214), seed, 0.05f),
    surfaceContainerLow = lerp(Color(0xFF17181A), seed, 0.06f), surfaceContainer = lerp(Color(0xFF1C1D20), seed, 0.08f),
    surfaceContainerHigh = lerp(Color(0xFF26272A), seed, 0.10f), surfaceVariant = lerp(Color(0xFF2A2B2F), seed, 0.12f),
    onSurfaceVariant = lerp(Color(0xFFC6C6CF), tone, 0.15f), outlineVariant = lerp(Color(0xFF3A3B40), seed, 0.15f)
)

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

private val Sepia = lightColorScheme(
    primary = Color(0xFF6B4A2B), onPrimary = Color(0xFFFFF8E8),
    primaryContainer = Color(0xFFE8D3B0), onPrimaryContainer = Color(0xFF3A2410),
    secondary = Color(0xFF7A6248), secondaryContainer = Color(0xFFEDE0C8), onSecondaryContainer = Color(0xFF2C1E10),
    background = Color(0xFFF4E6C8), onBackground = Color(0xFF3B2A18),
    surface = Color(0xFFF4E6C8), onSurface = Color(0xFF3B2A18),
    surfaceVariant = Color(0xFFE6D3B0), onSurfaceVariant = Color(0xFF5A4630),
    surfaceContainer = Color(0xFFECE0C4), surfaceContainerHigh = Color(0xFFE6D6B4), surfaceContainerLow = Color(0xFFF7ECD4),
    outline = Color(0xFF8A7358), outlineVariant = Color(0xFFD4C19A)
)

fun isDark(mode: ThemeMode, system: Boolean) = when (mode) { ThemeMode.SISTEMA -> system; ThemeMode.CLARO, ThemeMode.SEPIA -> false; else -> true }

private fun ColorScheme.amoled() = copy(
    background = Color.Black, surface = Color.Black,
    surfaceContainerLow = Color(0xFF070707), surfaceContainer = Color(0xFF0D0D0E), surfaceContainerHigh = Color(0xFF161618),
    surfaceVariant = Color(0xFF1C1C1E)
)

@Composable
fun BibliaTheme(mode: ThemeMode, accent: Accent = Accent.CLASSICO, content: @Composable () -> Unit) {
    val dark = isDark(mode, isSystemInDarkTheme())
    val ctx = LocalContext.current
    val base = when {
        mode == ThemeMode.SEPIA -> Sepia
        accent == Accent.DINAMICO && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        accent == Accent.CLASSICO || accent == Accent.DINAMICO -> if (dark) Dark else Light
        else -> if (dark) darkFor(accent.seed, accent.light) else lightFor(accent.seed)
    }
    val scheme = if (mode == ThemeMode.AMOLED) (if (accent == Accent.CLASSICO) Amoled else base.amoled()) else base
    MaterialTheme(colorScheme = scheme, content = content)
}

/** Cores de destaque (índice 1..5). */
val HighlightColors = listOf(
    Color(0xFFFFE066), Color(0xFF9BE58F), Color(0xFF8EC9FF), Color(0xFFFFA8C8), Color(0xFFFFC07A)
)
val HighlightNames = listOf("Amarelo", "Verde", "Azul", "Rosa", "Laranja")
fun highlight(color: Int, dark: Boolean): Color =
    if (color in 1..5) HighlightColors[color - 1].copy(alpha = if (dark) 0.30f else 0.55f) else Color.Transparent
