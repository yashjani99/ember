package ca.yashjani.ember.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ca.yashjani.ember.R

// Both fonts are bundled variable fonts (SIL OFL, see docs/licenses) so no font download happens.
private fun fredoka(weight: FontWeight) =
    Font(R.font.fredoka, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private fun inter(weight: FontWeight) =
    Font(R.font.inter, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Fredoka =
    FontFamily(
        fredoka(FontWeight.Normal),
        fredoka(FontWeight.Medium),
        fredoka(FontWeight.SemiBold),
        fredoka(FontWeight.Bold)
    )

val Inter =
    FontFamily(
        inter(FontWeight.Normal),
        inter(FontWeight.Medium),
        inter(FontWeight.SemiBold),
        inter(FontWeight.Bold)
    )

private fun display(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = Fredoka, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp
)

val EmberTypography =
    Typography(
        displayLarge = display(57, 64),
        displayMedium = display(45, 52),
        displaySmall = display(36, 44),
        headlineLarge = display(32, 40),
        headlineMedium = display(28, 36),
        headlineSmall = display(24, 32),
        titleLarge = display(22, 28, FontWeight.Medium),
        titleMedium = body(16, 24, FontWeight.SemiBold),
        titleSmall = body(14, 20, FontWeight.SemiBold),
        bodyLarge = body(16, 24),
        bodyMedium = body(14, 20),
        bodySmall = body(12, 16),
        labelLarge = body(14, 20, FontWeight.SemiBold, 0.1),
        labelMedium = body(12, 16, FontWeight.Medium, 0.4),
        labelSmall = body(11, 16, FontWeight.Medium, 0.4)
    )

/** Huge timer digits; rendered with fixed-width digit cells by [ca.yashjani.ember.core.designsystem.component.TimerText]. */
val TimerTextStyle =
    TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 52.sp, lineHeight = 56.sp)
