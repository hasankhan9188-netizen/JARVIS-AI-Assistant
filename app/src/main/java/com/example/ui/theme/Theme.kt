package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = VoidBlack,
    primaryContainer = DeepBlueContainer,
    onPrimaryContainer = ArcCyanBright,
    secondary = HoloBlue,
    onSecondary = VoidBlack,
    secondaryContainer = PanelHighest,
    onSecondaryContainer = HoloBlueSoft,
    tertiary = StarkAmber,
    onTertiary = VoidBlack,
    tertiaryContainer = StarkAmberContainer,
    onTertiaryContainer = StarkAmber,
    error = AlertCrimson,
    onError = VoidBlack,
    errorContainer = AlertContainer,
    onErrorContainer = AlertCrimson,
    background = DeepNavy,
    onBackground = IceWhite,
    surface = PanelNavy,
    onSurface = IceWhite,
    surfaceVariant = PanelElevated,
    onSurfaceVariant = SlateCyan,
    outline = HudOutline,
    outlineVariant = HudOutlineBright
)

val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
