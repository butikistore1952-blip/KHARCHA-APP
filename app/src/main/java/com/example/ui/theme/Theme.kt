package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = ChampagneGold,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldOnContainer,
    tertiary = BusinessPrimary,
    onTertiary = Color.White,
    tertiaryContainer = BusinessContainer,
    onTertiaryContainer = BusinessOnContainer,
    error = CoralExpense,
    onError = Color.White,
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkEmeraldOnContainer,
    secondary = DarkGold,
    onSecondary = Color(0xFF281E00),
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = DarkGoldOnContainer,
    tertiary = DarkBusinessPrimary,
    onTertiary = Color(0xFF061E3A),
    tertiaryContainer = DarkBusinessContainer,
    onTertiaryContainer = Color(0xFFD5E5FA),
    error = DarkCoral,
    onError = Color(0xFF420D08),
    errorContainer = DarkCoralContainer,
    onErrorContainer = DarkCoralOnContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

data class FinanceSemanticColors(
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val warning: Color,
    val personalAccent: Color,
    val businessAccent: Color,
    val isDark: Boolean
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceSemanticColors(
        income = PositiveEmerald,
        expense = CoralExpense,
        transfer = TransferBlue,
        warning = WarningAmber,
        personalAccent = EmeraldPrimary,
        businessAccent = BusinessPrimary,
        isDark = false
    )
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun SmartExpenseTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (useDarkTheme) {
        FinanceSemanticColors(
            income = DarkEmeraldPrimary,
            expense = DarkCoral,
            transfer = DarkBusinessPrimary,
            warning = DarkGold,
            personalAccent = DarkEmeraldPrimary,
            businessAccent = DarkBusinessPrimary,
            isDark = true
        )
    } else {
        FinanceSemanticColors(
            income = PositiveEmerald,
            expense = CoralExpense,
            transfer = TransferBlue,
            warning = WarningAmber,
            personalAccent = EmeraldPrimary,
            businessAccent = BusinessPrimary,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalFinanceColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
