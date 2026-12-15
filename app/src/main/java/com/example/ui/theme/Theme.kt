package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FlowOceanColorScheme = darkColorScheme(
    primary = BlueBell,
    onPrimary = InkBlack,
    primaryContainer = BlueBellContainer,
    onPrimaryContainer = BlueBellOnContainer,
    secondary = NeonIce,
    onSecondary = InkBlack,
    secondaryContainer = NeonIceContainer,
    onSecondaryContainer = NeonIceOnContainer,
    tertiary = BurgundyBright,
    onTertiary = Color.White,
    tertiaryContainer = BurgundyContainer,
    onTertiaryContainer = BurgundyOnContainer,
    background = InkBlack,
    onBackground = PaleSkyBright,
    surface = InkSurface,
    onSurface = PaleSkyBright,
    surfaceVariant = InkSurfaceElevated,
    onSurfaceVariant = PaleSky,
    outline = InkBorder,
    outlineVariant = InkBorder.copy(alpha = 0.65f),
    error = SemanticRedError,
    onError = Color(0xFF3B060D),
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
        colorScheme = FlowOceanColorScheme,
        typography = Typography,
        shapes = FlowShapes,
        content = content,
    )
}
