package ca.yashjani.ember.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Placeholder palette for Phase 0. The full design system (plan §7) replaces this in Phase 1.
// Dynamic colour is intentionally not used.
private val LightColors =
    lightColorScheme(
        primary = Color(0xFFC2410C),
        onPrimary = Color.White,
        background = Color(0xFFFFF8F3),
        surface = Color(0xFFFFF8F3),
        onBackground = Color(0xFF3B1F3A),
        onSurface = Color(0xFF3B1F3A)
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFFFF8A4C),
        onPrimary = Color(0xFF3B1300),
        background = Color(0xFF211C1A),
        surface = Color(0xFF211C1A),
        onBackground = Color(0xFFF5E9E2),
        onSurface = Color(0xFFF5E9E2)
    )

@Composable
fun EmberTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
