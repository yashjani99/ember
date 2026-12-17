package ca.yashjani.ember.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Brand palette (plan §7). Text/background pairs below are checked for WCAG AA. */
object EmberPalette {
    val Ember = Color(0xFFFF6B2C)
    val EmberDeep = Color(0xFFC2410C)
    val Sunshine = Color(0xFFFFC23D)
    val Coral = Color(0xFFF2475B)
    val Plum = Color(0xFF3B1F3A)
    val Mint = Color(0xFF3CCB9F)
    val Cream = Color(0xFFFFF8F3)
    val Charcoal = Color(0xFF1E1917)
}

internal val LightColorScheme =
    lightColorScheme(
        primary = Color(0xFFC2410C),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDCC7),
        onPrimaryContainer = Color(0xFF3D1400),
        secondary = Color(0xFF8A5A00),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFE08A),
        onSecondaryContainer = Color(0xFF2A1D00),
        tertiary = Color(0xFFB3261E),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDAD4),
        onTertiaryContainer = Color(0xFF410001),
        background = Color(0xFFFFF8F3),
        onBackground = Color(0xFF3B1F3A),
        surface = Color(0xFFFFF8F3),
        onSurface = Color(0xFF3B1F3A),
        surfaceVariant = Color(0xFFF1DACB),
        onSurfaceVariant = Color(0xFF6E4E5F),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFF1E8),
        surfaceContainer = Color(0xFFFCEADF),
        surfaceContainerHigh = Color(0xFFF7E2D5),
        surfaceContainerHighest = Color(0xFFF1DACB),
        outline = Color(0xFFA08292),
        outlineVariant = Color(0xFFE6CFC2),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        inverseSurface = Color(0xFF3B1F3A),
        inverseOnSurface = Color(0xFFFFEDE4),
        inversePrimary = Color(0xFFFFB68F),
        scrim = Color(0xFF000000)
    )

internal val DarkColorScheme =
    darkColorScheme(
        primary = Color(0xFFFFB68F),
        onPrimary = Color(0xFF552000),
        primaryContainer = Color(0xFF7A3000),
        onPrimaryContainer = Color(0xFFFFDCC7),
        secondary = Color(0xFFF5C24B),
        onSecondary = Color(0xFF402D00),
        secondaryContainer = Color(0xFF5C4200),
        onSecondaryContainer = Color(0xFFFFE08A),
        tertiary = Color(0xFFFFB4A8),
        onTertiary = Color(0xFF690003),
        tertiaryContainer = Color(0xFF8F1A14),
        onTertiaryContainer = Color(0xFFFFDAD4),
        background = Color(0xFF1E1917),
        onBackground = Color(0xFFF3E6DF),
        surface = Color(0xFF1E1917),
        onSurface = Color(0xFFF3E6DF),
        surfaceVariant = Color(0xFF413834),
        onSurfaceVariant = Color(0xFFD8C2B8),
        surfaceContainerLowest = Color(0xFF181311),
        surfaceContainerLow = Color(0xFF26201D),
        surfaceContainer = Color(0xFF2B2421),
        surfaceContainerHigh = Color(0xFF362E2A),
        surfaceContainerHighest = Color(0xFF413834),
        outline = Color(0xFFA08D84),
        outlineVariant = Color(0xFF53433C),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        inverseSurface = Color(0xFFF3E6DF),
        inverseOnSurface = Color(0xFF362E2A),
        inversePrimary = Color(0xFFC2410C),
        scrim = Color(0xFF000000)
    )

/** Colours Material 3 has no role for: ring gradient, success/"logged" mint, heat-map ramp. */
@Immutable
data class EmberExtendedColors(
    val ringGradient: List<Color>,
    val ringTrack: Color,
    val buttonGradient: List<Color>,
    val onButtonGradient: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val locked: Color,
    val heatmap: List<Color>,
    val chartLine: Color,
    val chartLineSecondary: Color,
    val fastingBand: Color
)

internal val LightExtendedColors =
    EmberExtendedColors(
        ringGradient = listOf(EmberPalette.Sunshine, EmberPalette.Ember, EmberPalette.Coral),
        ringTrack = Color(0xFFF6E1D4),
        buttonGradient = listOf(Color(0xFFD9480F), Color(0xFFB4330C)),
        onButtonGradient = Color.White,
        success = Color(0xFF1A7A63),
        onSuccess = Color.White,
        successContainer = Color(0xFFC9F2E4),
        onSuccessContainer = Color(0xFF00382A),
        locked = Color(0xFFB9A5AE),
        heatmap = listOf(Color(0xFFF6E1D4), Color(0xFFFFD08A), Color(0xFFFFA24D), Color(0xFFF26B2A), Color(0xFFC2410C)),
        chartLine = Color(0xFFC2410C),
        chartLineSecondary = Color(0xFF6E4E5F),
        fastingBand = Color(0x33FFC23D)
    )

internal val DarkExtendedColors =
    EmberExtendedColors(
        ringGradient = listOf(EmberPalette.Sunshine, EmberPalette.Ember, EmberPalette.Coral),
        ringTrack = Color(0xFF3A302C),
        buttonGradient = listOf(Color(0xFFD9480F), Color(0xFFB4330C)),
        onButtonGradient = Color.White,
        success = Color(0xFF6FDBB9),
        onSuccess = Color(0xFF00382A),
        successContainer = Color(0xFF0E4D3D),
        onSuccessContainer = Color(0xFFC9F2E4),
        locked = Color(0xFF6B5D57),
        heatmap = listOf(Color(0xFF3A302C), Color(0xFF6B4A1E), Color(0xFF9A5520), Color(0xFFD9611F), Color(0xFFFF8A3D)),
        chartLine = Color(0xFFFFB68F),
        chartLineSecondary = Color(0xFFD8C2B8),
        fastingBand = Color(0x29FFC23D)
    )

val LocalEmberColors = staticCompositionLocalOf { LightExtendedColors }
