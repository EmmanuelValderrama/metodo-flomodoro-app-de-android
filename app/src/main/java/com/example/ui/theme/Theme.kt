package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val WarmDarkColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = CrimsonTextOnContainer,
    secondary = AmberSecondary,
    onSecondary = Color(0xFF261400),
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberTextOnContainer,
    tertiary = WarmGoldTertiary,
    onTertiary = Color(0xFF261B00),
    tertiaryContainer = WarmGoldContainer,
    onTertiaryContainer = WarmGoldText,
    background = ObsidianBackground,
    onBackground = WarmWhiteInk,
    surface = CharcoalSurface,
    onSurface = WarmWhiteInk,
    surfaceVariant = WarmSurfaceElevated,
    onSurfaceVariant = MutedWarmGrey,
    outline = WarmBorderSubtle,
    outlineVariant = WarmBorderSubtle.copy(alpha = 0.7f),
    error = SemanticRedError,
    onError = Color(0xFF3A0404),
)

val FlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun FlowmodoroTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = WarmDarkColorScheme,
        typography = Typography,
        shapes = FlowShapes,
        content = content,
    )
}
