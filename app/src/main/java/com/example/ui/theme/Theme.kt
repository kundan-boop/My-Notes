package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

data class AccentPreset(
    val id: String,
    val label: String,
    val lightPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val darkPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val secondary: Color
)

object AppAccentColors {
    val presets = listOf(
        AccentPreset(
            id = "indigo",
            label = "Indigo",
            lightPrimary = Color(0xFF4F46E5),
            lightPrimaryContainer = Color(0xFFE0E7FF),
            lightOnPrimaryContainer = Color(0xFF1E1B4B),
            darkPrimary = Color(0xFF818CF8),
            darkPrimaryContainer = Color(0xFF312E81),
            darkOnPrimaryContainer = Color(0xFFE0E7FF),
            secondary = Color(0xFF0D9488)
        ),
        AccentPreset(
            id = "emerald",
            label = "Emerald",
            lightPrimary = Color(0xFF059669),
            lightPrimaryContainer = Color(0xFFD1FAE5),
            lightOnPrimaryContainer = Color(0xFF064E3B),
            darkPrimary = Color(0xFF34D399),
            darkPrimaryContainer = Color(0xFF065F46),
            darkOnPrimaryContainer = Color(0xFFD1FAE5),
            secondary = Color(0xFF0284C7)
        ),
        AccentPreset(
            id = "amber",
            label = "Amber",
            lightPrimary = Color(0xFFD97706),
            lightPrimaryContainer = Color(0xFFFEF3C7),
            lightOnPrimaryContainer = Color(0xFF78350F),
            darkPrimary = Color(0xFFFBBF24),
            darkPrimaryContainer = Color(0xFF78350F),
            darkOnPrimaryContainer = Color(0xFFFEF3C7),
            secondary = Color(0xFFEA580C)
        ),
        AccentPreset(
            id = "rose",
            label = "Rose",
            lightPrimary = Color(0xFFE11D48),
            lightPrimaryContainer = Color(0xFFFFE4E6),
            lightOnPrimaryContainer = Color(0xFF881337),
            darkPrimary = Color(0xFFFB7185),
            darkPrimaryContainer = Color(0xFF881337),
            darkOnPrimaryContainer = Color(0xFFFFE4E6),
            secondary = Color(0xFF9333EA)
        ),
        AccentPreset(
            id = "sky",
            label = "Sky",
            lightPrimary = Color(0xFF0284C7),
            lightPrimaryContainer = Color(0xFFE0F2FE),
            lightOnPrimaryContainer = Color(0xFF0C4A6E),
            darkPrimary = Color(0xFF38BDF8),
            darkPrimaryContainer = Color(0xFF075985),
            darkOnPrimaryContainer = Color(0xFFE0F2FE),
            secondary = Color(0xFF0D9488)
        ),
        AccentPreset(
            id = "violet",
            label = "Violet",
            lightPrimary = Color(0xFF7C3AED),
            lightPrimaryContainer = Color(0xFFEDE9FE),
            lightOnPrimaryContainer = Color(0xFF4C1D95),
            darkPrimary = Color(0xFFA78BFA),
            darkPrimaryContainer = Color(0xFF4C1D95),
            darkOnPrimaryContainer = Color(0xFFEDE9FE),
            secondary = Color(0xFFEC4899)
        ),
        AccentPreset(
            id = "dynamic",
            label = "System",
            lightPrimary = PrimaryIndigo,
            lightPrimaryContainer = Color(0xFFE0E7FF),
            lightOnPrimaryContainer = Color(0xFF1E1B4B),
            darkPrimary = PrimaryDarkIndigo,
            darkPrimaryContainer = Color(0xFF312E81),
            darkOnPrimaryContainer = Color(0xFFE0E7FF),
            secondary = SecondaryTeal
        )
    )

    fun getPreset(id: String): AccentPreset = presets.find { it.id == id } ?: presets.first()
}

private fun buildLightScheme(accent: AccentPreset): ColorScheme = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = Color.White,
    primaryContainer = accent.lightPrimaryContainer,
    onPrimaryContainer = accent.lightOnPrimaryContainer,
    secondary = accent.secondary,
    background = LightBackground,
    surface = LightSurface,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF1E293B)
)

private fun buildDarkScheme(accent: AccentPreset): ColorScheme = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = Color(0xFF0F172A),
    primaryContainer = accent.darkPrimaryContainer,
    onPrimaryContainer = accent.darkOnPrimaryContainer,
    secondary = accent.secondary,
    background = DarkBackground,
    surface = DarkSurface,
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF8FAFC)
)

private fun buildAmoledScheme(accent: AccentPreset): ColorScheme = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = Color.Black,
    primaryContainer = accent.darkPrimaryContainer,
    onPrimaryContainer = accent.darkOnPrimaryContainer,
    secondary = accent.secondary,
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF141414),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF09090B),
    surfaceContainer = Color(0xFF111113),
    surfaceContainerHigh = Color(0xFF18181B),
    surfaceContainerHighest = Color(0xFF222226),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC),
    outlineVariant = Color(0xFF27272A)
)

@Composable
fun MyApplicationTheme(
    themeMode: String = "system", // "system", "light", "dark", "amoled"
    accentColorId: String = "indigo",
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val isAmoled = themeMode == "amoled"
    val darkTheme = when (themeMode) {
        "light" -> false
        "dark", "amoled" -> true
        else -> isSystemInDarkTheme()
    }

    val accent = AppAccentColors.getPreset(accentColorId)

    val colorScheme = when {
        isAmoled -> buildAmoledScheme(accent)
        accentColorId == "dynamic" && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> buildDarkScheme(accent)
        else -> buildLightScheme(accent)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
