package ca.yashjani.ember.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import ca.yashjani.ember.core.designsystem.theme.TimerTextStyle

/**
 * Renders a time like "14:05:09" with every digit in an equal-width cell so the numbers never
 * jiggle as they tick (the rounded display face has proportional figures).
 */
@Composable
fun TimerText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TimerTextStyle,
    color: Color = LocalContentColor.current,
    accessibilityText: String = text
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val digitWidth =
        remember(style, density) {
            val widest = ('0'..'9').maxOf { measurer.measure(it.toString(), style).size.width }
            with(density) { widest.toDp() }
        }
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = accessibilityText },
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEach { char ->
            if (char.isDigit()) {
                Box(Modifier.width(digitWidth), contentAlignment = Alignment.Center) {
                    Text(char.toString(), style = style, color = color)
                }
            } else {
                Text(char.toString(), style = style, color = color)
            }
        }
    }
}
