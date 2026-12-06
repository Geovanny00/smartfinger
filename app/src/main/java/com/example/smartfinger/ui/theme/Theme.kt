package com.example.smartfinger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SmartFingerColors = darkColorScheme(
    primary = Cyan,
    onPrimary = BgBottom,
    secondary = Green,
    tertiary = Amber,
    error = Red,
    background = BgBottom,
    onBackground = TextPrimary,
    surface = CardBottom,
    onSurface = TextPrimary,
    surfaceVariant = Inset,
    onSurfaceVariant = TextMuted,
    outline = Slate,
)

/** Tema oscuro fijo: mismo aspecto que la página web del guante. */
@Composable
fun SmartfingerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SmartFingerColors,
        typography = Typography,
        content = content,
    )
}
