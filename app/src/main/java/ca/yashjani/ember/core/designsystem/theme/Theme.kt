package ca.yashjani.ember.core.designsystem.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/** True when the user turned on "Remove animations" (animator duration scale = 0). */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun EmberTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reduceMotion =
        remember(context) {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }
    CompositionLocalProvider(
        LocalEmberColors provides if (darkTheme) DarkExtendedColors else LightExtendedColors,
        LocalReduceMotion provides reduceMotion
    ) {
        // Dynamic colour is intentionally not used: the brand palette is part of the experience.
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = EmberTypography,
            shapes = EmberShapes,
            content = content
        )
    }
}

object EmberTheme {
    val colors: EmberExtendedColors
        @Composable @ReadOnlyComposable
        get() = LocalEmberColors.current

    val reduceMotion: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalReduceMotion.current
}
